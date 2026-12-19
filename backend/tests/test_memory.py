from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import memory as memory_api
from app.core.memory_store import MemoryStore

KEY_A = "user-a-memory-key-keep-this-secret-123456"
KEY_B = "user-b-memory-key-keep-this-secret-654321"


def _client(tmp_path, monkeypatch):
    store = MemoryStore(tmp_path / "memory.sqlite3")
    monkeypatch.setattr(memory_api, "memory_store", store)
    app = FastAPI()
    app.include_router(memory_api.router, prefix="/api/v1")
    return TestClient(app), store


def test_memory_create_search_and_delete(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    headers = {"X-JARVIS-Memory-Key": KEY_A}
    created = client.post("/api/v1/memory", headers=headers, json={
        "title": "Project choice",
        "content": "JARVIS should remain local-first.",
        "kind": "decision",
    })
    assert created.status_code == 201
    memory_id = created.json()["memory_id"]

    found = client.get("/api/v1/memory", headers=headers, params={"query": "local-first"})
    assert found.status_code == 200
    assert found.json()["count"] == 1
    assert found.json()["items"][0]["memory_id"] == memory_id

    deleted = client.delete(f"/api/v1/memory/{memory_id}", headers=headers)
    assert deleted.status_code == 204
    assert client.get("/api/v1/memory", headers=headers).json()["count"] == 0


def test_memory_scopes_are_isolated(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    created = client.post("/api/v1/memory", headers={
        "X-JARVIS-Memory-Key": KEY_A,
    }, json={"title": "Private", "content": "Only in A", "kind": "note"})
    memory_id = created.json()["memory_id"]

    assert client.get("/api/v1/memory", headers={
        "X-JARVIS-Memory-Key": KEY_B,
    }).json()["count"] == 0
    assert client.delete(f"/api/v1/memory/{memory_id}", headers={
        "X-JARVIS-Memory-Key": KEY_B,
    }).status_code == 404


def test_memory_rejects_short_key_and_bounds_input(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    short = client.get("/api/v1/memory", headers={"X-JARVIS-Memory-Key": "short"})
    assert short.status_code == 422

    too_long = client.post("/api/v1/memory", headers={
        "X-JARVIS-Memory-Key": KEY_A,
    }, json={"title": "x" * 161, "content": "valid"})
    assert too_long.status_code == 422


def test_memory_key_is_not_persisted_in_database(tmp_path, monkeypatch):
    _, store = _client(tmp_path, monkeypatch)
    store.create(KEY_A, __import__("app.schemas.memory", fromlist=["MemoryCreate"]).MemoryCreate(
        title="Test", content="secret data"
    ))
    raw = (tmp_path / "memory.sqlite3").read_bytes()
    assert KEY_A.encode() not in raw
