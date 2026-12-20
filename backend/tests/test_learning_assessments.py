from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api.assessments import router
from app.core.assessment_store import AssessmentStore


def test_assessment_records_score_and_pass_status(tmp_path, monkeypatch):
    import app.api.assessments as api

    monkeypatch.setattr(
        api, "assessment_store", AssessmentStore(str(tmp_path / "assessments.sqlite3"))
    )
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    client = TestClient(app)

    response = client.post(
        "/api/v1/learning/courses/youtube-creator-academy/assessments",
        json={
            "title": "Channel fundamentals",
            "questions_total": 10,
            "correct_answers": 8,
            "notes": "Review audience retention.",
        },
    )
    assert response.status_code == 201
    result = response.json()
    assert result["score_percent"] == 80
    assert result["passed"] is True

    listed = client.get(
        "/api/v1/learning/courses/youtube-creator-academy/assessments"
    )
    assert listed.status_code == 200
    assert len(listed.json()) == 1
    assert listed.json()[0]["id"] == result["id"]


def test_assessment_rejects_invalid_course_and_answer_count(tmp_path, monkeypatch):
    import app.api.assessments as api

    monkeypatch.setattr(
        api, "assessment_store", AssessmentStore(str(tmp_path / "assessments.sqlite3"))
    )
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    client = TestClient(app)

    missing = client.post(
        "/api/v1/learning/courses/not-a-course/assessments",
        json={"title": "Quiz", "questions_total": 2, "correct_answers": 1},
    )
    assert missing.status_code == 404

    invalid = client.post(
        "/api/v1/learning/courses/youtube-creator-academy/assessments",
        json={"title": "Quiz", "questions_total": 2, "correct_answers": 3},
    )
    assert invalid.status_code == 422
