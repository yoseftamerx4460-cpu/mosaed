# Mosaed backend

The phone never holds a model key. This Worker is the only thing that talks to the model.

```
phone  --POST {command, screen, text_only}-->  Worker  --key-->  Gemini
phone  <--{action:{type,...}}---------------  Worker  <--------
```

* `GEMINI_API_KEY` - his Google AI Studio key, stored as a Worker secret.
* `APP_TOKEN` - a long random string. Type the same string into the app's "مفتاح التطبيق".
* `MODEL` - optional, defaults to `gemini-3.5-flash-lite` (the model Google points new users
  to now that `gemini-2.5-flash` is retired).

Deploy, free tier, no card:

```bash
npm i -g wrangler
wrangler login
wrangler secret put GEMINI_API_KEY
wrangler secret put APP_TOKEN
wrangler deploy
```

The app's "الخادم" setting becomes `https://<name>.<account>.workers.dev/act`.

Nothing else is stored: no accounts, no history, no logs. The Worker keeps no state.
