from collections import OrderedDict
from math import ceil
from threading import Lock
from time import monotonic


class InMemoryRateLimiter:
    """Small bounded fixed-window limiter for a single backend process."""

    def __init__(
        self,
        limit: int = 120,
        window_seconds: int = 60,
        max_clients: int = 10_000,
    ) -> None:
        if limit < 1 or window_seconds < 1 or max_clients < 1:
            raise ValueError("Rate limiter settings must be positive.")
        self._limit = limit
        self._window = window_seconds
        self._max_clients = max_clients
        self._clients: OrderedDict[str, tuple[float, int]] = OrderedDict()
        self._lock = Lock()

    def check(self, client_key: str, now: float | None = None) -> tuple[bool, int]:
        current = monotonic() if now is None else now
        with self._lock:
            entry = self._clients.get(client_key)
            if entry is None or current - entry[0] >= self._window:
                if entry is None and len(self._clients) >= self._max_clients:
                    expired = [
                        key for key, (started, _) in self._clients.items()
                        if current - started >= self._window
                    ]
                    for key in expired:
                        self._clients.pop(key, None)
                if entry is None and len(self._clients) >= self._max_clients:
                    return False, self._window
                self._clients[client_key] = (current, 1)
                self._clients.move_to_end(client_key)
                return True, 0

            started, count = entry
            if count >= self._limit:
                return False, max(1, ceil(self._window - (current - started)))
            self._clients[client_key] = (started, count + 1)
            self._clients.move_to_end(client_key)
            return True, 0
