#!/usr/bin/env python3
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from dataclasses import dataclass, field

ORDER_URL = os.environ.get("ORDER_URL", "http://localhost:8081")
PAYMENT_URL = os.environ.get("PAYMENT_URL", "http://localhost:8082")
KITCHEN_URL = os.environ.get("KITCHEN_URL", "http://localhost:8083")
DELIVERY_URL = os.environ.get("DELIVERY_URL", "http://localhost:8084")

NOT_ANSWERED = 0
REQUEST_TIMEOUT_SECONDS = 10
ORDER_TIMEOUT_SECONDS = 60
STATE_TIMEOUT_SECONDS = 10
POLL_INTERVAL_SECONDS = 0.5
FINAL_ORDER_STATUSES = ("DELIVERED", "CANCELLED")

GREEN = "\033[32m"
RED = "\033[31m"
BOLD = "\033[1m"
RESET = "\033[0m"


class CheckFailed(Exception):
    pass


@dataclass
class Scenario:
    name: str
    simulate_failure: str
    order_status: str
    steps: list
    payment_status: str
    ticket_status: str
    delivery_status: str
    compensations: list = field(default_factory=list)
    reasons: dict = field(default_factory=dict)


SCENARIOS = [
    Scenario(
        name="An order is delivered",
        simulate_failure="NONE",
        order_status="DELIVERED",
        steps=["OrderReceived", "PaymentAuthorized", "KitchenAccepted", "PreparationStarted", "PizzaPrepared",
               "DeliveryStarted", "OrderDelivered"],
        payment_status="AUTHORIZED",
        ticket_status="PREPARED",
        delivery_status="DELIVERED"),
    Scenario(
        name="A declined card cancels the order",
        simulate_failure="PAYMENT",
        order_status="CANCELLED",
        steps=["OrderReceived", "PaymentFailed"],
        reasons={"PaymentFailed": "The card was declined"},
        payment_status="FAILED",
        ticket_status="CANCELLED",
        delivery_status="CANCELLED"),
    Scenario(
        name="A rejection by the kitchen refunds the payment",
        simulate_failure="KITCHEN",
        order_status="CANCELLED",
        steps=["OrderReceived", "PaymentAuthorized", "KitchenRejected"],
        compensations=["PaymentRefunded"],
        reasons={"KitchenRejected": "The kitchen ran out of dough"},
        payment_status="REFUNDED",
        ticket_status="REJECTED",
        delivery_status="CANCELLED"),
    Scenario(
        name="A failed delivery refunds the payment and discards the pizza",
        simulate_failure="DELIVERY",
        order_status="CANCELLED",
        steps=["OrderReceived", "PaymentAuthorized", "KitchenAccepted", "PreparationStarted", "PizzaPrepared",
               "DeliveryStarted", "DeliveryFailed"],
        compensations=["PaymentRefunded", "PizzaDiscarded"],
        reasons={"DeliveryFailed": "Nobody was at the address"},
        payment_status="REFUNDED",
        ticket_status="DISCARDED",
        delivery_status="FAILED"),
]


def call_api(method, url, body=None):
    request = urllib.request.Request(url, method=method)
    if body is not None:
        request.add_header("Content-Type", "application/json")
        request.data = json.dumps(body).encode()
    try:
        with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
            return response.status, parse_json(response.read())
    except urllib.error.HTTPError as error:
        return error.code, parse_json(error.read())
    except OSError as error:
        return NOT_ANSWERED, {"error": str(error)}


def parse_json(content):
    try:
        body = json.loads(content)
    except ValueError:
        body = None
    return body if isinstance(body, dict) else {"unexpectedBody": content.decode(errors="replace")}


def poll_status(url, expected_statuses, timeout_seconds):
    deadline = time.monotonic() + timeout_seconds
    while True:
        status, body = call_api("GET", url)
        if body.get("status") in expected_statuses or time.monotonic() > deadline:
            return status, body
        time.sleep(POLL_INTERVAL_SECONDS)


def check(name, expected, actual):
    if actual == expected:
        print(f"  {GREEN}PASS{RESET} {name}")
        return
    print(f"  {RED}FAIL{RESET} {name}")
    print(f"       {RED}expected {expected}{RESET}")
    print(f"       {RED}but got  {actual}{RESET}")
    raise CheckFailed(name)


def check_status(name, expected_status, response):
    status, body = response
    check(f"{name} -> {expected_status}", expected_status, status if status == expected_status else (status, body))
    return body


def build_order_request(simulate_failure="NONE", product_code="PEPPERONI"):
    return {
        "requestId": str(uuid.uuid4()),
        "items": [{"productCode": product_code, "quantity": 1}, {"productCode": "ICE_TEA", "quantity": 1}],
        "deliveryAddress": "1 Test Street",
        "simulateFailure": simulate_failure,
    }


def check_scenario(scenario):
    request = build_order_request(scenario.simulate_failure)
    order = check_status("POST /orders", 201, call_api("POST", f"{ORDER_URL}/orders", request))
    order_id = order.get("orderId")

    response = poll_status(f"{ORDER_URL}/orders/{order_id}", FINAL_ORDER_STATUSES, ORDER_TIMEOUT_SECONDS)
    order = check_status(f"GET /orders/{order_id}", 200, response)
    check(f"order is {scenario.order_status}", scenario.order_status, order.get("status"))

    timeline = order.get("timeline", [])
    types = [entry["type"] for entry in timeline]
    step_count = len(scenario.steps)
    check(f"timeline is {', '.join(scenario.steps)}", scenario.steps, types[:step_count])
    check(f"compensations are {', '.join(scenario.compensations) or 'none'}",
          sorted(scenario.compensations), sorted(types[step_count:]))
    reasons = {entry["type"]: entry["reason"] for entry in timeline if entry.get("reason")}
    check(f"failure reason is {', '.join(scenario.reasons.values()) or 'none'}", scenario.reasons, reasons)

    check_state("payment", f"{PAYMENT_URL}/payments/{order_id}", scenario.payment_status)
    check_state("ticket", f"{KITCHEN_URL}/tickets/{order_id}", scenario.ticket_status)
    check_state("delivery", f"{DELIVERY_URL}/deliveries/{order_id}", scenario.delivery_status)


def check_state(name, url, expected_status):
    status, body = poll_status(url, [expected_status], STATE_TIMEOUT_SECONDS)
    check(f"{name} is {expected_status}", expected_status, body.get("status") if status == 200 else (status, body))


def check_repeated_and_invalid_requests():
    request = build_order_request()
    first = check_status("POST /orders", 201, call_api("POST", f"{ORDER_URL}/orders", request))
    second = check_status("POST /orders with the same requestId", 201,
                          call_api("POST", f"{ORDER_URL}/orders", request))
    check("both answers have the same orderId", first.get("orderId"), second.get("orderId"))

    unknown_product = build_order_request(product_code="PINEAPPLE")
    problem = check_status("POST /orders with an unknown product", 400,
                           call_api("POST", f"{ORDER_URL}/orders", unknown_product))
    check("code is UNKNOWN_PRODUCT", "UNKNOWN_PRODUCT", problem.get("code"))

    problem = check_status("GET /orders with an unknown ID", 404,
                           call_api("GET", f"{ORDER_URL}/orders/{uuid.uuid4()}"))
    check("code is ORDER_NOT_FOUND", "ORDER_NOT_FOUND", problem.get("code"))


def run_test_case(name, run_checks):
    print(f"\n{BOLD}{name}{RESET}")
    try:
        run_checks()
        return True
    except CheckFailed:
        return False


def main():
    results = [run_test_case(scenario.name, lambda: check_scenario(scenario)) for scenario in SCENARIOS]
    results.append(run_test_case("Repeated and invalid requests are safe", check_repeated_and_invalid_requests))
    failures = results.count(False)
    print(f"\n{RED}{failures} test case(s) failed{RESET}" if failures else f"\n{GREEN}All test cases passed{RESET}")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
