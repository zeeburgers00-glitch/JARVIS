import pytest

from app.core.rate_limiter import InMemoryRateLimiter


def test_rate_limiter_allows_limit_then_blocks_until_window_expires() -> None:
    limiter = InMemoryRateLimiter(limit=2, window_seconds=10)

    assert limiter.check("client-a", now=100) == (True, 0)
    assert limiter.check("client-a", now=101) == (True, 0)
    allowed, retry_after = limiter.check("client-a", now=102)
    assert allowed is False
    assert retry_after == 8
    assert limiter.check("client-a", now=110) == (True, 0)


def test_rate_limiter_isolates_clients() -> None:
    limiter = InMemoryRateLimiter(limit=1, window_seconds=60)

    assert limiter.check("client-a", now=1) == (True, 0)
    assert limiter.check("client-a", now=2)[0] is False
    assert limiter.check("client-b", now=2) == (True, 0)


def test_rate_limiter_bounds_client_tracking() -> None:
    limiter = InMemoryRateLimiter(limit=1, window_seconds=60, max_clients=1)

    assert limiter.check("client-a", now=1) == (True, 0)
    assert limiter.check("client-b", now=2) == (False, 60)
    assert limiter.check("client-b", now=61) == (True, 0)


@pytest.mark.parametrize(
    "kwargs",
    [
        {"limit": 0},
        {"window_seconds": 0},
        {"max_clients": 0},
    ],
)
def test_rate_limiter_rejects_invalid_configuration(kwargs) -> None:
    with pytest.raises(ValueError):
        InMemoryRateLimiter(**kwargs)
