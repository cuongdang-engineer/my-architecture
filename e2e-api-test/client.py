import json
import os
import secrets
import time
import urllib.error
import urllib.request
from dataclasses import dataclass

APP_URL = os.environ.get("APP_URL", "http://localhost:8085")
NOT_ANSWERED = 0
TIMEOUT_SECONDS = 10


@dataclass
class ApiResponse:
    status: int
    text: str
    duration_millis: int

    def json(self):
        try:
            return json.loads(self.text)
        except ValueError:
            return None


def call_api(method, path, body=None, trace_id=None):
    request = urllib.request.Request(APP_URL + path, method=method)
    if trace_id:
        request.add_header("traceparent", f"00-{trace_id}-{secrets.token_hex(8)}-01")
    if body is not None:
        request.add_header("Content-Type", "application/json")
        request.data = json.dumps(body).encode()
    started_at = time.perf_counter()
    status, text = send_request(request)
    duration_millis = round((time.perf_counter() - started_at) * 1000)
    return ApiResponse(status, text, duration_millis)


def send_request(request):
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            return response.status, response.read().decode()
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()
    except OSError as error:
        return NOT_ANSWERED, str(error)
