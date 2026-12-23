# Changelog

## 0.1.0-beta.3

- The official server has moved to [game.fadeinflames.xyz](https://game.fadeinflames.xyz). Sign in again after the automatic switch. Saved self-hosted addresses stay unchanged.
- Navigate between the catalog, history and profile from the bottom bar. Search, filter and choose a practice mode before starting a lab. Returning from a brief keeps the current search.
- Switch to focus mode to give the terminal more room. The timer, grading action and terminal tabs remain visible. Fixed a rendering issue that could hide the controls when switching tabs.
- Refreshed the connection screen, incident briefs, warm-ups and themes. The profile now groups update preferences in an expandable section.

Tested on an Android 16 emulator. Opening web links automatically still requires domain verification on the server.

## 0.1.0-beta.2

- Read past output while the terminal keeps receiving logs. Search, pin up to three observations and return to the newest lines.
- Edit a draft per terminal and review the destination before pasting. Drafts and observations stay in memory.
- Compare consecutive checks by criterion, including fixes and regressions that leave the total unchanged.
- Switch between system, light, dark and AMOLED themes in your profile. Customize the keyboard row for more terminal space.
- Practice metrics, code, selectors and SQL in eight short exercises on servers that offer warm-ups. Review mistakes on another device with the same account. Existing API v1 servers still support live incidents.

Tested on an Android 16 emulator. Physical devices, cellular handoff, Kubernetes and per-session Grafana still need broader testing.

## 0.1.0-beta.1

First public prerelease for Android 8 and newer. Connect to a compatible Game of Incidents server with API v1, choose a scenario, investigate in up to three live terminals and review grading, hints and the debrief. The app supports Russian and English, server QR import, history and optional local status alerts.

The Nginx 502 training path was tested on an Android 16 emulator with a real Docker lab. Physical devices, cellular handoff, Kubernetes and per-session Grafana still need broader testing.
