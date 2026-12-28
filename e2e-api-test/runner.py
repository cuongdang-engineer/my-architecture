import json
import os
import random
import secrets
import urllib.parse
from dataclasses import dataclass, field

from client import NOT_ANSWERED, call_api

GRAFANA_URL = os.environ.get("GRAFANA_URL", "http://localhost:3002")
STARTING_SPINS = 20
PLAYER_RANGE = 30_000
PLAYER_SEARCH_ATTEMPTS = 50

PASSED = "passed"
FAILED = "failed"
SKIPPED = "skipped"

GREEN = "\033[32m"
RED = "\033[31m"
GREY = "\033[90m"
BOLD = "\033[1m"
RESET = "\033[0m"


@dataclass
class Step:
    number: int
    name: str
    method: str
    path: str
    request_body: str
    expected_status: int
    expected_result: str
    outcome: str = SKIPPED
    status: int = NOT_ANSWERED
    duration_millis: int = 0
    response_text: str = ""


@dataclass
class TestCase:
    name: str
    trace_id: str = field(default_factory=lambda: secrets.token_hex(16))
    steps: list = field(default_factory=list)

    @property
    def failed(self):
        return any(step.outcome == FAILED for step in self.steps)

    @property
    def trace_url(self):
        datasource = {"type": "tempo", "uid": "tempo"}
        query = {"refId": "A", "datasource": datasource, "queryType": "traceql", "query": self.trace_id}
        panes = {"trace": {"datasource": "tempo", "queries": [query], "range": {"from": "now-6h", "to": "now"}}}
        encoded_panes = urllib.parse.quote(json.dumps(panes))
        return f"{GRAFANA_URL}/explore?schemaVersion=1&orgId=1&panes={encoded_panes}"

    def check(self, name, method, path, status, expected_result, matches, body=None):
        request_body = "" if body is None else json.dumps(body)
        step = Step(len(self.steps) + 1, name, method, path, request_body, status, expected_result)
        previous_step_failed = self.failed
        self.steps.append(step)
        if previous_step_failed:
            print_step(step, GREY)
            return None
        response = call_api(method, path, body, self.trace_id)
        step.status = response.status
        step.duration_millis = response.duration_millis
        step.response_text = response.text
        matched = response.status == status and is_match(matches, response.json())
        step.outcome = PASSED if matched else FAILED
        print_step(step, GREEN if matched else RED)
        return response.json() if matched else None

    def find_fresh_player(self, excluded=None):
        if self.failed:
            return "unknown"
        for _ in range(PLAYER_SEARCH_ATTEMPTS):
            player = f"player-{random.randint(1, PLAYER_RANGE)}"
            response = call_api("GET", f"/players/{player}")
            if response.status == NOT_ANSWERED:
                break
            body = response.json() or {}
            if player != excluded and body.get("balance") == STARTING_SPINS:
                return player
        step = Step(len(self.steps) + 1, "find a player with all spins left", "GET", f"/players/{player}",
                    "", 200, f"balance is {STARTING_SPINS}", FAILED, response.status,
                    response.duration_millis, response.text)
        self.steps.append(step)
        print_step(step, RED)
        return player


def is_match(matches, body):
    try:
        return bool(matches(body))
    except (KeyError, IndexError, TypeError, AttributeError):
        return False


def print_step(step, color):
    label = {PASSED: "PASS", FAILED: "FAIL", SKIPPED: "SKIP"}[step.outcome]
    result = "" if step.outcome == SKIPPED else f" -> {step.status}"
    print(f"  {color}{label}{RESET} {step.number}. {step.name}: {step.method} {step.path}{result}")
    if step.outcome == FAILED:
        print(f"       {RED}expected status {step.expected_status} and {step.expected_result}{RESET}")
        print(f"       {RED}{step.response_text}{RESET}")


def run_test_cases(test_case_functions):
    test_cases = []
    for name, function in test_case_functions:
        print(f"\n{BOLD}{name}{RESET}")
        test_case = TestCase(name)
        function(test_case)
        test_cases.append(test_case)
    return test_cases
