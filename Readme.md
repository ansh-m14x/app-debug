# Redmi Note 12 — ROM Updates

Android app (package `com.tapas.redminote12`, branch `tapas`) with a clean,
single-screen Material 3 feed showing ROM update posts pulled live from the
Telegram channel [@RedmiNote12Updates](https://t.me/RedmiNote12Updates),
including any download links found in each post.

## How it works

- `server/bot.py` runs in Termux; posts are saved on the `data` branch.
- The owner sends `/send ...`; suggestions sent to the bot are forwarded to them.

## Running the bot in Termux

    pkg install git python gh
    gh auth login && gh auth setup-git
    git clone -b tapas https://github.com/ansh-m14x/app-debug ~/app-debug
    nano ~/.rombot.env      # BOT_TOKEN=...  and  OWNER_ID=...
    chmod 600 ~/.rombot.env
    bash ~/app-debug/server/termux.sh

## Releasing

1. Add repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
2. Raise `APP_VERSION` in `gradle.properties` (for example `2.1`).
3. Push to `tapas`. CI publishes `app_<version>.apk`.
