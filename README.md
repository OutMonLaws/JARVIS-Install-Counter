# J.A.R.V.I.S Install Counter

Android companion app for a minimal installation-event counter.

## Current prototype

- Stores only a total counter and a locally generated bearer token.
- Accepts only an authenticated `POST /install` request with the exact body `INSTALL`.
- Does not store event history, device identifiers, names, or client IP addresses in the app.
- A successful request increments the total by one.

## Important networking limitation

The current receiver binds to `127.0.0.1:8765` and is local-only. It is **not yet exposed to the internet**. A VPN alone does not make an Android phone reachable from the public internet, and a tunnel must be configured separately. Do not configure a public tunnel until its routing, authentication, abuse protection, and Android background-service behavior have been reviewed.

The application currently counts accepted messages, not verified unique installations. Without an installation identifier, retries and deliberate repeated requests cannot be distinguished from separate installations.

## Build

GitHub Actions builds a debug APK on every push. Download it from the workflow run's Artifacts section.
