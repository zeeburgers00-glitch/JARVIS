from typing import Literal

from pydantic import BaseModel, Field


class PaperAccountCreate(BaseModel):
    name: str = Field(min_length=1, max_length=80)
    starting_cash: float = Field(gt=0, le=1_000_000_000)


class PaperOrderCreate(BaseModel):
    account_id: str = Field(min_length=1, max_length=64)
    symbol: str = Field(min_length=1, max_length=16, pattern=r"^[A-Za-z0-9./-]+$")
    side: Literal["buy", "sell"]
    quantity: float = Field(gt=0)
    price: float = Field(gt=0)
    idempotency_key: str = Field(min_length=8, max_length=64)
    mode: Literal["paper", "live"] = "paper"


class EmergencyStopRequest(BaseModel):
    active: bool
