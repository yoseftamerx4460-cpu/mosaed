# The research step: it looks things up instead of guessing

If the model needs a fact it does not have (a price, a date, a score, a meaning, a way of
doing something), it is allowed to answer with one extra type that the phone never sees:

```json
{"type":"lookup","query":"سعر الدولار النهاردة"}
```

The Worker then runs **one** search, hands the model a short digest, and asks again for the
real action. The phone still receives only the ten normal actions, so nothing about the app's
contract or its safety rails changes.

## Rules built into it

* **One lookup per task, maximum.** If the model asks twice, the second answer is replaced by
  a refusal: "محتاج معلومة مش موجودة ومش لاقيها، ومش هخمّن".
* **It never reaches the phone as an action.** If it somehow did, the phone refuses the type
  (pinned by `LookupTraceTest`).
* **It is logged.** The Worker returns `trace.lookup` with the query, the provider and the
  source URLs; the phone writes that into its local action log as a `lookup` line, so he can
  see what was researched and where the answer came from.
* **No background research.** A lookup only happens inside an active task, inside the task's
  time budget. Nothing runs between tasks.

## Where it happens now (v0.2)

The lookup moved to the planning step: `POST /plan {command}` runs before any screen leaves the
phone, returns the scope and, if a fact is needed, one digest. That way the search never sees
the screen and on-screen text can never steer it.

One provider, chosen by configuration, not a chain: Tavily if `TAVILY_API_KEY` is set (3
results, 300 characters each, 800 total, 4 second timeout), otherwise Wikipedia as the free
floor with the same budget.

## Providers, in order, all free

| Order | Provider | Needs | Free limit |
| --- | --- | --- | --- |
| 1 | Tavily | `TAVILY_API_KEY` secret | 1,000 API credits / month, no card (checked on tavily.com/pricing, Dec 29 2026) |
| 2 | Serper | `SERPER_API_KEY` secret | free tier exists (2,500 queries historically); their pricing page did not state the number tonight, so treat it as unconfirmed |
| 3 | Wikipedia (Arabic then English) | nothing | free, no key, no quota |
| 4 | DuckDuckGo Instant Answer | nothing | free, no key, thin answers only |

Tonight the Worker has no search key, so it uses **Wikipedia**, which I verified live: an
Arabic query returned an Arabic article and an English query returned an English one. Tavily
and Serper switch on by themselves the moment their key is added as a secret - no code change.

DuckDuckGo's HTML endpoint was tried and rejected: it answers 202 with an anti-bot page from a
data-centre IP, so it is not in the chain.

## The caps, raised on purpose

A lookup adds one search (about 1-2s) plus a second model call. So for v0.1.2:

* the phone's read timeout for one backend call went from 20s to **35s**;
* the per-task wall clock went from 90s to **150s**.

Both are still hard caps, still stop the task, and still show in the log with the CPU time used.
