#!/data/data/com.termux/files/usr/bin/bash
# Runs the bot on your phone. Settings are read from ~/.rombot.env
set -u
CODE="$(cd "$(dirname "$0")" && pwd)"
ENV="$HOME/.rombot.env"
[ -f "$ENV" ] || { echo "Create $ENV first (see Readme.md)"; exit 1; }
set -a; . "$ENV"; set +a
export GITHUB_REPOSITORY="ansh-m14x/app-debug"
export DATA_DIR="$HOME/rombot-data"

if [ ! -d "$DATA_DIR/.git" ]; then
  git clone -q -b data --single-branch "https://github.com/$GITHUB_REPOSITORY" "$DATA_DIR" || exit 1
fi
git -C "$DATA_DIR" config user.name "rom-bot"
git -C "$DATA_DIR" config user.email "rom-bot@users.noreply.github.com"

command -v termux-wake-lock >/dev/null && termux-wake-lock
echo "Bot is running. Press Ctrl+C to stop."
while true; do
  # Start from what is on GitHub, so a failed push is simply retried.
  if git -C "$DATA_DIR" fetch -q origin data && git -C "$DATA_DIR" reset -q --hard FETCH_HEAD; then
    python3 "$CODE/bot.py" || echo "Run failed, retrying."
  fi
  sleep 15
done
