import logging

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.routes import router
from app.core.api_auth import api_auth_failure
from app.core.config import get_settings
from app.core.rate_limiter import InMemoryRateLimiter

settings = get_settings()
logging.basicConfig(level=getattr(logging, settings.log_level.upper(), logging.INFO))

app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Foundation API for the JARVIS Android assistant.",
)
app.include_router(router, prefix=settings.api_prefix)
rate_limiter = InMemoryRateLimiter(
    limit=settings.rate_limit_requests,
    window_seconds=settings.rate_limit_window_seconds,
    max_clients=settings.rate_limit_max_clients,
)


@app.middleware("http")
async def harden_api(request: Request, call_next):
    failure = api_auth_failure(
        request.url.path,
        request.headers.get("authorization"),
        settings,
    )
    if failure is not None:
        code, message = failure
        response = JSONResponse(status_code=code, content={"detail": message})
    elif (
        request.headers.get("content-length", "").isdigit()
        and int(request.headers["content-length"]) > settings.max_request_body_bytes
    ):
        response = JSONResponse(
            status_code=413,
            content={"detail": "Request body exceeds the configured size limit."},
        )
    else:
        health_path = f"{settings.api_prefix.rstrip('/')}/health"
        if request.url.path != health_path:
            client_key = request.client.host if request.client else "unknown"
            allowed, retry_after = rate_limiter.check(client_key)
            if not allowed:
                response = JSONResponse(
                    status_code=429,
                    content={"detail": "Request rate limit exceeded."},
                    headers={"Retry-After": str(retry_after)},
                )
            else:
                response = await call_next(request)
        else:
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
