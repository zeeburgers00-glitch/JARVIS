"""Tests for the business-course catalog (YouTube/ecommerce/marketing)."""

import pytest

from app.core import business_courses  # noqa: F401  (registers into COURSE_INDEX)
from app.core.business_courses import BUSINESS_COURSE_INDEX, BUSINESS_COURSES
from app.core.learning_catalog import COURSE_INDEX, COURSES, LearningLab


def test_business_catalog_ids_unique_and_disjoint_from_core() -> None:
    ids = [course.course_id for course in BUSINESS_COURSES]
    assert len(ids) == len(set(ids)) == len(BUSINESS_COURSE_INDEX)
    core_ids = {course.course_id for course in COURSES}
    assert set(ids).isdisjoint(core_ids)


def test_business_courses_registered_in_shared_index() -> None:
    for course in BUSINESS_COURSES:
        assert COURSE_INDEX[course.course_id] is course


def test_every_business_course_has_lessons_and_https_url() -> None:
    assert len(BUSINESS_COURSES) >= 15
    for course in BUSINESS_COURSES:
        assert len(course.lessons) >= 4, course.course_id
        assert course.source_url.startswith("https://"), course.course_id
        assert course.skills, course.course_id


def test_requested_tracks_are_covered() -> None:
    categories = {course.category for course in BUSINESS_COURSES}
    assert {"youtube", "ecommerce-amazon", "ecommerce-shopify", "reselling",
            "marketing", "ai-automation", "freelancing",
            "video-editing"} <= categories


def test_learning_lab_tracks_business_progress_per_user() -> None:
    lab = LearningLab()
    lab.complete_lesson("owner", "youtube-automation-faceless", "ya-01", score=0.7)
    assert lab.mastery("owner", "youtube-automation-faceless") == pytest.approx(0.2)
    assert lab.weak_lessons("owner", "youtube-automation-faceless") == ["ya-01"]
    assert lab.mastery("second-user", "youtube-automation-faceless") == 0.0
    nxt = lab.next_lesson("owner", "youtube-automation-faceless")
    assert nxt is not None and nxt.lesson_id == "ya-02"
