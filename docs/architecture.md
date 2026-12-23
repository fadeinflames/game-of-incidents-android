# Android architecture

MainActivity hosts Material 3 screens. Journal owns a StateFlow of immutable screen snapshots. UI events run in viewModelScope. A revision and attempt ID guard late network results. OkHttp runs on IO with automatic redirects and retries disabled. Screen transitions and manual dependency construction keep navigation state small. SharedPreferences stores bounded preferences and the latest brief per account. A fresh process verifies the account and queries the active attempt. It never restores a command or starts a lab automatically.

| Terminal option | Tradeoffs |
| --- | --- |
| Native custom emulator | Direct IME and accessibility integration. Requires maintaining ANSI parsing, Unicode width, mouse handling, selection and alternate buffers. |
| Termux terminal modules | Mature touch and PTY support. Requires adapting local process assumptions, reviewing GPL obligations and maintaining an Android fork. No Termux code is copied. |
| Local xterm.js with Compose controls | MIT-licensed parser, selection and TUI behavior shared with browser users. WebView has separate input and resize lifecycles. Test IME, accessibility, focus and memory with each WebView upgrade. |

Only the terminal renderer uses the local origin `terminal.invalid`. The app serves five exact assets, disables network, file and content access, and rejects navigation. A narrow bridge handles renderer state, input and resize. Binary terminal data is decoded as bytes. The renderer never receives the server cookie or terminal ticket. Each visible or hidden tab has its own WebSocket, scrollback and shell. Reconnecting can create a **new shell** in the existing lab. Nothing replays input.

Grafana requires a separate AndroidX WebKit profile per server and account. The profile only receives the current attempt’s path-scoped HttpOnly cookie. Navigation stays under the attempt prefix and storage is cleared on close. If the device lacks multi-profile support, update System WebView.

The bottom bar links the catalog, history and profile. Filters and mode selection open in bottom sheets. The catalog retains the query, filters and list position when a user returns from a brief. Opening a brief never starts a lab.

The session has its own controls. Focus mode hides the task panels while keeping the timer, grading action and terminal tabs available. The terminal menu contains search, draft and observation tools. System text scaling applies to Compose. Terminal font size is separately adjustable. Test with TalkBack before release.
