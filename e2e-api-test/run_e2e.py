#!/usr/bin/env python3
import getpass
import os
import sys
import uuid

from client import APP_URL
from report import write_report
from runner import GREEN, RED, RESET, STARTING_SPINS, run_test_cases


def spin_request():
    return {"requestId": str(uuid.uuid4())}


def has_balance(balance):
    return lambda body: body["balance"] == balance


def has_code(code):
    return lambda body: body["code"] == code


def player_spins_and_sees_history(case):
    player = case.find_fresh_player()
    case.check("player has all spins", "GET", f"/players/{player}", 200,
               f"balance is {STARTING_SPINS}", has_balance(STARTING_SPINS))
    spin = case.check("player spins", "POST", f"/players/{player}/spins", 200,
                      f"balance is {STARTING_SPINS - 1}", has_balance(STARTING_SPINS - 1), spin_request())
    spin_id = spin["spinId"] if spin else None
    case.check("spin is in the history", "GET", f"/players/{player}", 200,
               f"balance is {STARTING_SPINS - 1} and the latest spin is {spin_id}",
               lambda body: body["balance"] == STARTING_SPINS - 1 and body["spins"][0]["spinId"] == spin_id)


def repeated_request_spins_once(case):
    player = case.find_fresh_player()
    request = spin_request()
    spin = case.check("player spins", "POST", f"/players/{player}/spins", 200,
                      f"balance is {STARTING_SPINS - 1}", has_balance(STARTING_SPINS - 1), request)
    spin_id = spin["spinId"] if spin else None
    case.check("same request returns the same spin", "POST", f"/players/{player}/spins", 200,
               f"spinId is {spin_id} and balance is {STARTING_SPINS - 1}",
               lambda body: body["spinId"] == spin_id and body["balance"] == STARTING_SPINS - 1, request)
    case.check("only one spin is stored", "GET", f"/players/{player}", 200,
               f"balance is {STARTING_SPINS - 1} with 1 spin",
               lambda body: body["balance"] == STARTING_SPINS - 1 and len(body["spins"]) == 1)


def request_id_of_another_player_is_rejected(case):
    owner = case.find_fresh_player()
    other = case.find_fresh_player(excluded=owner)
    request = spin_request()
    case.check("first player spins", "POST", f"/players/{owner}/spins", 200,
               f"balance is {STARTING_SPINS - 1}", has_balance(STARTING_SPINS - 1), request)
    case.check("second player reuses the request ID", "POST", f"/players/{other}/spins", 409,
               "code is REQUEST_ID_CONFLICT", has_code("REQUEST_ID_CONFLICT"), request)
    case.check("second player keeps all spins", "GET", f"/players/{other}", 200,
               f"balance is {STARTING_SPINS}", has_balance(STARTING_SPINS))


def unknown_players_and_invalid_requests_are_rejected(case):
    player = case.find_fresh_player()
    case.check("unknown player", "GET", "/players/player-0", 404,
               "code is PLAYER_NOT_FOUND", has_code("PLAYER_NOT_FOUND"))
    case.check("spin without a request ID", "POST", f"/players/{player}/spins", 400,
               "status in the body is 400", lambda body: body["status"] == 400, {})


def player_with_no_spins_left_is_rejected(case):
    player = case.find_fresh_player()
    for spins_left in range(STARTING_SPINS, 0, -1):
        case.check(f"spin with {spins_left} left", "POST", f"/players/{player}/spins", 200,
                   f"balance is {spins_left - 1}", has_balance(spins_left - 1), spin_request())
    case.check("spin with none left", "POST", f"/players/{player}/spins", 409,
               "code is NO_SPINS_LEFT", has_code("NO_SPINS_LEFT"), spin_request())


TEST_CASES = [
    ("A player spins and sees it in the history", player_spins_and_sees_history),
    ("Repeating a request does not spin twice", repeated_request_spins_once),
    ("A request ID cannot be used by another player", request_id_of_another_player_is_rejected),
    ("Unknown players and invalid requests are rejected", unknown_players_and_invalid_requests_are_rejected),
    ("A player with no spins left is rejected", player_with_no_spins_left_is_rejected),
]


def main():
    test_cases = run_test_cases(TEST_CASES)
    report = write_report(test_cases, APP_URL, os.environ.get("TRIGGERED_BY") or getpass.getuser())
    failures = sum(test_case.failed for test_case in test_cases)
    print(f"\n{RED}{failures} test case(s) failed{RESET}" if failures else f"\n{GREEN}All test cases passed{RESET}")
    print(f"Report: {report.as_uri()}")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
