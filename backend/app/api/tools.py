from dataclasses import asdict

from fastapi import APIRouter, HTTPException

from app.core.tool_catalog import list_tool_specs

router = APIRouter(prefix="/tools", tags=["tool gateway"])


@router.get("")
def list_tools() -> dict[str, object]:
    """List the statically registered, side-effect-free runtime tools."""
    items = [
        {
            **asdict(spec),
            "category": "text",
            "required_permissions": [],
            "side_effects": "none",
            "requires_user_approval": False,
            "result_verification": True,
            "status": "available",
        }
        for spec in list_tool_specs()
    ]
    return {
        "items": items,
        "count": len(items),
        "policy": "Only the listed pure-text handlers may be selected by an agent.",
    }


@router.get("/{tool_id:path}")
def get_tool(tool_id: str) -> dict[str, object]:
    spec = next((item for item in list_tool_specs() if item.tool_id == tool_id), None)
    if spec is None:
        raise HTTPException(status_code=404, detail="Tool not found.")
    return {
        **asdict(spec),
        "category": "text",
        "required_permissions": [],
        "side_effects": "none",
        "requires_user_approval": False,
        "result_verification": True,
        "status": "available",
    }
