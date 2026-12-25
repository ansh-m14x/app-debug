# Redmi Note 12 — ROM Updates

Android app (package `com.tapas.redminote12`, branch `tapas`) with a clean,
single-screen Material 3 feed showing ROM update posts pulled live from the
Telegram channel [@RedmiNote12Updates](https://t.me/RedmiNote12Updates),
including any download links found in each post.

## How it works

- Posts, photos and links come from the channel's public web preview
  (`t.me/s/RedmiNote12Updates`). No bot token is needed.
- Older posts load as you scroll.
- Settings > Check for updates reads the latest GitHub Release.

## Releasing

1. Add repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
2. Raise `APP_VERSION` in `gradle.properties` (for example `2.1`).
3. Push to the `release` branch. CI publishes `app_<version>.apk`.
