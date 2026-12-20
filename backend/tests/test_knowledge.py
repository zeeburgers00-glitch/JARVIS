from fastapi import FastAPI
from fastapi.testclient import TestClient

import app.api.knowledge as knowledge_api
from app.core.knowledge_store import KnowledgeStore
from app.schemas.knowledge import KnowledgeDocumentCreate

KEY_A = "knowledge-user-a-capability-key-keep-safe-123"
KEY_B = "knowledge-user-b-capability-key-keep-safe-456"


def _client(tmp_path, monkeypatch):
    store = KnowledgeStore(tmp_path / "knowledge.sqlite3")
    monkeypatch.setattr(knowledge_api, "knowledge_store", store)
    app = FastAPI()
    app.include_router(knowledge_api.router, prefix="/api/v1")
    return TestClient(app), store


def test_add_search_and_delete_document(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    headers = {"X-JARVIS-Memory-Key": KEY_A}
    added = client.post(
        "/api/v1/knowledge/documents",
        headers=headers,
        json={
            "title": "Local-first architecture",
            "source": "architecture-notes.md",
            "content": "JARVIS uses a local-first architecture with private SQLite storage. "
            "Retrieval returns source citations for relevant chunks.",
        },
    )
    assert added.status_code == 201
    document_id = added.json()["document_id"]
    assert added.json()["chunk_count"] == 1

    found = client.get(
        "/api/v1/knowledge/search",
        headers=headers,
        params={"query": "private SQLite citations"},
    )
    assert found.status_code == 200
    assert found.json()["count"] == 1
    assert found.json()["items"][0]["citation_id"].startswith(f"kb:{document_id}:")
    assert found.json()["items"][0]["source"] == "architecture-notes.md"

    deleted = client.delete(f"/api/v1/knowledge/documents/{document_id}", headers=headers)
    assert deleted.status_code == 204
    assert client.get(
        "/api/v1/knowledge/search",
        headers=headers,
        params={"query": "SQLite"},
    ).json()["count"] == 0


def test_knowledge_documents_are_partitioned_by_capability_key(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    client.post(
        "/api/v1/knowledge/documents",
        headers={"X-JARVIS-Memory-Key": KEY_A},
        json={"title": "Private", "source": "private.txt", "content": "unique zebra phrase"},
    )
    result = client.get(
        "/api/v1/knowledge/search",
        headers={"X-JARVIS-Memory-Key": KEY_B},
        params={"query": "zebra"},
    )
    assert result.status_code == 200
    assert result.json()["count"] == 0


def test_knowledge_bounds_and_chunking(tmp_path, monkeypatch):
    client, store = _client(tmp_path, monkeypatch)
    headers = {"X-JARVIS-Memory-Key": KEY_A}
    invalid = client.post(
        "/api/v1/knowledge/documents",
        headers=headers,
        json={"title": "x", "source": "x", "content": " "},
    )
    assert invalid.status_code == 422

    long_text = "Important knowledge sentence. " * 150
    created = store.add(
        KEY_A,
        KnowledgeDocumentCreate(
            title="Long note", source="long.txt", content=long_text
        ),
    )
    assert created.chunk_count > 1
    results = store.search(KEY_A, "important knowledge", limit=50)
    assert 1 <= len(results) <= 10


def test_invalid_key_is_rejected(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    response = client.get(
        "/api/v1/knowledge/search",
        headers={"X-JARVIS-Memory-Key": "short"},
        params={"query": "anything"},
    )
    assert response.status_code == 422
