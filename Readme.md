# Redmi Note 12 — ROM Updates

Android app (package `com.tapas.redminote12`, branch `tapas`) with a clean,
single-screen Material 3 feed showing ROM update posts pulled live from the
Telegram channel [@RedmiNote12Updates](https://t.me/RedmiNote12Updates),
including any download links found in each post.

## How it works

- The owner sends `/send ...` to the bot; `server/worker.js` stores the post.
- The app loads posts from that server and sends suggestions through it.

## Server setup (Cloudflare Worker)

1. Create a Worker and paste in `server/worker.js`.
2. Create a KV namespace and bind it as `DB`.
3. Add secrets `BOT_TOKEN`, `OWNER_ID`, `WEBHOOK_SECRET` (letters and digits).
4. Open `https://<worker>/setup?key=<WEBHOOK_SECRET>` once.
5. Put the Worker address in `API_URL` in `gradle.properties`.

## Releasing

1. Add repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
2. Raise `APP_VERSION` in `gradle.properties` (for example `2.1`).
3. Push to the `release` branch. CI publishes `app_<version>.apk`.
