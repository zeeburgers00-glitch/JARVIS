from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app, client=("127.0.0.1", 12345))


def test_learning_catalog_has_courses_and_categories():
    response = client.get("/api/v1/learning/courses")
    assert response.status_code == 200
    courses = response.json()
    assert len(courses) >= 35
    assert any(item["id"] == "amazon-seller-university" for item in courses)
    assert any(item["id"] == "youtube-creator-academy" for item in courses)
    categories = client.get("/api/v1/learning/categories")
    assert categories.status_code == 200
    assert any(item["id"] == "ai_automation" for item in categories.json())


def test_learning_catalog_search_and_category_filter():
    response = client.get("/api/v1/learning/courses", params={"category": "amazon"})
    assert response.status_code == 200
    assert response.json()
    assert all(item["category"] == "amazon" for item in response.json())
    search = client.get("/api/v1/learning/courses", params={"q": "YouTube"})
    assert search.status_code == 200
    assert any("YouTube" in item["title"] for item in search.json())


def test_learning_progress_persists_and_validates():
    course_id = "amazon-seller-university"
    payload = {"status": "in_progress", "progress_percent": 35, "notes": "Study product fees"}
    response = client.put(f"/api/v1/learning/courses/{course_id}/progress", json=payload)
    assert response.status_code == 200
    assert response.json()["progress_percent"] == 35
    assert response.json()["notes"] == "Study product fees"
    fetched = client.get(f"/api/v1/learning/courses/{course_id}/progress")
    assert fetched.status_code == 200
    assert fetched.json()["status"] == "in_progress"
    invalid = client.put(f"/api/v1/learning/courses/{course_id}/progress", json={**payload, "progress_percent": 120})
    assert invalid.status_code == 422


def test_learning_progress_rejects_unknown_course():
    response = client.put("/api/v1/learning/courses/not-real/progress", json={"status": "saved"})
    assert response.status_code == 404



def test_expanded_learning_catalog_includes_requested_course_families():
    response = client.get("/api/v1/learning/courses")
    assert response.status_code == 200
    courses = {item["id"]: item for item in response.json()}
    expected = {
        "saad-rashid-youtube-automation", "fabio-morena-faceless-youtube",
        "think-media", "spocket-dropshipping-101", "hubspot-email-marketing",
        "google-ai-skills", "coursera-prompt-engineering", "zapier-academy",
        "openlearn", "saylor-academy", "khan-academy-finance",
        "adobe-learn", "cme-institute", "binance-academy", "tradingview-education",
    }
    assert expected.issubset(courses)
    assert all(courses[item]["url"].startswith("https://") for item in expected)


def test_expanded_catalog_categories_are_filterable():
    for category in ("youtube", "shopify", "marketing", "ai_automation", "business", "trading_education"):
        response = client.get("/api/v1/learning/courses", params={"category": category})
        assert response.status_code == 200
        assert response.json()
        assert all(item["category"] == category for item in response.json())
