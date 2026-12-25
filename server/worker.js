// Cloudflare Worker behind the app.
// Secrets: BOT_TOKEN, OWNER_ID, WEBHOOK_SECRET. KV namespace binding: DB.

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json" } });

const api = async (env, method, body) => {
  const res = await fetch(`https://api.telegram.org/bot${env.BOT_TOKEN}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  return res.json();
};

const loadPosts = async (env) => (await env.DB.get("posts", "json")) || [];
const savePosts = (env, posts) => env.DB.put("posts", JSON.stringify(posts.slice(0, 200)));

function toPost(id, msg) {
  // The content is this message, or the one being replied to with a bare /send.
  const own = (msg.text ?? msg.caption ?? "").replace(/^\/send(@\w+)?\s*/, "");
  const src = own || msg.photo ? msg : msg.reply_to_message || msg;
  const raw = src.text ?? src.caption ?? "";
  const text = src === msg ? own : raw;
  const entities = src.entities || src.caption_entities || [];
  const urls = entities.filter((e) => e.type === "url" || e.type === "text_link").map((e) => {
    const shown = raw.substring(e.offset, e.offset + e.length);
    let url = e.url || shown;
    if (!/^https?:\/\//i.test(url)) url = "https://" + url;
    return { label: e.url ? shown.slice(0, 40) : "Download", url };
  });
  const links = urls.filter((l, i) => urls.findIndex((o) => o.url === l.url) === i);
  const photo = src.photo ? src.photo[src.photo.length - 1].file_id : null;
  return { id, text: text.trim(), time: msg.date, links, photo };
}

async function handleTelegram(env, update) {
  const msg = update.message;
  if (!msg) return;
  const reply = (text) => api(env, "sendMessage", { chat_id: msg.chat.id, text });
  const command = (msg.text ?? msg.caption ?? "").match(/^\/(\w+)/)?.[1];

  if (String(msg.from?.id) !== String(env.OWNER_ID)) {
    return reply(`Only the owner can post. Your ID is ${msg.from?.id}.`);
  }
  if (command === "send") {
    const post = toPost(msg.message_id, msg);
    if (!post.text && !post.photo) return reply("Use: /send your text, or reply /send to a message.");
    const posts = await loadPosts(env);
    await savePosts(env, [post, ...posts.filter((p) => p.id !== post.id)]);
    return reply(`Posted. To remove it: /delete ${post.id}`);
  }
  if (command === "delete") {
    const id = Number(msg.text.split(/\s+/)[1]);
    const posts = await loadPosts(env);
    const kept = posts.filter((p) => p.id !== id);
    await savePosts(env, kept);
    return reply(kept.length < posts.length ? "Deleted." : "No post with that number.");
  }
  return reply("Commands: /send, /delete <number>");
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Open once in a browser to connect the bot: /setup?key=WEBHOOK_SECRET
    if (url.pathname === "/setup") {
      if (url.searchParams.get("key") !== env.WEBHOOK_SECRET) return json({ ok: false }, 403);
      return json(await api(env, "setWebhook", {
        url: `${url.origin}/telegram`,
        secret_token: env.WEBHOOK_SECRET,
        allowed_updates: ["message"],
      }));
    }

    if (url.pathname === "/telegram" && request.method === "POST") {
      if (request.headers.get("x-telegram-bot-api-secret-token") !== env.WEBHOOK_SECRET) {
        return json({ ok: false }, 403);
      }
      await handleTelegram(env, await request.json());
      return json({ ok: true });
    }

    if (url.pathname === "/posts") {
      const posts = await loadPosts(env);
      return json(posts.map(({ photo, ...p }) => ({
        ...p,
        photos: photo ? [`${url.origin}/photo/${photo}`] : [],
      })));
    }

    // Proxies photos of published posts only, so the token never reaches the app.
    if (url.pathname.startsWith("/photo/")) {
      const id = url.pathname.slice("/photo/".length);
      if (!(await loadPosts(env)).some((p) => p.photo === id)) return json({ ok: false }, 404);
      const file = await api(env, "getFile", { file_id: id });
      if (!file.ok) return json({ ok: false }, 404);
      const res = await fetch(`https://api.telegram.org/file/bot${env.BOT_TOKEN}/${file.result.file_path}`);
      return new Response(res.body, {
        status: res.status,
        headers: { "content-type": "image/jpeg", "cache-control": "public, max-age=86400" },
      });
    }

    if (url.pathname === "/suggest" && request.method === "POST") {
      const body = await request.json().catch(() => null);
      const username = String(body?.username ?? "").trim().replace(/^@/, "");
      const message = String(body?.message ?? "").trim();
      if (!/^\w{4,32}$/.test(username) || !message || message.length > 1000) {
        return json({ ok: false }, 400);
      }
      // One message per minute per address, to limit spam.
      const key = `rate:${request.headers.get("cf-connecting-ip")}`;
      if (await env.DB.get(key)) return json({ ok: false }, 429);
      await env.DB.put(key, "1", { expirationTtl: 60 });
      const sent = await api(env, "sendMessage", {
        chat_id: env.OWNER_ID,
        text: `New suggestion from @${username}:\n\n${message}`,
      });
      return json({ ok: sent.ok }, sent.ok ? 200 : 502);
    }

    return json({ ok: false }, 404);
  },
};
