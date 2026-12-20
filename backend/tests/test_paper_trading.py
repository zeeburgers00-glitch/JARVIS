"""Tests for the paper-trading ledger (simulated fills, risk limits)."""

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import trading as trading_api
from app.core.paper_trading import PaperTradingEngine


def _engine(tmp_path):
    return PaperTradingEngine(tmp_path / "paper.sqlite3")


def test_buy_sell_updates_cash_position_and_pnl(tmp_path):
    engine = _engine(tmp_path)
    account = engine.create_account("Sim", 10_000)
    aid = account["account_id"]

    bought = engine.place_order(aid, "BTC", "buy", 10, 100, "buy-key-0001")
    assert bought["status"] == "filled"
    after_buy = engine.get_account(aid)
    assert after_buy["cash"] == 9_000
    assert after_buy["positions"] == [
        {"symbol": "BTC", "quantity": 10, "average_cost": 100}
    ]

    engine.place_order(aid, "BTC", "sell", 4, 120, "sell-key-001")
    after_sell = engine.get_account(aid)
    assert after_sell["cash"] == 9_480
    assert after_sell["realized_pnl"] == 80
    assert after_sell["positions"][0]["quantity"] == 6


def test_position_fraction_risk_limit_rejects_oversized_buy(tmp_path):
    engine = _engine(tmp_path)
    aid = engine.create_account("Sim", 10_000)["account_id"]
    with pytest.raises(ValueError, match="Risk limit"):
        engine.place_order(aid, "ETH", "buy", 100, 100, "big-buy-001")
    orders = engine.list_orders(aid)
    assert orders[0]["status"] == "rejected"


def test_insufficient_cash_and_position_rejected(tmp_path):
    engine = _engine(tmp_path)
    aid = engine.create_account("Sim", 10_000)["account_id"]
    # Four positions at/below the 25% symbol cap leave cash (2300) below
    # the next order's notional (2400) while equity stays 10000.
    engine.place_order(aid, "BTC", "buy", 25, 100, "seed-buy-001")
    engine.place_order(aid, "ETH", "buy", 25, 100, "seed-buy-002")
    engine.place_order(aid, "SOL", "buy", 25, 100, "seed-buy-003")
    engine.place_order(aid, "ADA", "buy", 2, 100, "seed-buy-004")
    assert engine.get_account(aid)["cash"] == 2300
    with pytest.raises(ValueError, match="Insufficient paper cash"):
        engine.place_order(aid, "DOT", "buy", 24, 100, "cash-key-001")
    with pytest.raises(ValueError, match="Insufficient position"):
        engine.place_order(aid, "XRP", "sell", 1, 100, "pos-key-0001")

def test_idempotency_key_prevents_double_fill(tmp_path):
    engine = _engine(tmp_path)
    aid = engine.create_account("Sim", 10_000)["account_id"]
    first = engine.place_order(aid, "SOL", "buy", 5, 100, "dup-key-0001")
    second = engine.place_order(aid, "SOL", "buy", 5, 100, "dup-key-0001")
    assert second["order_id"] == first["order_id"]
    assert engine.get_account(aid)["cash"] == 9_500


def test_emergency_stop_blocks_and_live_mode_rejected(tmp_path):
    engine = _engine(tmp_path)
    aid = engine.create_account("Sim", 10_000)["account_id"]
    engine.set_emergency_stop(aid, True)
    with pytest.raises(ValueError, match="Emergency stop"):
        engine.place_order(aid, "BTC", "buy", 1, 100, "stop-key-001")
    engine.set_emergency_stop(aid, False)
    with pytest.raises(ValueError, match="Live trading is disabled"):
        engine.place_order(aid, "BTC", "buy", 1, 100, "live-key-001", mode="live")


def test_trading_api_live_mode_is_409(tmp_path, monkeypatch):
    engine = _engine(tmp_path)
    monkeypatch.setattr(trading_api, "paper_trading_engine", engine)
    app = FastAPI()
    app.include_router(trading_api.router, prefix="/api/v1")
    client = TestClient(app)

    created = client.post(
        "/api/v1/trading/paper/accounts",
        json={"name": "Sim", "starting_cash": 5000},
    )
    assert created.status_code == 201
    aid = created.json()["account_id"]

    live = client.post(
        "/api/v1/trading/paper/orders",
        json={
            "account_id": aid,
            "symbol": "BTC",
            "side": "buy",
            "quantity": 1,
            "price": 100,
            "idempotency_key": "api-live-001",
            "mode": "live",
        },
    )
    assert live.status_code == 409

    paper = client.post(
        "/api/v1/trading/paper/orders",
        json={
            "account_id": aid,
            "symbol": "BTC",
            "side": "buy",
            "quantity": 1,
            "price": 100,
            "idempotency_key": "api-paper-01",
        },
    )
    assert paper.status_code == 201
    assert paper.json()["status"] == "filled"
