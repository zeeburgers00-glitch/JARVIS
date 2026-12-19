from decimal import Decimal, ROUND_HALF_UP

from fastapi import APIRouter

from app.schemas.business import UnitEconomicsRequest, UnitEconomicsResponse

router = APIRouter(prefix="/business", tags=["online-business"])


def _money(value: Decimal) -> Decimal:
    return value.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


@router.post("/economics/calculate", response_model=UnitEconomicsResponse)
def calculate_unit_economics(payload: UnitEconomicsRequest) -> UnitEconomicsResponse:
    marketplace_fee = payload.sale_price * payload.marketplace_fee_percent / Decimal("100")
    payment_fee = payload.sale_price * payload.payment_fee_percent / Decimal("100")
    variable_fees = marketplace_fee + payment_fee
    total_costs = (
        payload.product_cost
        + payload.shipping_cost
        + payload.packaging_cost
        + variable_fees
        + payload.fixed_fee
        + payload.advertising_cost
        + payload.tax_cost
        + payload.returns_allowance
    )
    profit = payload.sale_price - total_costs
    fee_rate = (payload.marketplace_fee_percent + payload.payment_fee_percent) / Decimal("100")
    fixed_costs = total_costs - variable_fees
    break_even = fixed_costs / (Decimal("1") - fee_rate) if fee_rate < 1 else Decimal("0")
    margin = (profit / payload.sale_price * Decimal("100")) if payload.sale_price else Decimal("0")
    return UnitEconomicsResponse(
        currency="user-supplied currency",
        sale_price=_money(payload.sale_price),
        variable_fees=_money(variable_fees),
        total_costs=_money(total_costs),
        estimated_profit=_money(profit),
        profit_margin_percent=_money(margin),
        break_even_sale_price=_money(break_even),
        assumptions=[
            "All amounts and currency are supplied by the user; no live marketplace fee schedule is queried.",
            "Taxes, returns, ad spend, shipping, and fixed fees are estimates entered by the user.",
            "This is a planning estimate, not a guarantee of actual profit.",
        ],
    )
