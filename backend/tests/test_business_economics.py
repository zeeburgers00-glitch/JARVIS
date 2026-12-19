from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api.business import router

app = FastAPI()
app.include_router(router, prefix="/api/v1")
client = TestClient(app)


def test_unit_economics_calculates_profit_and_margin():
    response = client.post("/api/v1/business/economics/calculate", json={
        "sale_price": "100.00",
        "product_cost": "35.00",
        "shipping_cost": "5.00",
        "marketplace_fee_percent": "10",
        "payment_fee_percent": "3",
        "fixed_fee": "2.00",
        "advertising_cost": "8.00",
        "tax_cost": "4.00",
        "returns_allowance": "3.00",
    })
    assert response.status_code == 200
    result = response.json()
    assert result["currency"] == "PKR"
    assert result["estimated_profit"] == "30.00"
    assert result["profit_margin_percent"] == "30.00"
    assert result["variable_fees"] == "13.00"
    assert result["break_even_sale_price"] == "65.52"
    assert len(result["assumptions"]) == 3


def test_unit_economics_rejects_invalid_fees_and_negative_costs():
    bad_fee = client.post("/api/v1/business/economics/calculate", json={
        "sale_price": "100", "product_cost": "20", "marketplace_fee_percent": "101"
    })
    assert bad_fee.status_code == 422
    negative = client.post("/api/v1/business/economics/calculate", json={
        "sale_price": "100", "product_cost": "-1"
    })
    assert negative.status_code == 422
