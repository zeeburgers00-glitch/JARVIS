import logging

from fastapi import FastAPI

from app.api.routes import router
from app.core.config import get_settings

settings = get_settings()
logging.basicConfig(level=getattr(logging, settings.log_level.upper(), logging.INFO))

app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Foundation API for the JARVIS Android assistant.",
)
app.include_router(router, prefix=settings.api_prefix)


@app.get("/", include_in_schema=False)
def root() -> dict[str, str]:
    return {"service": "JARVIS API", "docs": "/docs"}
