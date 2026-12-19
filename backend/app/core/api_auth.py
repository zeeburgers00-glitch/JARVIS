import hmac
import ipaddress

from app.core.config import Settings

# Explicit RFC1918 / IPv6 unique-local ranges. ``ipaddress``'s ``is_private``
# also covers documentation and other special registries, which must never
# be treated as a trusted LAN, so the networks are listed directly.
_LAN_V4_NETWORKS = tuple(
    ipaddress.ip_network(cidr) for cidr in ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16")
)
_LAN_V6_NETWORKS = (ipaddress.ip_network("fc00::/7"),)


def _is_loopback(client_host: str | None) -> bool:
    try:
        return ipaddress.ip_address(client_host or "").is_loopback
    except ValueError:
        return False


def _is_lan_address(client_host: str | None) -> bool:
    try:
        address = ipaddress.ip_address(client_host or "")
    except ValueError:
        return False
    networks = (
        _LAN_V4_NETWORKS
        if isinstance(address, ipaddress.IPv4Address)
        else _LAN_V6_NETWORKS
    )
    return any(address in network for network in networks)


def _lan_http_allowed(settings: Settings, client_host: str | None) -> bool:
    """True only for the explicit development LAN opt-in from a private IP."""
    return settings.allow_insecure_lan and _is_lan_address(client_host)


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
    # Meta webhook callbacks authenticate with challenge verification (GET)
    # or HMAC signature validation (POST), not the JARVIS bearer token.
    if not protected or path in {
        f"{prefix}/health",
        f"{prefix}/integrations/whatsapp/webhook",
    }:
        return None

    configured = settings.api_auth_token
    if configured is None or not configured.get_secret_value().strip():
        if settings.environment.lower() == "production":
            return 503, "API authentication is not configured."
        if _is_loopback(client_host) or _lan_http_allowed(settings, client_host):
            return None
        return 503, "API authentication is not configured for non-loopback access."

    if (
        not _is_loopback(client_host)
        and not is_https
        and not _lan_http_allowed(settings, client_host)
    ):
        return 403, "HTTPS is required for non-loopback API access."

    expected = f"Bearer {configured.get_secret_value()}"
    if authorization is None or not hmac.compare_digest(authorization, expected):
        return 401, "A valid bearer token is required."
    return None
