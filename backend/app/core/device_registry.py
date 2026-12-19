import os
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path
from uuid import UUID

from app.schemas.device import DeviceRegistration, RegisteredDevice


class DeviceRegistry:
    """Persist minimal, user-authorized device registration metadata."""

    def __init__(self, storage_path: str | Path) -> None:
        self._path = Path(storage_path)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        with closing(self._connect()) as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute("PRAGMA synchronous=NORMAL")
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS registered_devices (
                    device_id TEXT PRIMARY KEY,
                    device_label TEXT NOT NULL,
                    android_api_level INTEGER,
                    app_version TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    last_seen_at TEXT NOT NULL
                )
                """
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout = 5000")
        connection.execute("PRAGMA synchronous=NORMAL")
        return connection

    def register(self, payload: DeviceRegistration) -> RegisteredDevice:
        now = datetime.now(UTC).isoformat()
        with closing(self._connect()) as connection:
            row = connection.execute(
                "SELECT created_at FROM registered_devices WHERE device_id = ?",
                (str(payload.device_id),),
            ).fetchone()
            created_at = row[0] if row else now
            connection.execute(
                """
                INSERT INTO registered_devices (
                    device_id, device_label, android_api_level, app_version,
                    created_at, last_seen_at
                ) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(device_id) DO UPDATE SET
                    device_label = excluded.device_label,
                    android_api_level = excluded.android_api_level,
                    app_version = excluded.app_version,
                    last_seen_at = excluded.last_seen_at
                """,
                (
                    str(payload.device_id),
                    payload.device_label,
                    payload.android_api_level,
                    payload.app_version,
                    created_at,
                    now,
                ),
            )
            connection.commit()
        return RegisteredDevice(
            device_id=payload.device_id,
            device_label=payload.device_label,
            android_api_level=payload.android_api_level,
            app_version=payload.app_version,
            created_at=created_at,
            last_seen_at=now,
        )

    def list(self) -> list[RegisteredDevice]:
        with closing(self._connect()) as connection:
            rows = connection.execute(
                """
                SELECT device_id, device_label, android_api_level, app_version,
                       created_at, last_seen_at
                FROM registered_devices ORDER BY created_at
                """
            ).fetchall()
        return [
            RegisteredDevice(
                device_id=UUID(row[0]),
                device_label=row[1],
                android_api_level=row[2],
                app_version=row[3],
                created_at=row[4],
                last_seen_at=row[5],
            )
            for row in rows
        ]

    def delete(self, device_id: UUID) -> bool:
        with closing(self._connect()) as connection:
            cursor = connection.execute(
                "DELETE FROM registered_devices WHERE device_id = ?",
                (str(device_id),),
            )
            connection.commit()
            return cursor.rowcount > 0
