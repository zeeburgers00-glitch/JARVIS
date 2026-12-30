import json
import os
import sqlite3
import time
from contextlib import closing
from dataclasses import dataclass
from pathlib import Path
from typing import Any
from uuid import uuid4


@dataclass(frozen=True)
class WorkerJob:
    job_id: str
    job_type: str
    payload: dict[str, Any]
    status: str
    attempts: int
    max_attempts: int
    worker_id: str | None
    lease_until: float | None


class DurableWorkerQueue:
    """Small SQLite-backed queue foundation with atomic claims and expiring leases.

    This is intended for development and single-host deployments. A multi-replica
    production worker fleet should move the same contract to PostgreSQL/Redis.
    """

    def __init__(self, storage_path: str | Path, busy_timeout_seconds: float = 5.0):
        self._path = Path(storage_path)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._busy_timeout = max(0.1, busy_timeout_seconds)
        with closing(self._connect()) as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS worker_jobs (
                    job_id TEXT PRIMARY KEY,
                    job_type TEXT NOT NULL,
                    payload_json TEXT NOT NULL,
                    result_json TEXT,
                    status TEXT NOT NULL,
                    attempts INTEGER NOT NULL DEFAULT 0,
                    max_attempts INTEGER NOT NULL,
                    worker_id TEXT,
                    lease_until REAL,
                    available_at REAL NOT NULL,
                    last_error TEXT,
                    created_at REAL NOT NULL,
                    updated_at REAL NOT NULL
                )
                """
            )
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_worker_jobs_claim "
                "ON worker_jobs(status, available_at, created_at)"
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=self._busy_timeout)
        connection.row_factory = sqlite3.Row
        connection.execute(f"PRAGMA busy_timeout={int(self._busy_timeout * 1000)}")
        return connection

    @staticmethod
    def _to_job(row: sqlite3.Row) -> WorkerJob:
        return WorkerJob(
            job_id=row["job_id"],
            job_type=row["job_type"],
            payload=json.loads(row["payload_json"]),
            status=row["status"],
            attempts=row["attempts"],
            max_attempts=row["max_attempts"],
            worker_id=row["worker_id"],
            lease_until=row["lease_until"],
        )

    def enqueue(
        self,
        job_type: str,
        payload: dict[str, Any],
        *,
        max_attempts: int = 3,
        delay_seconds: float = 0,
    ) -> str:
        if not job_type or len(job_type) > 100:
            raise ValueError("job_type must contain 1 to 100 characters.")
        if max_attempts < 1 or max_attempts > 20:
            raise ValueError("max_attempts must be between 1 and 20.")
        if delay_seconds < 0 or delay_seconds > 86_400:
            raise ValueError("delay_seconds must be between 0 and 86400.")
        payload_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
        now = time.time()
        job_id = str(uuid4())
        with closing(self._connect()) as connection:
            connection.execute(
                """
                INSERT INTO worker_jobs (
                    job_id, job_type, payload_json, status, attempts, max_attempts,
                    available_at, created_at, updated_at
                ) VALUES (?, ?, ?, 'queued', 0, ?, ?, ?, ?)
                """,
                (job_id, job_type, payload_json, max_attempts,
                 now + delay_seconds, now, now),
            )
            connection.commit()
        return job_id

    def claim_next(self, worker_id: str, *, lease_seconds: float = 60) -> WorkerJob | None:
        if not worker_id or len(worker_id) > 120:
            raise ValueError("worker_id must contain 1 to 120 characters.")
        if lease_seconds < 1 or lease_seconds > 3600:
            raise ValueError("lease_seconds must be between 1 and 3600.")
        now = time.time()
        with closing(self._connect()) as connection:
            connection.execute("BEGIN IMMEDIATE")
            connection.execute(
                """
                UPDATE worker_jobs
                SET status = CASE WHEN attempts >= max_attempts THEN 'failed' ELSE 'queued' END,
                    worker_id = NULL, lease_until = NULL, updated_at = ?
                WHERE status = 'running' AND lease_until <= ?
                """,
                (now, now),
            )
            row = connection.execute(
                """
                SELECT * FROM worker_jobs
                WHERE status = 'queued' AND available_at <= ?
                ORDER BY created_at, job_id
                LIMIT 1
                """,
                (now,),
            ).fetchone()
            if row is None:
                connection.commit()
                return None
            attempts = row["attempts"] + 1
            lease_until = now + lease_seconds
            connection.execute(
                """
                UPDATE worker_jobs
                SET status='running', attempts=?, worker_id=?, lease_until=?, updated_at=?
                WHERE job_id=? AND status='queued'
                """,
                (attempts, worker_id, lease_until, now, row["job_id"]),
            )
            claimed = connection.execute(
                "SELECT * FROM worker_jobs WHERE job_id=?", (row["job_id"],)
            ).fetchone()
            connection.commit()
        return self._to_job(claimed) if claimed else None

    def complete(self, job_id: str, worker_id: str, result: dict[str, Any]) -> bool:
        result_json = json.dumps(result, ensure_ascii=False, separators=(",", ":"))
        now = time.time()
        with closing(self._connect()) as connection:
            cursor = connection.execute(
                """
                UPDATE worker_jobs
                SET status='succeeded', result_json=?, worker_id=NULL,
                    lease_until=NULL, updated_at=?
                WHERE job_id=? AND status='running' AND worker_id=?
                """,
                (result_json, now, job_id, worker_id),
            )
            connection.commit()
            return cursor.rowcount == 1

    def fail(self, job_id: str, worker_id: str, error: str, *, retry: bool = True) -> bool:
        now = time.time()
        safe_error = error[:500]
        with closing(self._connect()) as connection:
            row = connection.execute(
                """
                SELECT attempts, max_attempts FROM worker_jobs
                WHERE job_id=? AND status='running' AND worker_id=?
                """,
                (job_id, worker_id),
            ).fetchone()
            if row is None:
                return False
            status = "queued" if retry and row["attempts"] < row["max_attempts"] else "failed"
            cursor = connection.execute(
                """
                UPDATE worker_jobs
                SET status=?, last_error=?, worker_id=NULL, lease_until=NULL, updated_at=?
                WHERE job_id=? AND status='running' AND worker_id=?
                """,
                (status, safe_error, now, job_id, worker_id),
            )
            connection.commit()
            return cursor.rowcount == 1

    def get(self, job_id: str) -> WorkerJob | None:
        with closing(self._connect()) as connection:
            row = connection.execute(
                "SELECT * FROM worker_jobs WHERE job_id=?", (job_id,)
            ).fetchone()
        return self._to_job(row) if row else None
