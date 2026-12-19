"""Tests for the Learning Lab catalog and per-user progress tracking."""

import pytest

from app.core.learning_catalog import COURSE_INDEX, COURSES, LearningLab


def test_catalog_ids_are_unique() -> None:
    ids = [course.course_id for course in COURSES]
    assert len(ids) == len(set(ids))
    # COURSE_INDEX is a superset: business courses register into it too.
    assert set(ids) <= set(COURSE_INDEX)
    for course in COURSES:
        assert COURSE_INDEX[course.course_id] is course


def test_every_course_has_lessons_and_safe_url() -> None:
    assert len(COURSES) >= 15
    for course in COURSES:
        assert course.lessons, course.course_id
        assert course.source_url.startswith("https://")
        assert course.skills
        lesson_ids = [lesson.lesson_id for lesson in course.lessons]
        assert len(lesson_ids) == len(set(lesson_ids))


def test_progress_mastery_and_next_lesson() -> None:
    lab = LearningLab()
    course = COURSE_INDEX["python-foundations"]
    lab.complete_lesson("user-a", course.course_id, course.lessons[0].lesson_id)
    assert lab.mastery("user-a", course.course_id) == pytest.approx(
        1 / len(course.lessons)
    )
    nxt = lab.next_lesson("user-a", course.course_id)
    assert nxt is not None
    assert nxt.lesson_id == course.lessons[1].lesson_id


def test_weak_lessons_are_low_scores_only() -> None:
    lab = LearningLab()
    lab.complete_lesson("u", "python-foundations", "py-01", score=0.95)
    lab.complete_lesson("u", "python-foundations", "py-02", score=0.4)
    assert lab.weak_lessons("u", "python-foundations") == ["py-02"]


def test_user_progress_is_isolated() -> None:
    lab = LearningLab()
    lab.complete_lesson("user-a", "fastapi-backend", "fa-01")
    assert lab.mastery("user-a", "fastapi-backend") > 0.0
    assert lab.mastery("user-b", "fastapi-backend") == 0.0
    assert lab.next_lesson("user-b", "fastapi-backend") is not None


def test_unknown_course_or_lesson_rejected() -> None:
    lab = LearningLab()
    with pytest.raises(ValueError):
        lab.complete_lesson("u", "no-such-course", "x-01")
    with pytest.raises(ValueError):
        lab.complete_lesson("u", "python-foundations", "no-such-lesson")
    with pytest.raises(ValueError):
        lab.complete_lesson("u", "python-foundations", "py-01", score=1.5)


def test_recommendation_prefers_weakest_started_course() -> None:
    lab = LearningLab()
    lab.complete_lesson("u", "python-foundations", "py-01")
    lab.complete_lesson("u", "fastapi-backend", "fa-01")
    lab.complete_lesson("u", "fastapi-backend", "fa-02")
    lab.complete_lesson("u", "fastapi-backend", "fa-03")
    recommended = lab.recommend_next("u")
    assert recommended is not None
    assert recommended.course_id == "python-foundations"


def test_export_progress_is_json_safe_snapshot() -> None:
    lab = LearningLab()
    lab.complete_lesson("u", "python-foundations", "py-01", score=0.9)
    snapshot = lab.export_progress("u")
    assert snapshot["completed"] == {"python-foundations": ["py-01"]}
    assert snapshot["scores"] == {"python-foundations": {"py-01": 0.9}}
    assert lab.export_progress("nobody") == {"completed": {}, "scores": {}}
