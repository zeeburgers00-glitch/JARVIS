from pydantic import BaseModel, Field


class DiagnosticsReport(BaseModel):
    report_type: str = Field(min_length=1, max_length=60)
    app_version: str = Field(default="0.2.0", max_length=30)
    # Keep reports small and avoid collecting personal or secret data.
    summary: str = Field(default="", max_length=1000)
