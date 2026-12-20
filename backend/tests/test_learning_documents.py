from fastapi import FastAPI
from fastapi.testclient import TestClient

import app.api.learning as learning_api
from app.core.knowledge_store import KnowledgeStore

KEY = "course-learning-key-keep-private-0123456789"


def _client(tmp_path, monkeypatch):
    store = KnowledgeStore(tmp_path / "course-knowledge.sqlite3")
    monkeypatch.setattr(learning_api, "knowledge_store", store)
    app = FastAPI()
    app.include_router(learning_api.router, prefix="/api/v1")
    return TestClient(app)


def test_course_document_ingestion_search_and_delete(tmp_path, monkeypatch):
    client = _client(tmp_path, monkeypatch)
    headers = {"X-JARVIS-Memory-Key": KEY}
    course_id = "amazon-seller-university"
    created = client.post(
        f"/api/v1/learning/courses/{course_id}/documents",
        headers=headers,
        json={
            "title": "Amazon listing notes",
            "source": "my-notes.md",
            "content": "A strong product listing uses relevant keywords, clear images, "
            "accurate bullet points, and truthful product details.",
        },
    )
    assert created.status_code == 201
    document = created.json()
    assert document["course_id"] == course_id
    assert document["chunk_count"] == 1

    listed = client.get(
        f"/api/v1/learning/courses/{course_id}/documents", headers=headers
    )
    assert listed.status_code == 200
    assert listed.json()[0]["document_id"] == document["document_id"]

    found = client.get(
        f"/api/v1/learning/courses/{course_id}/knowledge",
        headers=headers,
        params={"q": "product listing keywords"},
    )
    assert found.status_code == 200
    assert found.json()["count"] == 1
    assert found.json()["items"][0]["source"] == "my-notes.md"

    deleted = client.delete(
        f"/api/v1/learning/courses/{course_id}/documents/{document['document_id']}",
        headers=headers,
    )
    assert deleted.status_code == 204
    assert client.get(
        f"/api/v1/learning/courses/{course_id}/documents", headers=headers
    ).json() == []


def test_course_documents_reject_unknown_course_and_bad_key(tmp_path, monkeypatch):
    client = _client(tmp_path, monkeypatch)
    response = client.post(
        "/api/v1/learning/courses/not-a-real-course/documents",
        headers={"X-JARVIS-Memory-Key": KEY},
        json={"title": "Notes", "source": "notes.md", "content": "some content"},
    )
    assert response.status_code == 404

    response = client.get(
        "/api/v1/learning/courses/amazon-seller-university/documents",
        headers={"X-JARVIS-Memory-Key": "bad"},
    )
    assert response.status_code == 422
