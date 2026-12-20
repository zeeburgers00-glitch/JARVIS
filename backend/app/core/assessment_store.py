import os
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path
from uuid import uuid4

from app.core.config import get_settings
from app.schemas.assessment import AssessmentCreate, AssessmentRecord


class AssessmentStore:
    """Persists learner-submitted assessment results; it does not claim model training."""

    def __init__(self, path: str | None = None) -> None:
        self.path = Path(path or get_settings().registry_db_path)
        if not self.path.is_absolute():
            self.path = Path.cwd() / self.path
        self.path.parent.mkdir(parents=True, exist_ok=True)
        with closing(self._connect()) as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.execute("""CREATE TABLE IF NOT EXISTS learning_assessments (
                id TEXT PRIMARY KEY, course_id TEXT NOT NULL, title TEXT NOT NULL,
                questions_total INTEGER NOT NULL, correct_answers INTEGER NOT NULL,
                score_percent INTEGER NOT NULL, passed INTEGER NOT NULL,
                notes TEXT NOT NULL, created_at TEXT NOT NULL)""")
            db.execute(
                "CREATE INDEX IF NOT EXISTS idx_learning_assessments_course "
                "ON learning_assessments(course_id, created_at)"
            )
            db.commit()
        if os.name == "posix":
            self.path.chmod(0o600)

    def _connect(self) -> sqlite3.Connection:
        db = sqlite3.connect(self.path, timeout=5.0)
        db.execute("PRAGMA busy_timeout=5000")
        return db

    def create(self, course_id: str, payload: AssessmentCreate) -> AssessmentRecord:
        if payload.correct_answers > payload.questions_total:
            raise ValueError("Correct answers cannot exceed total questions.")
        score = round(payload.correct_answers * 100 / payload.questions_total)
        record = AssessmentRecord(
            id=str(uuid4()),
            course_id=course_id,
            **payload.model_dump(),
            score_percent=score,
            passed=score >= 70,
            created_at=datetime.now(UTC).isoformat(),
        )
        with closing(self._connect()) as db:
            db.execute(
                """INSERT INTO learning_assessments
                (id, course_id, title, questions_total, correct_answers, score_percent,
                 passed, notes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                (
                    record.id,
                    record.course_id,
                    record.title,
                    record.questions_total,
                    record.correct_answers,
                    record.score_percent,
                    int(record.passed),
                    record.notes,
                    record.created_at,
                ),
            )
            db.commit()
        return record

    def list_for_course(self, course_id: str) -> list[AssessmentRecord]:
        with closing(self._connect()) as db:
            rows = db.execute(
                """SELECT id, course_id, title, questions_total, correct_answers,
                score_percent, passed, notes, created_at FROM learning_assessments
                WHERE course_id=? ORDER BY created_at DESC""",
                (course_id,),
            ).fetchall()
        return [
            AssessmentRecord(
                id=row[0],
                course_id=row[1],
                title=row[2],
                questions_total=row[3],
                correct_answers=row[4],
                score_percent=row[5],
                passed=bool(row[6]),
                notes=row[7],
                created_at=row[8],
            )
            for row in rows
        ]


assessment_store = AssessmentStore()
