from uuid import uuid4

from app.core.device_registry import DeviceRegistry
from app.schemas.device import DeviceRegistration


def test_device_registry_survives_restart_and_updates_last_seen(tmp_path) -> None:
    database = tmp_path / "devices.sqlite3"
    device_id = uuid4()
    payload = DeviceRegistration(
        device_id=device_id,
        device_label="Android phone",
        android_api_level=35,
        app_version="0.1.0",
    )

    first_registry = DeviceRegistry(database)
    first = first_registry.register(payload)
    second = DeviceRegistry(database).register(
        payload.model_copy(update={"device_label": "Renamed phone"})
    )

    assert second.device_label == "Renamed phone"
    assert second.created_at == first.created_at
    assert second.last_seen_at >= first.last_seen_at
    assert DeviceRegistry(database).list() == [second]


def test_device_registry_delete_is_idempotent(tmp_path) -> None:
    registry = DeviceRegistry(tmp_path / "devices.sqlite3")
    device_id = uuid4()
    registry.register(DeviceRegistration(device_id=device_id))

    assert registry.delete(device_id) is True
    assert registry.delete(device_id) is False
    assert registry.list() == []
