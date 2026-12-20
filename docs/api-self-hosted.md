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
