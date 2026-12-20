# Connect your own server

Serve the app at the root of a trusted HTTPS origin. Forward WebSocket upgrades for /ws/term/ and the authenticated /grafana/ prefix. The server QR payload is the HTTPS origin only. Never encode a user, token, path, query, password or fragment. The client sends Origin on mutations and rejects redirects. Use a valid TLS chain and Secure, HttpOnly wom_session cookies.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | /api/auth/login, /api/auth/register, /api/auth/logout | identity/password, username/password or sign out |
| GET | /api/v1/me | user, activeSession, serverNow and optional public terminalOrigin |
| GET | /api/v1/scenarios, /api/v1/scenarios/{slug} | visible versions and progress, safe brief and startup estimate |
| GET | /api/v1/history?q=&outcome=&cursor= | owner history and next cursor |
| GET | /api/v1/sessions/{id}/materials | fixed materials, opened hints, optional dashboard path and final debrief |
| POST | /api/sessions | scenarioId, or resume activeSession first |
| GET, DELETE | /api/sessions/{id} | observe or explicitly stop |
| POST | /api/sessions/{id}/check, /hints, /terminal-token | grade, reveal next level, issue a single-use ticket |

The v1 envelope is `{version:1,data:...}` or `{version:1,error:{code,message}}`. Older routes use their existing unwrapped objects. A v1 401 challenge allows login. HTML, redirects, absent routes and incompatible versions require a server upgrade. A later 401 clears local authorization. A 403/404 can signal lost access. On conflicts, quota errors or ambiguous timeouts, refresh state before retrying. Never infer ownership from a user ID supplied by the client.

WSS /ws/term/{id}?token=… uses a new single-use ticket for each connection. Never log the full URL. The public HTTPS gateway defaults to the server origin. Client frames are JSON input/data, resize/cols/rows and ping. Output is binary UTF-8. Up to three tabs share the server limit with other devices. Close 4000 means another window took over. Automatic retries stop on normal, policy or protocol closures, use 1, 2, 4, 8, 15, 15 seconds plus jitter otherwise and recheck session state each time. If the server ends the attempt the terminal is disposed.

The platform enforces capacity, time limits, grading and hint costs. Server integration tests must use an isolated installation, its own database and disposable accounts. Verify that a second account cannot read another user's attempt or access its dashboard.

## Optional warm-ups

Only offer this section when `GET /api/v1/me` returns `data.capabilities.warmups = 1`. A compatible v1 server can omit the field. The live catalogue remains available if the optional list cannot be loaded.

| Request | Fields inside v1 data |
| --- | --- |
| GET /api/v1/warmups | `items[]` with id, skill, title, minutes, revision, suggested variant, step, review (variant or null), answered and correct (first-try successes) |
| GET /api/v1/warmups?id=example&variant=a | `question` with the next step, prompt, type, lines, groups of options and an optional published scenario slug and title |
| POST /api/v1/warmups | `feedback` with selected, expected, correct, explanation, evidence line IDs, independent, queued and needsNewVariant |

Render fragments as plain text. A line has an id, text and optional optionId. An option has an id, label and optional rows of line IDs. For `single` choose one ID, for `multiple` choose a set and for `pair` choose one option from each of the two groups. Only use IDs sent by the server.

Example request for a hypothetical exercise

```json
{"id":"example","variant":"a","revision":1,"step":1,"submissionId":"52961504-de70-48b9-a6f1-b86c6a792463","selected":["item-b"]}
```

Use the question's revision and step. After an ambiguous network error the user can retry the identical payload with the same UUID. A 409 requires a fresh question. Invalid answers receive 400, unauthenticated requests 401, foreign origins 403, unavailable resources 404, payloads over 4096 bytes 413 and excessive submissions 429 (60 per minute per user). Keep data within the signed-in server and account. A wrong answer queues another variant. Replaying a reviewed variant cannot clear the queue. Opening a linked incident shows its brief and requires a separate launch.

## Checks and temporary data

Compare adjacent numbered successful grader responses within the same session using unique criterion IDs. A failed criterion still belongs to a successful grader response. Ignore stale numbers, preserve the current comparison on a duplicate and show only current data after gaps, missing IDs or a grader error. Earlier checks, per-tab drafts and up to three observations are held in memory. An observation can contain 320 characters of output and a 180-character note. Leaving the session discards them. The clipboard requires an explicit action. Inserts are bound to a single connection and never replayed on reconnect.
