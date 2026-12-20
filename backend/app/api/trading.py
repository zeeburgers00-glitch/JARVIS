from fastapi import APIRouter, HTTPException, status

from app.core.paper_trading import paper_trading_engine
from app.schemas.trading import (
    EmergencyStopRequest,
    PaperAccountCreate,
    PaperOrderCreate,
)

router = APIRouter(prefix="/trading/paper", tags=["paper trading"])


@router.post("/accounts", status_code=status.HTTP_201_CREATED)
def create_account(payload: PaperAccountCreate) -> dict[str, object]:
    try:
        return paper_trading_engine.create_account(
            payload.name, payload.starting_cash
        )
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.get("/accounts/{account_id}")
def get_account(account_id: str) -> dict[str, object]:
    try:
        return paper_trading_engine.get_account(account_id)
    except KeyError as exc:
        raise HTTPException(status_code=404, detail="Paper account not found.") from exc


@router.post("/orders", status_code=status.HTTP_201_CREATED)
def place_order(payload: PaperOrderCreate) -> dict[str, object]:
    """Paper fills only. Live mode, risk breaches and emergency stop -> 409."""
    try:
        return paper_trading_engine.place_order(
            account_id=payload.account_id,
            symbol=payload.symbol,
            side=payload.side,
            quantity=payload.quantity,
            price=payload.price,
            idempotency_key=payload.idempotency_key,
            mode=payload.mode,
        )
    except KeyError as exc:
        raise HTTPException(status_code=404, detail="Paper account not found.") from exc
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.get("/accounts/{account_id}/orders")
def list_orders(account_id: str, limit: int = 100) -> list[dict[str, object]]:
    try:
        return paper_trading_engine.list_orders(account_id, limit)
    except KeyError as exc:
        raise HTTPException(status_code=404, detail="Paper account not found.") from exc


@router.post("/accounts/{account_id}/emergency-stop")
def set_emergency_stop(
    account_id: str, payload: EmergencyStopRequest
) -> dict[str, object]:
    try:
        return paper_trading_engine.set_emergency_stop(account_id, payload.active)
    except KeyError as exc:
        raise HTTPException(status_code=404, detail="Paper account not found.") from exc
