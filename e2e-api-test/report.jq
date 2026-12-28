def escape: tostring | @html;

def pretty: . as $text | (try ($text | fromjson | tojson) catch $text);

def badge($outcome): "<span class=\"badge \($outcome)\">\($outcome | ascii_upcase)</span>";

def milliseconds: if . == "" then "" else "\((tonumber * 1000) | round) ms" end;

def block($title; $text): if $text == "" then "" else "<h4>\($title)</h4><pre>\($text | pretty | escape)</pre>" end;

def render_step:
  "<li class=\"step \(.outcome)\" id=\"\(.case_id)-\(.step)\">"
  + "<details\(if .outcome == "failed" then " open" else "" end)><summary>"
  + badge(.outcome)
  + "<span class=\"name\">\(.step). \(.name | escape)</span>"
  + "<code>\(.method) \(.path | escape)</code>"
  + "<span class=\"result\">\(if .outcome == "skipped" then "not called" else "→ \(.status) · \(.duration | milliseconds)" end)</span>"
  + "</summary><div class=\"body\">"
  + (if .outcome == "failed" then "<p class=\"reason\">Failed here: expected status \(.expected_status) and <code>\(.expected_body | escape)</code>, got status \(.status).</p>" else "" end)
  + "<h4>Expected</h4><pre>status \(.expected_status)\n\(.expected_body | escape)</pre>"
  + block("Request body"; .request)
  + block("Response"; .response)
  + "</div></details></li>";

def outcome_of_case: if any(.[]; .outcome == "failed") then "failed" else "passed" end;

def render_case:
  "<section class=\"case \(outcome_of_case)\"><details open><summary>"
  + badge(outcome_of_case)
  + "<span class=\"title\">\(.[0].case | escape)</span>"
  + "<span class=\"result\">\([.[] | select(.outcome == "passed")] | length)/\(length) steps passed</span>"
  + "</summary><p><a href=\"\(.[0].trace_url | escape)\" target=\"_blank\">Open this test case as a trace in Grafana</a></p>"
  + "<ol>\(map(render_step) | join(""))</ol></details></section>";

def cases: reduce .[] as $step ([]; if length > 0 and .[-1][0].case == $step.case then .[-1] += [$step] else . + [[$step]] end);

cases as $cases
| ([$cases[] | select(outcome_of_case == "failed")] | length) as $failed
| "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><title>E2E API report \($run_id)</title><style>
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
.step + .step::before{content:'↓';position:absolute;top:-22px;left:22px;color:#59636e}
.step.failed{background:#ffebe9;border:2px solid #cf222e}
.step.failed .name,.step.failed .result,.reason{color:#cf222e;font-weight:600}
.step.skipped{opacity:.55}
.badge{font-size:11px;font-weight:700;padding:2px 8px;border-radius:10px;color:#fff;min-width:52px;text-align:center}
.badge.passed{background:#1a7f37}.badge.failed{background:#cf222e}.badge.skipped{background:#6e7781}
pre{background:#f6f8fa;padding:8px;border-radius:6px;white-space:pre-wrap;word-break:break-all;margin:0}
</style></head><body><h1>E2E API test report</h1>
<div>Run \($run_id) · triggered by \($triggered_by | escape) · \($app_url | escape)</div>
<div class=\"banner \(if $failed > 0 then "failed" else "passed" end)\">"
+ (if $failed > 0 then "\($failed) of \($cases | length) test cases FAILED" else "All \($cases | length) test cases passed" end)
+ ([.[] | select(.outcome == "failed") | "<a href=\"#\(.case_id)-\(.step)\">\(.case | escape) — step \(.step): \(.name | escape) (\(.method) \(.path | escape) → \(.status))</a>"] | join(""))
+ "</div>"
+ ($cases | map(render_case) | join(""))
+ "</body></html>"
