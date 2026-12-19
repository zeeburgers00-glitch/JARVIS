import logging

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.routes import router
from app.core.api_auth import api_auth_failure
from app.core.config import get_settings

settings = get_settings()
logging.basicConfig(level=getattr(logging, settings.log_level.upper(), logging.INFO))

app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Foundation API for the JARVIS Android assistant.",
)
app.include_router(router, prefix=settings.api_prefix)


@app.middleware("http")
async def require_api_auth(request: Request, call_next):
    failure = api_auth_failure(
        request.url.path,
        request.headers.get("authorization"),
        settings,
    )
    if failure is not None:
        code, message = failure
        return JSONResponse(status_code=code, content={"detail": message})
    return await call_next(request)


@app.get("/", include_in_schema=False)
def root() -> dict[str, str]:
    return {"service": "JARVIS API", "docs": "/docs"}
