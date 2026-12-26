#!/usr/bin/env python3
"""ROM Updates bot. Run in Termux:  python rombot.py

Put a .env file next to this script:
    BOT_TOKEN=token from @BotFather
    OWNER_ID=your Telegram ID (send /id to the bot to see it)
    FRIEND_ID=optional; a second person who can post
    FRIEND2_ID=optional; a third person who can post
    GITHUB_TOKEN=optional; if missing, the `gh auth login` token is used
"""
import base64, json, os, pathlib, re, secrets, subprocess, sys, time, urllib.error, urllib.request

REPO, BRANCH = "ansh-m14x/app-debug", "data"
HELP = """📖 <b>How to use</b>

👥 <b>Everyone</b>
/feedback: pick a ROM and send feedback to its poster
/help: show this guide
/request your ROM post: ask for it to be added (text or photo)

🔒 <b>Owner and access users only</b>
1. Forward a post here, or send /send with your text.
2. Pick a category (for ROM posts, AOSP or port).
3. Tap Refresh in the app.

/send: new post
/list: posts and their numbers
/edit number text: change a post
/delete: choose a post to remove

Access users can edit and delete only their own posts."""

COMMANDS = [
    ("start", "Start the bot"),
    ("help", "How to use"),
    ("feedback", "Send feedback"),
    ("request", "Request a ROM post"),
    ("send", "New post (owner and access users only)"),
    ("list", "Show posts (owner and access users only)"),
    ("edit", "Edit a post (owner and access users only)"),
    ("delete", "Delete a post (owner and access users only)"),
]
PROMPT = "📝 Send your post now"
# Kept on this phone only: requester IDs must not go into the public repo.
REQUESTS = pathlib.Path(__file__).resolve().with_name("requests.json")
BANNER = f"https://raw.githubusercontent.com/{REPO}/tapas/server/banner.png"


def load_env():
    env = dict(os.environ)
    file = pathlib.Path(__file__).resolve().with_name(".env")
    if file.exists():
        for line in file.read_text().splitlines():
            key, sep, value = line.partition("=")
            if sep and not key.strip().startswith("#"):
                env[key.strip()] = value.strip().strip("\"'")
    return env


ENV = load_env()
TOKEN = ENV.get("BOT_TOKEN", "")
OWNER = ENV.get("OWNER_ID", "")
FRIEND = ENV.get("FRIEND_ID", "")
FRIEND2 = ENV.get("FRIEND2_ID", "")


def poster_name(user_id):
    """The name shown on posts, or None if this person may not post."""
    if OWNER not in ("", "0") and str(user_id) == OWNER:
        return ENV.get("OWNER_NAME", "ansh-m14x")
    if FRIEND not in ("", "0") and str(user_id) == FRIEND:
        return ENV.get("FRIEND_NAME", "JackeOWie")
    if FRIEND2 not in ("", "0") and str(user_id) == FRIEND2:
        return ENV.get("FRIEND2_NAME", "𝗥𝗮𝗺𝟭𝗻")
    return None




def github_token():
    if ENV.get("GITHUB_TOKEN"):
        return ENV["GITHUB_TOKEN"]
    try:
        return subprocess.check_output(["gh", "auth", "token"], text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        sys.exit("Run `gh auth login`, or add GITHUB_TOKEN to .env")


def call(url, data=None, headers=None, method=None):
    body = json.dumps(data).encode() if data is not None else None
    request = urllib.request.Request(
        url, body, {"content-type": "application/json", **(headers or {})}, method=method)
    with urllib.request.urlopen(request, timeout=70) as response:
        return json.load(response)


def api(method, **params):
    return call(f"https://api.telegram.org/bot{TOKEN}/{method}", params)["result"]


def github(path, data=None):
    url = f"https://api.github.com/repos/{REPO}/contents/{path}"
    if data is None:
        url += f"?ref={BRANCH}"
    return call(url, data, {"authorization": f"Bearer {GH}",
                            "accept": "application/vnd.github+json"},
                "PUT" if data is not None else None)


def read_file(path):
    try:
        return github(path)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise


def write_file(path, content, sha=None):
    data = {"message": f"Update {path}", "branch": BRANCH,
            "content": base64.b64encode(content).decode()}
    if sha:
        data["sha"] = sha
    github(path, data)


def save_photo(photo):
    name = f"photos/{photo['file_unique_id']}.jpg"
    if not read_file(name):
        path = api("getFile", file_id=photo["file_id"])["file_path"]
        url = f"https://api.telegram.org/file/bot{TOKEN}/{path}"
        with urllib.request.urlopen(url, timeout=70) as response:
            write_file(name, response.read())
    return f"https://raw.githubusercontent.com/{REPO}/{BRANCH}/{name}"


def to_post(msg):
    # The content is this message, or the one replied to with a bare /send.
    raw = msg.get("text") or msg.get("caption") or ""
    own = re.sub(r"^/(send|request)(@\w+)?\s*", "", raw)
    src = msg if own or "photo" in msg else msg.get("reply_to_message", msg)
    full = src.get("text") or src.get("caption") or ""
    utf16 = full.encode("utf-16-le")  # Telegram offsets count UTF-16 units
    links, above = {}, {}
    for e in src.get("entities") or src.get("caption_entities") or []:
        if e["type"] not in ("url", "text_link"):
            continue
        shown = utf16[e["offset"] * 2:(e["offset"] + e["length"]) * 2].decode("utf-16-le")
        url = e.get("url") or shown
        if not re.match(r"https?://", url, re.I):
            url = "https://" + url
        links.setdefault(url, shown[:40] if "url" in e else "Download")
        lines = utf16[:e["offset"] * 2].decode("utf-16-le").split("\n")
        above.setdefault(url, lines[-2].strip(" ▪️•:-") if len(lines) > 1 else "")
    names = list(links.values())
    for url, label in links.items():
        if names.count(label) > 1 and 0 < len(above[url]) <= 20:
            links[url] = f"{above[url]} · {label}"
    return {
        "id": msg["message_id"],
        "text": (own if src is msg else full).strip(),
        "time": msg["date"],
        "links": [{"label": label, "url": url} for url, label in links.items()],
        "photos": [save_photo(src["photo"][-1])] if "photo" in src else [],
    }


CATEGORIES = {"rom": "1) ROM post", "building": "2) Currently building", "upcoming": "3) Upcoming builds"}
ROM_TYPES = {"rom_aosp": "AOSP ROM", "rom_port": "Port ROM"}
WELCOME = """👋 <b>Welcome to T2pas Updates!</b>

💬 To report a bug or share an idea, send /feedback and choose the ROM.

📮 To ask for your ROM post to be added, type /request.

📖 /help shows all commands."""


def load_requests():
    return json.loads(REQUESTS.read_text()) if REQUESTS.exists() else {}


def save_requests(requests):
    REQUESTS.write_text(json.dumps(dict(list(requests.items())[-500:])))


def approvers():
    return [i for i in (OWNER, FRIEND, FRIEND2) if i not in ("", "0")]


def rom_type_buttons(data="{}", cancel="no"):
    row = [{"text": label, "callback_data": data.format(key)} for key, label in ROM_TYPES.items()]
    return {"inline_keyboard": [row, [{"text": "✖️ Cancel", "callback_data": cancel}]]}


def category_fields(choice):
    """Turns a button choice into the fields saved on a post."""
    if choice in ROM_TYPES:
        return {"category": "rom", "type": choice.removeprefix("rom_")}
    return {"category": choice}


SECTIONS = {"aosp": "AOSP ROMs", "port": "Port ROMs",
            "building": "Currently building", "upcoming": "Upcoming builds"}


def section_of(post):
    category = post.get("category", "rom")
    return post.get("type", "aosp") if category == "rom" else category


def can_change(user_id, post):
    """The owner can change every post; others only their own."""
    if str(user_id) == OWNER:
        return True
    name = poster_name(user_id)
    approved = load_requests().get(post.get("request"), {}).get("by_id") == user_id
    return bool(name) and (post.get("author") == name or approved)


def section_buttons():
    rows = [[{"text": label, "callback_data": f"del:in:{key}"}] for key, label in SECTIONS.items()]
    return {"inline_keyboard": rows + [[{"text": "✖️ Cancel", "callback_data": "del:no"}]]}


def delete_menu(query, posts, replies):
    """The /delete buttons: section, then post, then confirmation."""
    menu, user = query.get("message", {}), query["from"]["id"]
    parts = query["data"].split(":")
    if not poster_name(user):
        return posts

    def show(words, rows=None):
        replies.append(("answerCallbackQuery", {"callback_query_id": query["id"]}))
        extra = {"reply_markup": {"inline_keyboard": rows}} if rows else {}
        replies.append(("editMessageText", {
            "chat_id": menu["chat"]["id"], "message_id": menu["message_id"], "text": words, **extra}))

    def button(label, data):
        return [{"text": label, "callback_data": data}]

    action = parts[1]
    if action == "no":
        show("Cancelled. Nothing was deleted.")
    elif action == "back":
        show("🗑 Delete from where?", section_buttons()["inline_keyboard"])
    elif action == "in":
        mine = [p for p in posts if section_of(p) == parts[2] and can_change(user, p)][:30]
        rows = [button(f"{p['id']}. {p['text'].replace(chr(10), ' ')[:40] or '(photo)'}",
                       f"del:ask:{p['id']}:{p['time']}") for p in mine]
        show(f"{SECTIONS[parts[2]]}: which post?" if mine else "No posts you can delete here.",
             rows + [button("⬅️ Back", "del:back"), button("✖️ Cancel", "del:no")])
    else:
        # The time guards against an old button hitting a reused post number.
        found = next((p for p in posts if [str(p["id"]), str(p["time"])] == parts[2:4]), None)
        if not found or not can_change(user, found):
            show("That post is no longer available.")
        elif action == "ask":
            show(f"Delete post {found['id']}?\n\n{found['text'][:200] or '(photo)'}",
                 [button("🗑 Yes, delete", f"del:yes:{found['id']}:{found['time']}"),
                  button("⬅️ Back", f"del:in:{section_of(found)}")])
        elif action == "yes":
            show(f"🗑 Deleted post {found['id']}.")
            return [p for p in posts if p is not found]
    return posts


FEEDBACK_PROMPT = "✍️ Write your feedback"


def post_title(post):
    lines = [line.strip() for line in post.get("text", "").splitlines() if line.strip()]
    title = next((line for line in lines if not line.startswith("#")), lines[0] if lines else "")
    return title[:40] or f"Post {post['id']}"


def poster_id(post):
    """Who to send feedback about this post to; the owner if that person is unknown."""
    by_id = load_requests().get(post.get("request"), {}).get("by_id")
    for user in ([str(by_id)] if by_id else []) + approvers():
        if poster_name(user) and (user == str(by_id) or poster_name(user) == post.get("author")):
            return user
    return OWNER


def feedback_buttons(posts):
    roms = [p for p in posts if p.get("category", "rom") == "rom"][:30]
    rows = [[{"text": post_title(p), "callback_data": f"fb:{p['id']}:{p['time']}"}] for p in roms]
    rows.append([{"text": "📱 App or something else", "callback_data": "fb:0"}])
    return {"inline_keyboard": rows + [[{"text": "✖️ Cancel", "callback_data": "fb:no"}]]}


def send_feedback(sender, words, post, say):
    target = poster_id(post) if post else OWNER
    if target in ("", "0"):
        say("Feedback isn't ready yet. Please try later.")
        return
    name = "@" + sender["username"] if "username" in sender else sender.get("first_name", "Someone")
    about = f" about {post_title(post)} (post {post['id']})" if post else ""
    say(f"💬 New feedback from {name} (ID {sender.get('id')}){about}:\n\n{words[:3500]}", target)
    say("✅ Thank you! Your feedback was sent.")


def find_post(posts, number, time_):
    return next((p for p in posts if str(p["id"]) == number and str(p["time"]) == time_), None)


def pick_feedback(query, posts, replies):
    """A user tapped the ROM their feedback is about."""
    menu, sender = query.get("message", {}), query["from"]
    chat = menu["chat"]["id"]
    parts = query["data"].split(":")

    def show(words):
        replies.append(("answerCallbackQuery", {"callback_query_id": query["id"]}))
        replies.append(("editMessageText", {
            "chat_id": chat, "message_id": menu["message_id"], "text": words}))

    def say(words, to=chat, **extra):
        replies.append(("sendMessage", {"chat_id": to, "text": words, **extra}))

    if parts[1] == "no":
        show("Cancelled. Nothing was sent.")
        return
    post = find_post(posts, parts[1], parts[2]) if len(parts) == 3 else None
    if parts[1] != "0" and not post:
        show("That post is no longer available. Send /feedback again.")
        return
    original = menu.get("reply_to_message", {}).get("text", "")
    words = re.sub(r"^/feedback(@\w+)?\s*", "", original)
    show(f"Selected: {post_title(post) if post else 'App or something else'}")
    if words:
        send_feedback(sender, words, post, say)
    else:
        ref = f"{post['id']}:{post['time']}" if post else "0:0"
        say(f"{FEEDBACK_PROMPT} as a reply to this message.\nref {ref}",
            reply_markup={"force_reply": True})


def review(query, posts, replies):
    """A poster answered Yes/No, or picked a category, for someone's request."""
    menu = query.get("message", {})
    author = poster_name(query["from"]["id"])
    _, action, key = query["data"].split(":")
    if not author:
        return posts
    requests = load_requests()
    request, source = requests.get(key), menu.get("reply_to_message")

    def done(words, **extra):
        replies.append(("answerCallbackQuery", {"callback_query_id": query["id"]}))
        replies.append(("editMessageText", {
            "chat_id": menu["chat"]["id"], "message_id": menu["message_id"], "text": words, **extra}))

    def tell(words):
        replies.append(("sendMessage", {"chat_id": request["user"], "text": words}))

    def tell_approvers(words):
        """Only people with posting access learn who decided."""
        for other in approvers():
            if other != str(query["from"]["id"]):
                replies.append(("sendMessage", {"chat_id": other, "text": words}))

    if not request or not source:
        done("This request is no longer available.")
    elif request["done"] or any(p.get("request") == key for p in posts):
        done(f"Already handled by {request.get('by', 'another approver')}.")
    elif action == "no":
        request.update(done=True, by=author)
        save_requests(requests)
        tell_approvers(f"✖️ {author} rejected the request from {request['name']}.")
        done(f"Rejected the request from {request['name']}.")
        tell("❌ No, your ROM post request was not approved.")
    elif action == "yes":
        done(f"Request from {request['name']}. Which category?",
             reply_markup=category_buttons(f"req:{{}}:{key}", f"req:no:{key}"))
    elif action == "rom":
        done(f"Request from {request['name']}. AOSP or port ROM?",
             reply_markup=rom_type_buttons(f"req:{{}}:{key}", f"req:no:{key}"))
    elif action in CATEGORIES or action in ROM_TYPES:
        post = to_post(source)
        post.update(id=max((p["id"] for p in posts), default=0) + 1, author="", request=key,
                    **category_fields(action))
        done(f"✅ Posted as number {post['id']} (request from {request['name']}).")
        tell("✅ Yes! Your ROM post was approved and posted in the app.")
        tell_approvers(f"✅ {author} approved the request from {request['name']} (post {post['id']}).")
        replies.append(("request_done", {"key": key, "by": author, "by_id": query["from"]["id"]}))
        return [post] + posts
    return posts


def category_buttons(data="{}", cancel="no"):
    rows = [[{"text": label, "callback_data": data.format(key)}] for key, label in CATEGORIES.items()]
    return {"inline_keyboard": rows + [[{"text": "✖️ Cancel", "callback_data": cancel}]]}


def choose(query, posts, replies):
    """A poster tapped a button under one of the bot's questions."""
    if query.get("data", "").startswith("fb:"):
        pick_feedback(query, posts, replies)
        return posts
    if query.get("data", "").startswith("del:"):
        return delete_menu(query, posts, replies)
    if query.get("data", "").startswith("req:"):
        return review(query, posts, replies)
    menu = query.get("message", {})
    source, category = menu.get("reply_to_message"), query.get("data")
    author = poster_name(query["from"]["id"])
    if not author or category not in (*CATEGORIES, *ROM_TYPES, "yes", "no"):
        return posts

    def done(words, **extra):
        replies.append(("answerCallbackQuery", {"callback_query_id": query["id"]}))
        replies.append(("editMessageText", {
            "chat_id": menu["chat"]["id"], "message_id": menu["message_id"], "text": words, **extra}))

    if category == "no":
        done("Cancelled. Nothing was posted.")
        return posts
    if category == "yes":
        done("📂 Which category?", reply_markup=category_buttons())
        return posts
    if not source:
        done("That message is gone. Send it again.")
        return posts
    if any(p.get("source") == source["message_id"]
           and p.get("source_chat", menu["chat"]["id"]) == menu["chat"]["id"] for p in posts):
        done("Already posted.")
        return posts
    if category == "rom":
        done("📱 AOSP or port ROM?", reply_markup=rom_type_buttons())
        return posts
    post = to_post(source)
    post.update(id=max((p["id"] for p in posts), default=0) + 1,
                source=source["message_id"], author=author, **category_fields(category))
    post["source_chat"] = menu["chat"]["id"]
    done(f"✅ Posted as number {post['id']} in {ROM_TYPES.get(category) or CATEGORIES[category][3:]}.")
    if str(query["from"]["id"]) != OWNER and OWNER not in ("", "0"):
        replies.append(("sendMessage", {"chat_id": OWNER, "text":
            f"🔔 {author} posted number {post['id']} in {SECTIONS[section_of(post)]}:\n\n"
            f"{post['text'][:300] or '(photo)'}"}))
    return [post] + posts


def ask_approval(to, from_chat, message, key, text):
    """Shows the requested post to an approver, with Yes/No under it."""
    copy = api("copyMessage", chat_id=to, from_chat_id=from_chat, message_id=message)
    api("sendMessage", chat_id=to, text=text, reply_to_message_id=copy["message_id"],
        reply_markup={"inline_keyboard": [[
            {"text": "✅ Yes", "callback_data": f"req:yes:{key}"},
            {"text": "✖️ No", "callback_data": f"req:no:{key}"}]]})


def handle(msg, posts, replies):
    """Returns the new post list; messages to send are added to `replies`."""
    chat, sender = msg["chat"]["id"], msg.get("from", {})
    text = msg.get("text") or msg.get("caption") or ""
    match = re.match(r"/(\w+)", text)
    command = match.group(1) if match else None
    def say(words, to=chat, **extra):
        if to == chat:
            extra = {"reply_to_message_id": msg["message_id"],
                     "allow_sending_without_reply": True, **extra}
        replies.append(("sendMessage", {"chat_id": to, "text": words, **extra}))
    if msg["chat"]["type"] != "private":
        return posts
    asked = msg.get("reply_to_message", {})
    answers_prompt = (not command and asked.get("from", {}).get("is_bot")
                      and asked.get("text", "").startswith(PROMPT))
    if answers_prompt and poster_name(sender.get("id")):
        command = "send"
    ref = None
    if (not command and asked.get("from", {}).get("is_bot")
            and asked.get("text", "").startswith(FEEDBACK_PROMPT)):
        ref = re.search(r"ref (\d+):(\d+)", asked["text"])
        command = "feedback"
    if not command and not answers_prompt and poster_name(sender.get("id")):
        # An album arrives as several messages; ask only about the captioned one.
        if not (text or "photo" in msg) or ("media_group_id" in msg and not text):
            return posts
        entities = msg.get("entities") or msg.get("caption_entities") or []
        links = sum(e["type"] in ("url", "text_link") for e in entities)
        say(f"Do you want to post this?\n🔗 Links found: {links}", reply_markup={"inline_keyboard": [[
            {"text": "✅ Yes", "callback_data": "yes"}, {"text": "✖️ No", "callback_data": "no"}]]})
        return posts
    if command == "help":
        say(HELP, parse_mode="HTML")
    elif command == "id":
        say(f"Your ID is {sender.get('id')}")
    elif poster_name(sender.get("id")) and command not in ("feedback", "start", "request"):
        parts = text.split(maxsplit=2)
        number = parts[1] if len(parts) > 1 else ""
        found = next((p for p in posts if str(p["id"]) == number), None)
        if command == "send":
            own = re.sub(r"^/send(@\w+)?\s*", "", text)
            source = msg if own or "photo" in msg else msg.get("reply_to_message")
            if not source:
                say(PROMPT + " as a reply to this message. Text or photo.",
                    reply_markup={"force_reply": True})
                return posts
            say("📂 Which category?", reply_to_message_id=source["message_id"],
                reply_markup=category_buttons())
            return posts
        if command == "list":
            lines = [f"{p['id']} [{p.get('type', 'aosp') if p.get('category', 'rom') == 'rom' else p['category']}]: {p['text'][:50] or '(photo)'}"
                     for p in posts[:30]]
            say("\n".join(lines) or "No posts yet.")
        elif command == "delete" and not number:
            say("🗑 Delete from where?", reply_markup=section_buttons())
        elif command in ("edit", "delete") and not found:
            say("No post with that number. See /list.")
        elif (command in ("edit", "delete") and str(sender.get("id")) != OWNER
              and found.get("author") != poster_name(sender.get("id"))
              and load_requests().get(found.get("request"), {}).get("by_id") != sender.get("id")):
            say("You can only change your own posts.")
        elif command == "delete":
            say("🗑 Deleted.")
            return [p for p in posts if p is not found]
        elif command == "edit" and len(parts) == 3:
            urls = re.findall(r"https?://\S+", parts[2])
            changed = {**found, "text": parts[2],
                       "links": [{"label": "Download", "url": u} for u in dict.fromkeys(urls)]}
            say("✏️ Updated.")
            return [changed if p is found else p for p in posts]
        else:
            say(HELP, parse_mode="HTML")
    elif command == "request":
        own = re.sub(r"^/request(@\w+)?\s*", "", text)
        requests = load_requests()
        if not own and "photo" not in msg:
            say("❌ ROM post request should not be blank.\n\nWrite your post after the command:\n"
                "/request ROM name, device, download link")
        elif not approvers():
            say("Requests aren't ready yet. Please try later.")
        elif sum(r["user"] == chat and not r["done"] for r in requests.values()) >= 3:
            say("You already have 3 requests waiting. Please wait for a reply.")
        else:
            name = "@" + sender["username"] if "username" in sender else sender.get("first_name", "Someone")
            key = secrets.token_hex(4)
            requests[key] = {"user": chat, "name": name, "done": False}
            save_requests(requests)
            for approver in approvers():
                replies.append(("ask_approval", {
                    "to": approver, "from_chat": chat, "message": msg["message_id"], "key": key,
                    "text": f"📮 Post request from {name} (ID {sender.get('id')}).\nPost this?"}))
            say("⏳ Request sent. Please wait for approval; I will tell you the result.")
    elif command == "feedback":
        if ref:
            post = find_post(posts, *ref.groups())
            if not text:
                say("Please send your feedback as text. Send /feedback to try again.")
            elif ref.group(1) != "0" and not post:
                say("That post is no longer available. Send /feedback again.")
            else:
                send_feedback(sender, text, post, say)
        else:
            say("💬 Which ROM is your feedback about?", reply_markup=feedback_buttons(posts))
    elif command == "start":
        replies.append(("sendPhoto", {"chat_id": chat, "photo": BANNER,
                                      "caption": WELCOME, "parse_mode": "HTML"}))
    else:
        say(WELCOME, parse_mode="HTML")
    return posts


def process(updates, bot_name):
    """Saves any changes first, then replies, so a failed save is retried."""
    file = read_file("posts.json")
    old = json.loads(base64.b64decode(file["content"])) if file else {"bot": "", "posts": []}
    posts, replies = [dict(p) for p in old["posts"]], []
    for p in posts:
        if "request" in p:
            p["author"] = ""
        # posts from before names were shown are the owner's
        p.setdefault("author", ENV.get("OWNER_NAME", "ansh-m14x"))
    if not old.get("serial"):  # one time: renumber older posts 1, 2, 3...
        posts = [{**p, "id": len(posts) - i} for i, p in enumerate(posts)]
    for update in updates:
        if "message" in update:
            posts = handle(update["message"], posts, replies)
        elif "callback_query" in update:
            posts = choose(update["callback_query"], posts, replies)
    new = {"bot": bot_name, "serial": True, "posts": posts[:200]}
    if new != old:
        content = json.dumps(new, ensure_ascii=False, indent=1).encode()
        write_file("posts.json", content, file and file["sha"])
    for method, params in replies:
        try:
            if method == "ask_approval":
                ask_approval(**params)
            elif method == "request_done":
                requests = load_requests()
                requests[params["key"]].update(done=True, by=params["by"], by_id=params["by_id"])
                save_requests(requests)
            else:
                api(method, **params)
        except Exception as error:  # a blocked bot must not stop the others
            print("Reply failed:", type(error).__name__)


def main():
    global GH
    if not TOKEN:
        sys.exit("Add BOT_TOKEN to the .env file next to this script")
    GH = github_token()
    offset, bot_name = None, None
    print("Bot is running. Press Ctrl+C to stop.")
    while True:
        try:
            if bot_name is None:
                api("deleteWebhook")
                api("setMyCommands", commands=[
                    {"command": c, "description": d} for c, d in COMMANDS])
                bot_name = api("getMe")["username"]
                process([], bot_name)
            updates = api("getUpdates", offset=offset, timeout=50, allowed_updates=["message", "callback_query"])
            if updates:
                process(updates, bot_name)
                offset = updates[-1]["update_id"] + 1
        except KeyboardInterrupt:
            break
        except Exception as error:  # network drop etc.; never print the token
            print("Error:", type(error).__name__, getattr(error, "code", ""))
            time.sleep(10)


GH = ""

if __name__ == "__main__":
    main()
