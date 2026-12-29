/**
 * Mosaed backend (Cloudflare Worker).
 *
 * Why this file exists: the model key must never live on the phone. The phone posts
 * {command, screen, text_only} here; this Worker is the only place that holds the key,
 * and it answers with exactly one action.
 *
 * It can also LOOK SOMETHING UP before it acts. If the model says it needs information,
 * it answers {"type":"lookup","query":"..."}; the Worker runs one search, feeds a short
 * digest back, and asks the model again for the real action. One lookup per task, maximum,
 * so a task cannot turn into a browsing session.
 *
 * Search providers, in order, all free:
 *   1. Tavily      - if TAVILY_API_KEY is set (1,000 free credits a month).
 *   2. Serper      - if SERPER_API_KEY is set (2,500 free queries, one-off).
 *   3. Wikipedia   - no key at all, always available (Arabic then English).
 *   4. DuckDuckGo Instant Answer - no key, thin, last resort.
 *
 * Deploy:
 *   wrangler secret put GEMINI_API_KEY
 *   wrangler secret put APP_TOKEN
 *   wrangler secret put TAVILY_API_KEY     # optional
 *   wrangler deploy
 */

const ALLOWED = ["open_app", "tap_text", "type_text", "scroll", "back", "home", "wait", "say", "done", "refuse"];

const SYSTEM = `أنت "مساعد"، وكيل بيشغّل تليفون أندرويد بأوامر مصرية.
قواعد صارمة:
- ردك JSON بس، من غير أي كلام حواليه.
- خطوة واحدة في كل رد.
- الأنواع المسموحة: open_app, tap_text, type_text, scroll, back, home, wait, say, done, refuse.
- لو محتاج معلومة مش موجودة في الشاشة ولا عندك (زي سعر، موعد، نتيجة، معنى، طريقة)، اكتب: {"type":"lookup","query":"سؤال قصير للبحث"}
- ممنوع أكتر من lookup واحد في المهمة. لو جالك "نتيجة البحث" تحت، استخدمها ورد بخطوة عادية.
- open_app: {"type":"open_app","app":"اسم التطبيق"}
- tap_text: {"type":"tap_text","text":"النص الظاهر بالظبط على الزرار"}
- type_text: {"type":"type_text","text":"اللي يتكتب"}
- scroll / back / home: {"type":"scroll"} وهكذا
- wait: {"type":"wait","ms":800}
- لو خلصت: {"type":"done","message":"جملة قصيرة"}
- لو مش ممكن أو خطر: {"type":"refuse","message":"السبب باختصار"}
- ممنوع تمامًا اقتراح أي خطوة دفع أو تحويل فلوس أو إرسال رسالة أو حذف من غير ما تقول إنها محتاجة تأكيد في message.
- استخدم نص الشاشة اللي جاي: اختار نص موجود فيه بالظبط. متخترعش نص مش موجود.
- متكتبش أي كلام عن نفسك أو عن الموديل.`;

function json(obj, status) {
  return new Response(JSON.stringify(obj), {
    status: status || 200,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

const UA = "MosaedBot/0.1 (+https://github.com/yoseftamerx4460-cpu/mosaed)";

async function timedFetch(url, options, ms) {
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), ms);
  try {
    const opts = Object.assign({}, options);
    opts.headers = Object.assign({ "user-agent": UA }, opts.headers || {});
    opts.signal = ctrl.signal;
    return await fetch(url, opts);
  } finally {
    clearTimeout(t);
  }
}

function stripTags(s) {
  return String(s == null ? "" : s).replace(/<[^>]*>/g, "");
}

function clip(s, n) {
  const t = String(s == null ? "" : s).replace(/\s+/g, " ").trim();
  return t.length > n ? t.slice(0, n) + "…" : t;
}

// ---------------------------------------------------------------- search

async function tavily(query, key) {
  const res = await timedFetch("https://api.tavily.com/search", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ api_key: key, query, max_results: 3, include_answer: true, search_depth: "basic" }),
  }, 7000);
  if (!res.ok) throw new Error("tavily_" + res.status);
  const d = await res.json();
  const items = (d.results || []).map((r) => ({ title: r.title || "", url: r.url || "", snippet: clip(r.content, 300) }));
  const text = (d.answer ? "خلاصة: " + clip(d.answer, 400) + "\n" : "") +
    items.map((it, i) => (i + 1) + ") " + it.title + " — " + it.url + "\n   " + it.snippet).join("\n");
  return { provider: "tavily", text, sources: items.map((i) => i.url).filter(Boolean) };
}

async function serper(query, key) {
  const res = await timedFetch("https://google.serper.dev/search", {
    method: "POST",
    headers: { "content-type": "application/json", "X-API-KEY": key },
    body: JSON.stringify({ q: query, num: 3 }),
  }, 7000);
  if (!res.ok) throw new Error("serper_" + res.status);
  const d = await res.json();
  const items = (d.organic || []).slice(0, 3).map((r) => ({ title: r.title || "", url: r.link || "", snippet: clip(r.snippet, 300) }));
  const text = (d.answerBox && d.answerBox.answer ? "خلاصة: " + clip(d.answerBox.answer, 400) + "\n" : "") +
    items.map((it, i) => (i + 1) + ") " + it.title + " — " + it.url + "\n   " + it.snippet).join("\n");
  return { provider: "serper", text, sources: items.map((i) => i.url).filter(Boolean) };
}

function clipKeepLines(s, n) {
  const t = String(s == null ? "" : s).replace(/[ \t]+/g, " ").trim();
  return t.length > n ? t.slice(0, n) + "…" : t;
}

function isArabic(q) {
  return /[\u0600-\u06FF]/.test(q);
}

async function wikipedia(query) {
  const lang = isArabic(query) ? "ar" : "en";
  const base = "https://" + lang + ".wikipedia.org/w/api.php";
  const s = await timedFetch(base + "?action=query&list=search&srsearch=" + encodeURIComponent(query) +
    "&format=json&srlimit=2", {}, 6000);
  if (!s.ok) throw new Error("wikipedia_" + s.status);
  const sd = await s.json();
  const hits = ((sd.query && sd.query.search) || []).slice(0, 2);
  if (!hits.length) return { provider: "wikipedia-" + lang, text: "", sources: [] };
  const out = [];
  const sources = [];
  for (const hit of hits) {
    const url = "https://" + lang + ".wikipedia.org/wiki/" + encodeURIComponent(hit.title.replace(/ /g, "_"));
    sources.push(url);
    const e = await timedFetch(base + "?action=query&prop=extracts&exintro=1&explaintext=1&redirects=1&format=json&titles=" +
      encodeURIComponent(hit.title), {}, 6000);
    let intro = "";
    if (e.ok) {
      const ed = await e.json();
      const pages = (ed.query && ed.query.pages) || {};
      const first = Object.keys(pages)[0];
      intro = first ? pages[first].extract : "";
    }
    out.push((out.length + 1) + ") " + hit.title + " — " + url + "\n   " + clip(intro || stripTags(hit.snippet), 400));
  }
  return { provider: "wikipedia-" + lang, text: out.join("\n"), sources };
}

async function ddgInstant(query) {
  const res = await timedFetch("https://api.duckduckgo.com/?q=" + encodeURIComponent(query) +
    "&format=json&no_html=1&skip_disambig=1", {}, 6000);
  if (!res.ok) throw new Error("ddg_" + res.status);
  const d = await res.json();
  const bits = [];
  const sources = [];
  if (d.AbstractText) {
    bits.push("1) " + (d.Heading || query) + " — " + (d.AbstractURL || "https://duckduckgo.com/?q=" + encodeURIComponent(query)) +
      "\n   " + clip(d.AbstractText, 400));
    if (d.AbstractURL) sources.push(d.AbstractURL);
  }
  for (const t of (d.RelatedTopics || []).slice(0, 2)) {
    if (t.Text) bits.push((bits.length + 1) + ") " + clip(t.Text, 200) + "\n   " + (t.FirstURL || ""));
    if (t.FirstURL) sources.push(t.FirstURL);
  }
  return { provider: "ddg-instant", text: bits.join("\n"), sources };
}

/** One lookup, best available free provider, never throws. */
async function searchWeb(query, env) {
  const tries = [];
  if (env.TAVILY_API_KEY) tries.push(() => tavily(query, env.TAVILY_API_KEY));
  if (env.SERPER_API_KEY) tries.push(() => serper(query, env.SERPER_API_KEY));
  tries.push(() => wikipedia(query));
  tries.push(() => ddgInstant(query));
  const errors = [];
  for (const run of tries) {
    try {
      const r = await run();
      if (r && r.text && r.text.trim()) {
        return { provider: r.provider, text: clipKeepLines(stripTags(r.text), 1200), sources: r.sources.slice(0, 3), errors };
      }
      errors.push(r && r.provider ? r.provider + ":empty" : "empty");
    } catch (e) {
      errors.push(String((e && e.message) || e).slice(0, 80));
    }
  }
  return { provider: "none", text: "", sources: [], errors };
}

// ---------------------------------------------------------------- model

async function askModel(prompt, env) {
  const model = env.MODEL || "gemini-3.5-flash-lite";
  const url = "https://generativelanguage.googleapis.com/v1beta/models/" +
    encodeURIComponent(model) + ":generateContent?key=" + encodeURIComponent(env.GEMINI_API_KEY);
  const res = await timedFetch(url, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      contents: [{ role: "user", parts: [{ text: prompt }] }],
      generationConfig: { temperature: 0, maxOutputTokens: 220, responseMimeType: "application/json" },
    }),
  }, 12000);
  const answer = await res.text();
  if (!res.ok) throw new Error("model_http_" + res.status + ":" + answer.slice(0, 200));
  const parsed = JSON.parse(answer);
  const parts = parsed.candidates && parsed.candidates[0] && parsed.candidates[0].content &&
    parsed.candidates[0].content.parts;
  const text = parts && parts[0] && parts[0].text ? parts[0].text : "";
  const cleaned = text.replace(/^```(?:json)?/i, "").replace(/```$/, "").trim();
  const outer = JSON.parse(cleaned);
  return outer.action || outer;
}

function whitelist(action) {
  const out = { type: action.type };
  if (action.app) out.app = String(action.app).slice(0, 80);
  if (action.text) out.text = String(action.text).slice(0, 300);
  if (action.message) out.message = String(action.message).slice(0, 300);
  if (action.ms) out.ms = Math.max(0, Math.min(3000, Number(action.ms) || 800));
  return out;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET") {
      const authOk = !env.APP_TOKEN || request.headers.get("x-mosaed-token") === env.APP_TOKEN;
      if (url.pathname === "/search") {
        if (!authOk) return json({ error: "unauthorized" }, 401);
        const q = (url.searchParams.get("q") || "").slice(0, 200);
        if (!q) return json({ error: "no_query" }, 400);
        const r = await searchWeb(q, env);
        return json(r);
      }
      return json({ ok: true, model: env.MODEL || "gemini-3.5-flash-lite", lookup: true });
    }
    if (request.method !== "POST") return json({ error: "method_not_allowed" }, 405);
    if (env.APP_TOKEN && request.headers.get("x-mosaed-token") !== env.APP_TOKEN) {
      return json({ error: "unauthorized" }, 401);
    }
    if (!env.GEMINI_API_KEY) return json({ error: "server_missing_key" }, 500);

    let body;
    try {
      body = await request.json();
    } catch (e) {
      return json({ error: "bad_json" }, 400);
    }

    const command = String(body.command || "").slice(0, 500);
    const screen = String(body.screen || "").slice(0, 8000);
    if (!command) return json({ error: "no_command" }, 400);

    const base = SYSTEM + "\n\nالأمر: " + command + "\n\nنص الشاشة:\n" + screen;
    let trace = null;
    let action;
    try {
      action = await askModel(base, env);
      if (action && action.type === "lookup") {
        const q = String(action.query || action.text || "").slice(0, 200);
        if (!q) return json({ action: { type: "refuse", message: "محتاج معلومة بس مش عارف أسأل عن إيه" } });
        const found = await searchWeb(q, env);
        trace = { lookup: { query: q, provider: found.provider, sources: found.sources } };
        const withDigest = found.text
          ? base + "\n\nنتيجة البحث عن: " + q + "\n" + found.text + "\n\nممنوع lookup تاني. رد بخطوة واحدة."
          : base + "\n\nالبحث عن \"" + q + "\" مجابش نتيجة. ممنوع lookup تاني. كمّل باللي عندك أو قول إنك مش عارف.";
        action = await askModel(withDigest, env);
        if (action && action.type === "lookup") {
          action = { type: "refuse", message: "محتاج معلومة مش موجودة ومش لاقيها، ومش هخمّن" };
        }
      }
    } catch (e) {
      return json({ error: "model_failed", detail: String(e.message || e).slice(0, 200) }, 502);
    }

    if (!action || ALLOWED.indexOf(action.type) === -1) {
      return json({ action: { type: "refuse", message: "الخادم رجّع خطوة مش مسموحة" }, trace });
    }
    const out = whitelist(action);
    return json(trace ? { action: out, trace } : { action: out });
  },
};
