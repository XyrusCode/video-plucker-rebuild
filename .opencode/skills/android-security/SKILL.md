---
name: android-security
description: Use for Video Plucker Rebuild Android manifests, exported components, intents, cleartext network policy, clipboard, cookies and credential storage, or sensitive logging.
---

# Android Security

Treat every pasted URL, incoming intent, file and engine output as untrusted.

## Components And Intents

- Only the launcher activity is exported. New activities, services, receivers and
  providers default to `android:exported="false"`.
- Validate `onCreate` and `onNewIntent` paths for any `singleTop` activity.
- Treat URLs, files and cookies received from other apps as untrusted; require an
  explicit user action before using them. Never log private download history.

## Network

- Some download sites are plain HTTP; if cleartext is allowed, scope it narrowly in
  `network_security_config.xml`, show the scheme in the UI and prefer HTTPS.
- Never disable certificate validation or add trust-all managers.

## Permissions

- `POST_NOTIFICATIONS` is requested only after explaining why, and declining turns
  notifications off. A foreground service runs only while downloads are active and
  the permission is granted.
- Do not add a permission without explicit need.

## Credentials And Sensitive Data

- Cookies and credentials live only in app-private storage
  (`androidx.security:security-crypto` where available). Do not migrate it during
  unrelated work; a migration must define behavior for existing values, invalid
  keys and backup.
- `allowBackup` is false; keep secrets out of backups.
- Never log cookies, tokens, URLs with credentials or private download history.
- Clipboard: read only on explicit user action; never copy secrets.
- Never put credentials in repository files, screenshots, process-visible commands
  or final responses.

## Verification

Inspect the merged manifest after manifest changes and verify that malformed
links, wrong credentials and denied permissions fail closed without exposing
internal exception details.
