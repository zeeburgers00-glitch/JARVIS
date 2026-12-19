import os
import sqlite3
import tempfile
from contextlib import closing
from pathlib import Path


def sqlite_integrity_check(database_path: str | Path) -> bool:
    """Return true only when SQLite reports a clean database."""
    path = Path(database_path)
    if not path.is_file():
        return False
    try:
        with closing(sqlite3.connect(path, timeout=5.0)) as connection:
            rows = connection.execute("PRAGMA integrity_check").fetchall()
        return rows == [("ok",)]
    except sqlite3.Error:
        return False


def backup_sqlite_database(
    source_path: str | Path,
    destination_path: str | Path,
) -> Path:
    """Create an integrity-checked, atomic SQLite backup with private permissions."""
    source = Path(source_path)
    destination = Path(destination_path)
    if not source.is_file():
        raise FileNotFoundError("Source SQLite database does not exist.")
    if source.resolve() == destination.resolve():
        raise ValueError("Backup destination must differ from the source database.")

    destination.parent.mkdir(parents=True, exist_ok=True)
    temporary_path: Path | None = None
    try:
        with tempfile.NamedTemporaryFile(
            prefix=f".{destination.name}.",
            suffix=".tmp",
            dir=destination.parent,
            delete=False,
        ) as temporary:
            temporary_path = Path(temporary.name)

        with (
            closing(sqlite3.connect(source, timeout=5.0)) as source_connection,
            closing(sqlite3.connect(temporary_path, timeout=5.0)) as backup_connection,
        ):
            source_connection.backup(backup_connection)
            result = backup_connection.execute("PRAGMA integrity_check").fetchall()
            if result != [("ok",)]:
                raise sqlite3.DatabaseError("SQLite backup failed integrity_check.")

        if os.name == "posix":
            temporary_path.chmod(0o600)
        os.replace(temporary_path, destination)
        temporary_path = None
        return destination
    finally:
        if temporary_path is not None:
            temporary_path.unlink(missing_ok=True)
