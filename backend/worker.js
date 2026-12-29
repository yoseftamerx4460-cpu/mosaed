/**
 * Mosaed backend (Cloudflare Worker).
 *
 * Why this file exists: the model key must never live on the phone. The phone posts
 * {command, screen, text_only} here; this Worker is the only place that holds the key,
 * and it answers with exactly one action.
 *
 * Deploy (free tier):
 *   npm i -g wrangler
 *   wrangler login
 *   wrangler secret put GEMINI_API_KEY      # his Google AI Studio key
 *   wrangler secret put APP_TOKEN           # any long random string, typed into the app
 *   wrangler deploy
 *
 * The phone's "endpoint" setting is https://<worker>.workers.dev/act
 */

const ALLOWED = ["open_app", "tap_text", "type_text", "scroll", "back", "home", "wait", "say", "done", "refuse"];

const SYSTEM = `أنت "مساعد"، وكيل بيشغّل تليفون أندرويد بأوامر مصرية.
قواعد صارمة:
- ردك JSON بس، من غير أي كلام حواليه.
- خطوة واحدة في كل رد.
- الأنواع المسموحة: open_app, tap_text, type_text, scroll, back, home, wait, say, done, refuse.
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

export default {
  async fetch(request, env) {
    if (request.method === "GET") {
      return json({ ok: true, model: env.MODEL || "gemini-3.5-flash-lite" });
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

    const model = env.MODEL || "gemini-3.5-flash-lite";
    const url = "https://generativelanguage.googleapis.com/v1beta/models/" +
      encodeURIComponent(model) + ":generateContent?key=" + encodeURIComponent(env.GEMINI_API_KEY);

    const prompt = SYSTEM + "\n\nالأمر: " + command + "\n\nنص الشاشة:\n" + screen;

    let answer;
    try {
      const res = await fetch(url, {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: prompt }] }],
          generationConfig: { temperature: 0, maxOutputTokens: 200, responseMimeType: "application/json" },
        }),
      });
      answer = await res.text();
      if (!res.ok) return json({ error: "model_http_" + res.status, detail: answer.slice(0, 400) }, 502);
    } catch (e) {
      return json({ error: "model_unreachable" }, 502);
    }

    let text = "";
    try {
      const parsed = JSON.parse(answer);
      const parts = parsed.candidates && parsed.candidates[0] && parsed.candidates[0].content &&
        parsed.candidates[0].content.parts;
      text = parts && parts[0] && parts[0].text ? parts[0].text : "";
    } catch (e) {
      return json({ error: "model_bad_response" }, 502);
    }

    let action;
    try {
      const cleaned = text.replace(/^```(?:json)?/i, "").replace(/```$/, "").trim();
      const outer = JSON.parse(cleaned);
      action = outer.action || outer;
    } catch (e) {
      return json({ error: "model_not_json", detail: text.slice(0, 300) }, 502);
    }

    if (!action || ALLOWED.indexOf(action.type) === -1) {
      return json({ action: { type: "refuse", message: "الخادم رجّع خطوة مش مسموحة" } });
    }

    // Whitelist the fields the phone will ever read. Nothing else crosses the wire.
    const out = { type: action.type };
    if (action.app) out.app = String(action.app).slice(0, 80);
    if (action.text) out.text = String(action.text).slice(0, 300);
    if (action.message) out.message = String(action.message).slice(0, 300);
    if (action.ms) out.ms = Math.max(0, Math.min(3000, Number(action.ms) || 800));
    return json({ action: out });
  },
};
