import hmac
import ipaddress

from app.core.config import Settings


def api_auth_failure(
    path: str,
    authorization: str | None,
    settings: Settings,
    client_host: str | None = None,
    is_https: bool = False,
) -> tuple[int, str] | None:
    """Return an HTTP failure for protected requests, or None when allowed.

    Development remains convenient on loopback when no token is configured.
    Production fails closed when the owner token is missing. Health is the
    only unauthenticated API route and reveals no configuration or user data.
    """
    prefix = settings.api_prefix.rstrip("/")
    protected = path.startswith(f"{prefix}/") or path in {"/docs", "/redoc", "/openapi.json"}
    if not protected or path == f"{prefix}/health":
        return None

    configured = settings.api_auth_token
    if configured is None or not configured.get_secret_value().strip():
        if settings.environment.lower() == "production":
            return 503, "API authentication is not configured."
        try:
            is_loopback = ipaddress.ip_address(client_host or "").is_loopback
        except ValueError:
            is_loopback = False
        if not is_loopback:
            return 503, "API authentication is not configured for non-loopback access."
        return None

    try:
        is_loopback = ipaddress.ip_address(client_host or "").is_loopback
    except ValueError:
        is_loopback = False
    if not is_loopback and not is_https:
        return 403, "HTTPS is required for non-loopback API access."

    expected = f"Bearer {configured.get_secret_value()}"
    if authorization is None or not hmac.compare_digest(authorization, expected):
        return 401, "A valid bearer token is required."
    return None
