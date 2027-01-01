# J.A.R.V.I.S. Install Counter API

Cloudflare Worker + D1 backend for the official J.A.R.V.I.S. website and Windows desktop client.

## Endpoints

- `GET /count` — returns `{"count": 123}`.
- `POST /install` — accepts `{"install_id":"<UUIDv4>"}`, records an installation once, and returns the current count.
- `OPTIONS` — CORS preflight.

The only accepted browser origin is `https://outmonlaws.github.io`.

## Privacy and counting model

The Windows client creates a random UUIDv4 once per local installation and stores it in the current user's application settings. The Worker hashes this value with SHA-256 before storing it. The raw UUID is not stored. No name, email, hostname, hardware ID, IP address, or event history is intentionally stored in D1. Cloudflare may process connection metadata as part of operating its network; this application does not write client IP addresses to the database.

A reinstall that creates a new local settings profile is counted as a new installation. Repeated launches and network retries using the same UUID do not increase the count. This is an anonymous installation counter, not a tamper-proof licence or proof of a unique physical device.

CORS is a browser policy, not authentication. The endpoint is public and can be called by non-browser clients; the random per-installation UUID and idempotent database key prevent accidental duplicates but cannot fully prevent deliberate counter manipulation.

## Deploy

Run the following commands from the `cloudflare-worker` directory so Wrangler loads this directory's configuration:

1. Install Node.js and Wrangler: `npm install --global wrangler`.
2. Authenticate: `wrangler login`.
3. Create the D1 database: `wrangler d1 create jarvis-install-counter`.
4. Copy the returned database ID into `wrangler.toml`.
5. Apply the schema: `wrangler d1 migrations apply jarvis-install-counter --remote`.
6. Deploy: `wrangler deploy`.
7. Copy the resulting `https://jarvis-install-counter.<your-subdomain>.workers.dev` URL into the website and Windows client configuration.

The Worker remains on the Cloudflare free plan unless the account owner explicitly changes plans. Do not add a payment method or upgrade as part of this setup.
