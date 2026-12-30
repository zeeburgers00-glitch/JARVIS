import time

from app.core.worker_queue import DurableWorkerQueue


def test_queue_claim_and_complete_are_persistent(tmp_path):
    path = tmp_path / "worker.sqlite3"
    queue = DurableWorkerQueue(path)
    job_id = queue.enqueue("agent.invoke", {"agent_id": "a-1", "input": "hello"})

    claimed = queue.claim_next("worker-1")
    assert claimed is not None
    assert claimed.job_id == job_id
    assert claimed.status == "running"
    assert claimed.attempts == 1
    assert claimed.payload["agent_id"] == "a-1"
    assert queue.claim_next("worker-2") is None

    assert queue.complete(job_id, "worker-1", {"ok": True})
    assert not queue.complete(job_id, "worker-2", {"ok": False})
    restored = DurableWorkerQueue(path).get(job_id)
    assert restored is not None
    assert restored.status == "succeeded"


def test_queue_retries_failed_jobs_with_bounded_attempts(tmp_path):
    queue = DurableWorkerQueue(tmp_path / "worker.sqlite3")
    job_id = queue.enqueue("agent.invoke", {"agent_id": "a-2"}, max_attempts=2)

    first = queue.claim_next("worker-1")
    assert first is not None and first.job_id == job_id
    assert queue.fail(job_id, "worker-1", "temporary provider error")
    assert queue.get(job_id).status == "queued"

    second = queue.claim_next("worker-2")
    assert second is not None and second.attempts == 2
    assert queue.fail(job_id, "worker-2", "provider unavailable")
    assert queue.get(job_id).status == "failed"
    assert queue.claim_next("worker-3") is None


def test_expired_worker_lease_is_reclaimed(tmp_path):
    queue = DurableWorkerQueue(tmp_path / "worker.sqlite3")
    job_id = queue.enqueue("agent.invoke", {"agent_id": "a-3"}, max_attempts=2)

    first = queue.claim_next("worker-lost", lease_seconds=1)
    assert first is not None
    time.sleep(1.05)

    second = queue.claim_next("worker-replacement")
    assert second is not None
    assert second.job_id == job_id
    assert second.attempts == 2
    assert second.worker_id == "worker-replacement"


def test_queue_rejects_invalid_limits(tmp_path):
    queue = DurableWorkerQueue(tmp_path / "worker.sqlite3")
    try:
        queue.enqueue("agent.invoke", {}, max_attempts=0)
    except ValueError:
        pass
    else:
        raise AssertionError("Expected invalid retry limit to be rejected")

    try:
        queue.claim_next("worker-1", lease_seconds=0)
    except ValueError:
        pass
    else:
        raise AssertionError("Expected invalid lease to be rejected")
