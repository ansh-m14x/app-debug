# Redmi Note 12 — ROM Updates

Android app (package `com.tapas.redminote12`, branch `tapas`) with a clean,
single-screen Material 3 feed showing ROM update posts pulled live from the
Telegram channel [@RedmiNote12Updates](https://t.me/RedmiNote12Updates),
including any download links found in each post.

## How it works

- `.github/workflows/bot.yml` runs `server/bot.py` about every 5 minutes.
- The owner sends `/send ...` to the bot; posts are saved on the `data` branch.
- Suggestions sent to the bot are forwarded to the owner.
- Secrets: `TELEGRAM_BOT_TOKEN`, `OWNER_ID` (send `/id` to the bot).

## Releasing

1. Add repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
2. Raise `APP_VERSION` in `gradle.properties` (for example `2.1`).
3. Push to the `release` branch. CI publishes `app_<version>.apk`.
