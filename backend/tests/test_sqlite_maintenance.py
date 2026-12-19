import sqlite3

import pytest

from app.core.sqlite_maintenance import (
    backup_sqlite_database,
    sqlite_integrity_check,
)


def test_sqlite_integrity_check_and_atomic_backup(tmp_path) -> None:
    source = tmp_path / "source.sqlite3"
    backup = tmp_path / "backups" / "source-backup.sqlite3"
    with sqlite3.connect(source) as connection:
        connection.execute("CREATE TABLE records (record_id INTEGER PRIMARY KEY, value TEXT)")
        connection.execute("INSERT INTO records(value) VALUES ('private-data')")

    assert sqlite_integrity_check(source) is True
    assert sqlite_integrity_check(tmp_path / "missing.sqlite3") is False

    assert backup_sqlite_database(source, backup) == backup
    assert sqlite_integrity_check(backup) is True
    with sqlite3.connect(backup) as connection:
        assert connection.execute("SELECT value FROM records").fetchone() == ("private-data",)


def test_backup_rejects_missing_source_and_same_path(tmp_path) -> None:
    missing = tmp_path / "missing.sqlite3"
    with pytest.raises(FileNotFoundError):
        backup_sqlite_database(missing, tmp_path / "backup.sqlite3")

    source = tmp_path / "source.sqlite3"
    sqlite3.connect(source).close()
    with pytest.raises(ValueError):
        backup_sqlite_database(source, source)
