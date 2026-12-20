from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app, client=("127.0.0.1", 34567))


def test_assistant_persona_settings_round_trip() -> None:
    updated = client.put("/api/v1/settings/assistant/persona", json={
        "voice_gender": "male",
        "voice_id": "default",
        "emotion_style": "empathetic",
        "response_warmth": 85,
        "use_natural_emotion": False,
    })
    assert updated.status_code == 200
    assert updated.json()["voice_gender"] == "male"
    assert updated.json()["emotion_style"] == "empathetic"
    assert updated.json()["use_natural_emotion"] is False

    fetched = client.get("/api/v1/settings/assistant/persona")
    assert fetched.status_code == 200
    assert fetched.json() == updated.json()


def test_assistant_persona_rejects_invalid_options() -> None:
    response = client.put("/api/v1/settings/assistant/persona", json={
        "voice_gender": "robot",
        "emotion_style": "angry",
        "response_warmth": 500,
    })
    assert response.status_code == 422
