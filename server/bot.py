"""Run by .github/workflows/bot.yml: reads the bot's messages and publishes /send posts.

Posts live in posts.json and photos/ on the `data` branch, which the app reads.
"""
import json, os, pathlib, re, subprocess, urllib.request

TOKEN = os.environ["BOT_TOKEN"]
OWNER = os.environ.get("OWNER_ID", "").strip()
REPO = os.environ.get("GITHUB_REPOSITORY", "")
DATA = pathlib.Path(os.environ.get("DATA_DIR", "data"))


def api(method, **params):
    request = urllib.request.Request(
        f"https://api.telegram.org/bot{TOKEN}/{method}",
        json.dumps(params).encode(), {"content-type": "application/json"})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)["result"]


def reply(chat, text):
    try:
        api("sendMessage", chat_id=chat, text=text)
    except Exception as error:  # a blocked bot must not stop the run
        print("reply failed:", type(error).__name__)


def save_photo(photo):
    name = f"photos/{photo['file_unique_id']}.jpg"
    path = api("getFile", file_id=photo["file_id"])["file_path"]
    (DATA / "photos").mkdir(exist_ok=True)
    with urllib.request.urlopen(f"https://api.telegram.org/file/bot{TOKEN}/{path}", timeout=60) as r:
        (DATA / name).write_bytes(r.read())
    return f"https://raw.githubusercontent.com/{REPO}/data/{name}"


def to_post(msg):
    # The content is this message, or the one replied to with a bare /send.
    raw = msg.get("text") or msg.get("caption") or ""
    own = re.sub(r"^/send(@\w+)?\s*", "", raw)
    src = msg if own or "photo" in msg else msg.get("reply_to_message", msg)
    full = src.get("text") or src.get("caption") or ""
    utf16 = full.encode("utf-16-le")  # Telegram offsets count UTF-16 units
    links = {}
    for e in src.get("entities") or src.get("caption_entities") or []:
        if e["type"] not in ("url", "text_link"):
            continue
        shown = utf16[e["offset"] * 2:(e["offset"] + e["length"]) * 2].decode("utf-16-le")
        url = e.get("url") or shown
        if not re.match(r"https?://", url, re.I):
            url = "https://" + url
        links.setdefault(url, shown[:40] if "url" in e else "Download")
    return {
        "id": msg["message_id"],
        "text": (own if src is msg else full).strip(),
        "time": msg["date"],
        "links": [{"label": label, "url": url} for url, label in links.items()],
        "photos": [save_photo(src["photo"][-1])] if "photo" in src else [],
    }


def handle(msg, posts):
    chat, sender = msg["chat"]["id"], msg.get("from", {})
    text = msg.get("text") or msg.get("caption") or ""
    match = re.match(r"/(\w+)", text)
    command = match.group(1) if match else None
    if msg["chat"]["type"] != "private":
        return posts
    if command == "id":
        reply(chat, f"Your ID is {sender.get('id')}")
    elif OWNER and str(sender.get("id")) == OWNER:
        if command == "send":
            post = to_post(msg)
            if not post["text"] and not post["photos"]:
                reply(chat, "Use: /send your text, or reply /send to a message.")
                return posts
            posts = [post] + [p for p in posts if p["id"] != post["id"]]
            reply(chat, f"Posted. To remove it: /delete {post['id']}")
        elif command == "delete":
            number = (text.split() + ["", ""])[1]
            kept = [p for p in posts if str(p["id"]) != number]
            reply(chat, "Deleted." if len(kept) < len(posts) else "No post with that number.")
            posts = kept
        else:
            reply(chat, "Commands: /send, /delete <number>")
    elif command == "start":
        reply(chat, "Send your bug report or ROM suggestion here.")
    elif text and OWNER:
        name = "@" + sender["username"] if "username" in sender else sender.get("first_name", "Someone")
        reply(OWNER, f"New suggestion from {name} (ID {sender.get('id')}):\n\n{text[:3500]}")
        reply(chat, "Sent. Thank you!")
    return posts


def git(*args):
    subprocess.run(["git", "-C", str(DATA), *args], check=True)


def main():
    file = DATA / "posts.json"
    old = json.loads(file.read_text()) if file.exists() else {"bot": "", "posts": []}
    updates = api("getUpdates", timeout=0, allowed_updates=["message"])
    posts = old["posts"]
    for update in updates:
        if "message" not in update:
            continue
        try:
            posts = handle(update["message"], posts)
        except Exception as error:  # skip a bad message instead of retrying it forever
            print("message failed:", type(error).__name__)
    new = {"bot": api("getMe")["username"], "posts": posts[:200]}
    if new != old or not file.exists():
        file.write_text(json.dumps(new, ensure_ascii=False, indent=1))
        git("add", "-A")
        git("commit", "-qm", "Update posts")
        git("push", "-q", "origin", "HEAD:data")
    if updates:  # confirm only after the posts are saved
        api("getUpdates", offset=updates[-1]["update_id"] + 1, timeout=0)


if __name__ == "__main__":
    main()
