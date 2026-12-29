# How a task runs (v0.2)

```
tap (app button / shortcut / quick-settings tile / spoken command)
   |
   v
MainActivity --startService(COMMAND)--> AgentService
                                          |
                          events on (WINDOW_STATE + CONTENT_CHANGED)
                          foreground notification on
                                          |
                          1. Route from his words alone: app / website / search-in-app / unknown
                             (Router.java), then Scope from the same words
                          2. POST /plan {command}  -> scope + maybe one researched fact
                                          |            (no screen has left the phone yet)
                          3. loop, at most 8 steps:
                               read screen (60 nodes / 3500 chars, hash, node ids)
                               POST /act {seq, screen_hash, history, screen}
                               check seq + hash + label still match
                               Gate.execute -> Policy verdict -> ALLOW/CONFIRM/BLOCK
                               wait for the screen to change; no change = no_effect
                                          |
                          events off, notification off
```

Read these in this order:

| File | What it does |
| --- | --- |
| `Gate.java` | the only place that touches another app |
| `Policy.java` | ALLOW / CONFIRM / BLOCK |
| `Scope.java` | the allowlist taken from his words |
| `ScreenModel.java` | the screen as the model sees it |
| `AgentService.java` | the loop, the deadlines, the event subscription |
| `backend/worker.js` | the only place a key exists |
