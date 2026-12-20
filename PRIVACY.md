# Privacy

The chosen server processes login, training activity, terminal traffic, attempts, scores and hints. Its operator determines retention. Do not enter real system credentials or production data in a lab.

Passwords are used for sign-in only. A server-specific HttpOnly cookie is encrypted using an Android Keystore key. Automatic backup is disabled. Local settings include saved origins, appearance, per-account favorites and the most recent brief in app-private storage. Offline reading requires the matching account and an unexpired local cookie. Signing out clears access to that brief and the widget. Clear app storage to remove all local data. If logout failed offline, revoke the session on the server.

Only an explicit paste action reads the clipboard. QR import uses a selected image. Notifications are opt-in and only run while the foreground client checks status. GitHub receives update requests only on demand. No analytics, advertising, automatic APK install, Firebase or crash reporting. The embedded terminal uses local assets. A separate restricted profile is used for authorized Grafana pages.

Do not include credentials, cookies, full URLs containing tickets, terminal input or identifiable screenshots in a report.
