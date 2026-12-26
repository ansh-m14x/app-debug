# Redmi Note 12 — ROM Updates

Android app (package `com.tapas.redminote12`, branch `tapas`) with a clean,
single-screen Material 3 feed showing ROM update posts pulled live from the
Telegram channel [@RedmiNote12Updates](https://t.me/RedmiNote12Updates),
including any download links found in each post.

## How it works

- `server/rombot.py` runs in Termux; posts are saved on the `data` branch.
- Settings go in a `.env` file next to it: `BOT_TOKEN`, `OWNER_ID`.
- Commands: `/send`, `/list`, `/edit`, `/delete`.

## Releasing

1. Add repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
2. Raise `APP_VERSION` in `gradle.properties` (for example `2.1`).
3. Push to `tapas`. CI publishes `app_<version>.apk`.
