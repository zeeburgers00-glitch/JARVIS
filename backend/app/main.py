import logging

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.routes import router
from app.core.api_auth import api_auth_failure
from app.core.config import get_settings
from app.core.rate_limiter import InMemoryRateLimiter
from app.core.request_limits import RequestBodyLimitMiddleware

settings = get_settings()
logging.basicConfig(level=getattr(logging, settings.log_level.upper(), logging.INFO))

app = FastAPI(
    title=settings.app_name,
    version=settings.app_version,
    description="Foundation API for the JARVIS Android assistant.",
)
app.include_router(router, prefix=settings.api_prefix)
app.add_middleware(
    RequestBodyLimitMiddleware,
    max_bytes=settings.max_request_body_bytes,
)
rate_limiter = InMemoryRateLimiter(
    limit=settings.rate_limit_requests,
    window_seconds=settings.rate_limit_window_seconds,
    max_clients=settings.rate_limit_max_clients,
)


@app.middleware("http")
async def harden_api(request: Request, call_next):
    response = None
    health_path = f"{settings.api_prefix.rstrip('/')}/health"

    # Rate-limit before authentication so invalid bearer-token guesses are throttled too.
    if request.url.path != health_path:
        client_key = request.client.host if request.client else "unknown"
        allowed, retry_after = rate_limiter.check(client_key)
        if not allowed:
            response = JSONResponse(
                status_code=429,
                content={"detail": "Request rate limit exceeded."},
                headers={"Retry-After": str(retry_after)},
            )

    if response is None:
        failure = api_auth_failure(
            request.url.path,
            request.headers.get("authorization"),
            settings,
            request.client.host if request.client else None,
            request.url.scheme == "https",
        )
        if failure is not None:
            code, message = failure
            response = JSONResponse(status_code=code, content={"detail": message})



    if response is None:
        response = await call_next(request)

    response.headers.setdefault("X-Content-Type-Options", "nosniff")
    response.headers.setdefault("X-Frame-Options", "DENY")
    response.headers.setdefault("Referrer-Policy", "no-referrer")
    response.headers.setdefault("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
    if request.url.scheme == "https":
        response.headers.setdefault(
            "Strict-Transport-Security", "max-age=31536000; includeSubDomains"
        )
    return response


@app.get("/", include_in_schema=False)
def root() -> dict[str, str]:
    return {"service": "JARVIS API", "docs": "/docs"}


# CORS is opt-in (JARVIS_CORS_ORIGINS) and registered last so it stays the
# outermost middleware: browser preflight requests are answered before
# rate limiting / authentication, exactly as browsers expect.
if settings.cors_origins:
    from fastapi.middleware.cors import CORSMiddleware

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins,
        allow_credentials=False,
        allow_methods=["GET", "POST", "DELETE", "OPTIONS"],
        allow_headers=["Authorization", "Content-Type", "X-JARVIS-Memory-Key"],
    )
