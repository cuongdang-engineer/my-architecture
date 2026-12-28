import html
import json
import shutil
from datetime import datetime
from pathlib import Path

from runner import FAILED, PASSED, SKIPPED

REPORT_DIRECTORY = Path(__file__).resolve().parent / "reports"

STYLE = """
body{font:14px/1.5 system-ui,sans-serif;margin:0 auto;max-width:980px;padding:24px;color:#1f2328;background:#fff}
h1{margin:0 0 4px}h4{margin:8px 0 4px}
.banner{padding:14px 18px;border-radius:8px;color:#fff;font-size:18px;font-weight:600;margin:16px 0}
.banner.passed{background:#1a7f37}.banner.failed{background:#cf222e}
.banner a{color:#fff;display:block;font-size:14px;font-weight:400}
section{border:1px solid #d0d7de;border-left:6px solid #1a7f37;border-radius:8px;padding:10px 14px;margin:14px 0}
section.failed{border-color:#cf222e}
summary{cursor:pointer;display:flex;gap:10px;align-items:center;flex-wrap:wrap}
.title{font-weight:600;font-size:16px}.name{min-width:250px}.result{margin-left:auto;color:#59636e}
ol{list-style:none;padding:0;margin:0}
.step{border:1px solid #d0d7de;border-radius:6px;padding:6px 10px}
.step + .step{margin-top:22px;position:relative}
.step + .step::before{content:'\u2193';position:absolute;top:-22px;left:22px;color:#59636e}
.step.failed{background:#ffebe9;border:2px solid #cf222e}
.step.failed .name,.step.failed .result,.reason{color:#cf222e;font-weight:600}
.step.skipped{opacity:.55}
.badge{font-size:11px;font-weight:700;padding:2px 8px;border-radius:10px;color:#fff;min-width:52px;text-align:center}
.badge.passed{background:#1a7f37}.badge.failed{background:#cf222e}.badge.skipped{background:#6e7781}
pre{background:#f6f8fa;padding:8px;border-radius:6px;white-space:pre-wrap;word-break:break-all;margin:0}
"""


def write_report(test_cases, app_url, triggered_by):
    run_id = datetime.now().strftime("%Y%m%d-%H%M%S")
    REPORT_DIRECTORY.mkdir(exist_ok=True)
    report = REPORT_DIRECTORY / f"{run_id}.html"
    report.write_text(render_report(test_cases, run_id, app_url, triggered_by), encoding="utf-8")
    shutil.copyfile(report, REPORT_DIRECTORY / "latest.html")
    return report


def render_report(test_cases, run_id, app_url, triggered_by):
    sections = "".join(render_test_case(test_case) for test_case in test_cases)
    return (
        '<!doctype html><html lang="en"><head><meta charset="utf-8">'
        f"<title>E2E API report {run_id}</title><style>{STYLE}</style></head><body>"
        "<h1>E2E API test report</h1>"
        f"<div>Run {run_id} · triggered by {html.escape(triggered_by)} · {html.escape(app_url)}</div>"
        f"{render_banner(test_cases)}{sections}</body></html>"
    )


def render_banner(test_cases):
    failed_cases = [test_case for test_case in test_cases if test_case.failed]
    if not failed_cases:
        return f'<div class="banner passed">All {len(test_cases)} test cases passed</div>'
    links = "".join(
        f'<a href="#{test_case.trace_id}-{step.number}">{html.escape(test_case.name)} — step {step.number}: '
        f"{html.escape(step.name)} ({step.method} {html.escape(step.path)} → {step.status})</a>"
        for test_case in failed_cases
        for step in test_case.steps
        if step.outcome == FAILED
    )
    title = f"{len(failed_cases)} of {len(test_cases)} test cases FAILED"
    return f'<div class="banner failed">{title}{links}</div>'


def render_test_case(test_case):
    outcome = FAILED if test_case.failed else PASSED
    passed_steps = sum(step.outcome == PASSED for step in test_case.steps)
    steps = "".join(render_step(test_case, step) for step in test_case.steps)
    return (
        f'<section class="case {outcome}"><details open><summary>{render_badge(outcome)}'
        f'<span class="title">{html.escape(test_case.name)}</span>'
        f'<span class="result">{passed_steps}/{len(test_case.steps)} steps passed</span></summary>'
        f'<p><a href="{html.escape(test_case.trace_url)}" target="_blank">'
        "Open this test case as a trace in Grafana</a></p>"
        f"<ol>{steps}</ol></details></section>"
    )


def render_step(test_case, step):
    opened = " open" if step.outcome == FAILED else ""
    result = "not called" if step.outcome == SKIPPED else f"→ {step.status} · {step.duration_millis} ms"
    reason = ""
    if step.outcome == FAILED:
        reason = (
            f'<p class="reason">Failed here: expected status {step.expected_status} and '
            f"{html.escape(step.expected_result)}, got status {step.status}.</p>"
        )
    return (
        f'<li class="step {step.outcome}" id="{test_case.trace_id}-{step.number}"><details{opened}><summary>'
        f"{render_badge(step.outcome)}"
        f'<span class="name">{step.number}. {html.escape(step.name)}</span>'
        f"<code>{step.method} {html.escape(step.path)}</code>"
        f'<span class="result">{result}</span></summary><div class="body">{reason}'
        f"{render_block('Expected', f'status {step.expected_status}' + chr(10) + step.expected_result)}"
        f"{render_block('Request body', step.request_body)}"
        f"{render_block('Response', format_json(step.response_text))}"
        "</div></details></li>"
    )


def render_badge(outcome):
    return f'<span class="badge {outcome}">{outcome.upper()}</span>'


def render_block(title, text):
    if not text:
        return ""
    return f"<h4>{title}</h4><pre>{html.escape(text)}</pre>"


def format_json(text):
    try:
        return json.dumps(json.loads(text), indent=2)
    except ValueError:
        return text
