import json
import sqlite3
from pathlib import Path
from threading import RLock

from app.core.config import get_settings
from app.schemas.preferences import AssistantPreferences


class AssistantPreferencesStore:
    """Persist one installation's assistant persona preferences in SQLite."""

    def __init__(self) -> None:
        path = Path(get_settings().registry_db_path)
        if not path.is_absolute():
            path = Path.cwd() / path
        path.parent.mkdir(parents=True, exist_ok=True)
        self._path = path
        self._lock = RLock()
        with sqlite3.connect(self._path) as db:
            db.execute(
                "CREATE TABLE IF NOT EXISTS assistant_preferences "
                "(preference_key TEXT PRIMARY KEY, preference_json TEXT NOT NULL)"
            )
            db.commit()

    def get(self) -> AssistantPreferences:
        with self._lock, sqlite3.connect(self._path) as db:
            row = db.execute(
                "SELECT preference_json FROM assistant_preferences WHERE preference_key='default'"
            ).fetchone()
        if row is None:
            return AssistantPreferences()
        return AssistantPreferences.model_validate_json(row[0])

    def update(self, value: AssistantPreferences) -> AssistantPreferences:
        with self._lock, sqlite3.connect(self._path) as db:
            db.execute(
                "INSERT INTO assistant_preferences VALUES('default', ?) "
                "ON CONFLICT(preference_key) DO UPDATE SET preference_json=excluded.preference_json",
                (value.model_dump_json(),),
            )
            db.commit()
        return value


preferences_store = AssistantPreferencesStore()
