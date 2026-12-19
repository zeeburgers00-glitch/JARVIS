from decimal import Decimal
from pydantic import BaseModel, Field, field_validator


class UnitEconomicsRequest(BaseModel):
    currency_code: str = Field(default="PKR", pattern=r"^[A-Z]{3}$")
    sale_price: Decimal = Field(gt=0, max_digits=12, decimal_places=2)
    product_cost: Decimal = Field(ge=0, max_digits=12, decimal_places=2)
    shipping_cost: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)
    packaging_cost: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)
    marketplace_fee_percent: Decimal = Field(default=Decimal("0"), ge=0, le=100, max_digits=5, decimal_places=2)
    payment_fee_percent: Decimal = Field(default=Decimal("0"), ge=0, le=100, max_digits=5, decimal_places=2)
    fixed_fee: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)
    advertising_cost: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)
    tax_cost: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)
    returns_allowance: Decimal = Field(default=Decimal("0"), ge=0, max_digits=12, decimal_places=2)

    @field_validator("marketplace_fee_percent", "payment_fee_percent")
    @classmethod
    def fee_percent_must_be_valid(cls, value: Decimal) -> Decimal:
        if value > 100:
            raise ValueError("Fee percentage cannot exceed 100.")
        return value


class UnitEconomicsResponse(BaseModel):
    currency: str
    sale_price: Decimal
    variable_fees: Decimal
    total_costs: Decimal
    estimated_profit: Decimal
    profit_margin_percent: Decimal
    break_even_sale_price: Decimal
    assumptions: list[str]
