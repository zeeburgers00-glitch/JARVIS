import sqlite3

from app.core.device_registry import DeviceRegistry
from app.core.registry_store import RegistryStore
from app.core.workflow_orchestrator import WorkflowOrchestrator


def _journal_mode(path) -> str:
    with sqlite3.connect(path) as connection:
        return connection.execute("PRAGMA journal_mode").fetchone()[0]


def test_all_persistent_stores_use_write_ahead_logging(tmp_path) -> None:
    registry_path = tmp_path / "registries.sqlite3"
    workflow_path = tmp_path / "workflows.sqlite3"
    devices_path = tmp_path / "devices.sqlite3"

    RegistryStore(registry_path, "agents")
    WorkflowOrchestrator(workflow_path)
    DeviceRegistry(devices_path)

    assert _journal_mode(registry_path) == "wal"
    assert _journal_mode(workflow_path) == "wal"
    assert _journal_mode(devices_path) == "wal"



def test_all_sqlite_connections_apply_normal_synchronous_mode(tmp_path) -> None:
    registry = RegistryStore(tmp_path / "registries.sqlite3", "agents")
    workflow = WorkflowOrchestrator(tmp_path / "workflows.sqlite3")
    devices = DeviceRegistry(tmp_path / "devices.sqlite3")

    connections = [registry._connect(), workflow._connect(), devices._connect()]
    try:
        modes = [
            connection.execute("PRAGMA synchronous").fetchone()[0]
            for connection in connections
        ]
    finally:
        for connection in connections:
            connection.close()

    # SQLite reports 1 for NORMAL.
    assert modes == [1, 1, 1]
