"""Paper-trading ledger: simulated orders only, never real money.

Safety by design:
- mode must be exactly "paper"; any live-mode attempt is rejected.
- per-symbol risk limit: one symbol may not exceed 25% of account equity.
- emergency stop per account blocks all new orders until cleared.
- idempotency keys make duplicate submissions safe (no double fills).
- every attempt (filled or rejected) is journaled in SQLite.

Prices are supplied by the caller (manual or a later data feed); this
module never fetches market data, holds broker credentials, or places
real orders.
"""

import os
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path
from threading import RLock
from uuid import uuid4

from app.core.config import get_settings

MAX_POSITION_FRACTION = 0.25


def _now() -> str:
    return datetime.now(UTC).isoformat()


class PaperTradingEngine:
    """Durable paper accounts, positions and order journal."""

    def __init__(self, storage_path: str | Path | None = None) -> None:
        if storage_path is not None:
            self._path = Path(storage_path)
        else:
            base = Path(get_settings().workflow_db_path)
            self._path = base.parent / "paper_trading.sqlite3"
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = RLock()
        self._initialize()

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout = 5000")
        connection.row_factory = sqlite3.Row
        return connection

    def _initialize(self) -> None:
        with closing(self._connect()) as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS paper_accounts (
                    account_id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    cash REAL NOT NULL,
                    realized_pnl REAL NOT NULL DEFAULT 0,
                    emergency_stop INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL
                )
                """
            )
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS paper_positions (
                    account_id TEXT NOT NULL,
                    symbol TEXT NOT NULL,
                    quantity REAL NOT NULL,
                    average_cost REAL NOT NULL,
                    PRIMARY KEY (account_id, symbol)
                )
                """
            )
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS paper_orders (
                    order_id TEXT PRIMARY KEY,
                    account_id TEXT NOT NULL,
                    idempotency_key TEXT NOT NULL,
                    symbol TEXT NOT NULL,
                    side TEXT NOT NULL,
                    quantity REAL NOT NULL,
                    price REAL NOT NULL,
                    notional REAL NOT NULL,
                    status TEXT NOT NULL,
                    reason TEXT,
                    created_at TEXT NOT NULL,
                    UNIQUE (account_id, idempotency_key)
                )
                """
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    # -- accounts ---------------------------------------------------------
    def create_account(self, name: str, starting_cash: float) -> dict[str, object]:
        if starting_cash <= 0:
            raise ValueError("Starting cash must be positive.")
        account_id = str(uuid4())
        with self._lock, closing(self._connect()) as connection:
            connection.execute(
                "INSERT INTO paper_accounts VALUES (?, ?, ?, 0, 0, ?)",
                (account_id, name.strip(), round(starting_cash, 6), _now()),
            )
            connection.commit()
        return self.get_account(account_id)

    def get_account(self, account_id: str) -> dict[str, object]:
        with closing(self._connect()) as connection:
            row = connection.execute(
                "SELECT * FROM paper_accounts WHERE account_id = ?", (account_id,)
            ).fetchone()
            if row is None:
                raise KeyError("Paper account not found.")
            positions = [
                {
                    "symbol": pos["symbol"],
                    "quantity": pos["quantity"],
                    "average_cost": pos["average_cost"],
                }
                for pos in connection.execute(
                    "SELECT * FROM paper_positions WHERE account_id = ? ORDER BY symbol",
                    (account_id,),
                ).fetchall()
            ]
        equity = row["cash"] + sum(
            pos["quantity"] * pos["average_cost"] for pos in positions
        )
        return {
            "account_id": row["account_id"],
            "name": row["name"],
            "cash": row["cash"],
            "realized_pnl": row["realized_pnl"],
            "equity": round(equity, 6),
            "emergency_stop": bool(row["emergency_stop"]),
            "created_at": row["created_at"],
            "positions": positions,
        }

    def set_emergency_stop(self, account_id: str, active: bool) -> dict[str, object]:
        with self._lock, closing(self._connect()) as connection:
            cursor = connection.execute(
                "UPDATE paper_accounts SET emergency_stop = ? WHERE account_id = ?",
                (1 if active else 0, account_id),
            )
            connection.commit()
            if cursor.rowcount == 0:
                raise KeyError("Paper account not found.")
        return self.get_account(account_id)

    # -- orders -----------------------------------------------------------
    def list_orders(self, account_id: str, limit: int = 100) -> list[dict[str, object]]:
        self.get_account(account_id)  # raises KeyError for unknown accounts
        bounded = max(1, min(limit, 500))
        with closing(self._connect()) as connection:
            rows = connection.execute(
                "SELECT * FROM paper_orders WHERE account_id = ? "
                "ORDER BY created_at DESC, rowid DESC LIMIT ?",
                (account_id, bounded),
            ).fetchall()
        return [dict(row) for row in rows]

    def _record_order(
        self,
        connection: sqlite3.Connection,
        *,
        account_id: str,
        idempotency_key: str,
        symbol: str,
        side: str,
        quantity: float,
        price: float,
        status: str,
        reason: str | None,
    ) -> dict[str, object]:
        order_id = str(uuid4())
        notional = round(quantity * price, 6)
        connection.execute(
            "INSERT INTO paper_orders VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            (
                order_id, account_id, idempotency_key, symbol, side,
                quantity, price, notional, status, reason, _now(),
            ),
        )
        return {
            "order_id": order_id,
            "account_id": account_id,
            "idempotency_key": idempotency_key,
            "symbol": symbol,
            "side": side,
            "quantity": quantity,
            "price": price,
            "notional": notional,
            "status": status,
            "reason": reason,
        }

    def place_order(
        self,
        account_id: str,
        symbol: str,
        side: str,
        quantity: float,
        price: float,
        idempotency_key: str,
        mode: str = "paper",
    ) -> dict[str, object]:
        symbol = symbol.strip().upper()
        if mode != "paper":
            raise ValueError("Live trading is disabled. Paper mode only.")
        if quantity <= 0 or price <= 0:
            raise ValueError("Quantity and price must be positive.")
        with self._lock, closing(self._connect()) as connection:
            account = connection.execute(
                "SELECT * FROM paper_accounts WHERE account_id = ?", (account_id,)
            ).fetchone()
            if account is None:
                raise KeyError("Paper account not found.")

            existing = connection.execute(
                "SELECT * FROM paper_orders "
                "WHERE account_id = ? AND idempotency_key = ?",
                (account_id, idempotency_key),
            ).fetchone()
            if existing is not None:
                return dict(existing)  # idempotent replay: never fill twice

            def reject(reason: str) -> dict[str, object]:
                order = self._record_order(
                    connection,
                    account_id=account_id,
                    idempotency_key=idempotency_key,
                    symbol=symbol,
                    side=side,
                    quantity=quantity,
                    price=price,
                    status="rejected",
                    reason=reason,
                )
                connection.commit()
                return order

            if account["emergency_stop"]:
                reject("Emergency stop is active for this account.")
                raise ValueError("Emergency stop is active for this account.")

            notional = round(quantity * price, 6)
            positions = {
                row["symbol"]: row
                for row in connection.execute(
                    "SELECT * FROM paper_positions WHERE account_id = ?",
                    (account_id,),
                ).fetchall()
            }
            current = positions.get(symbol)

            if side == "buy":
                equity = account["cash"] + sum(
                    pos["quantity"] * pos["average_cost"]
                    for pos in positions.values()
                )
                symbol_after = (
                    (current["quantity"] * current["average_cost"])
                    if current else 0.0
                ) + notional
                if equity > 0 and symbol_after > MAX_POSITION_FRACTION * equity:
                    reject("Risk limit: symbol would exceed 25% of account equity.")
                    raise ValueError(
                        "Risk limit: symbol would exceed 25% of account equity."
                    )
                if notional > account["cash"]:
                    reject("Insufficient paper cash.")
                    raise ValueError("Insufficient paper cash.")
                new_qty = (current["quantity"] if current else 0.0) + quantity
                new_avg = (
                    ((current["quantity"] * current["average_cost"]) if current else 0.0)
                    + notional
                ) / new_qty
                connection.execute(
                    "INSERT INTO paper_positions VALUES (?, ?, ?, ?) "
                    "ON CONFLICT(account_id, symbol) DO UPDATE SET "
                    "quantity = excluded.quantity, average_cost = excluded.average_cost",
                    (account_id, symbol, round(new_qty, 8), round(new_avg, 8)),
                )
                connection.execute(
                    "UPDATE paper_accounts SET cash = cash - ? WHERE account_id = ?",
                    (notional, account_id),
                )
            elif side == "sell":
                if current is None or current["quantity"] < quantity:
                    reject("Insufficient position to sell.")
                    raise ValueError("Insufficient position to sell.")
                realized = (price - current["average_cost"]) * quantity
                remaining = round(current["quantity"] - quantity, 8)
                if remaining <= 0:
                    connection.execute(
                        "DELETE FROM paper_positions "
                        "WHERE account_id = ? AND symbol = ?",
                        (account_id, symbol),
                    )
                else:
                    connection.execute(
                        "UPDATE paper_positions SET quantity = ? "
                        "WHERE account_id = ? AND symbol = ?",
                        (remaining, account_id, symbol),
                    )
                connection.execute(
                    "UPDATE paper_accounts SET cash = cash + ?, "
                    "realized_pnl = realized_pnl + ? WHERE account_id = ?",
                    (notional, round(realized, 6), account_id),
                )
            else:
                raise ValueError("Side must be buy or sell.")

            order = self._record_order(
                connection,
                account_id=account_id,
                idempotency_key=idempotency_key,
                symbol=symbol,
                side=side,
                quantity=quantity,
                price=price,
                status="filled",
                reason=None,
            )
            connection.commit()
            return order


paper_trading_engine = PaperTradingEngine()
