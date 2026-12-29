# How a task runs

```
tap (app button / shortcut / quick-settings tile / spoken command)
   |
   v
MainActivity  --startService(ACTION_COMMAND)-->  AgentService
                                                    |
                                    foreground notification on
                                                    |
                          read visible text (ScreenText)  <-- on demand only
                                                    |
                     LocalRules ("افتح يوتيوب")  --> one action, done, no network
                                                    |
                     otherwise: Backend (our Worker) --> one action
                                (may look one thing up first, and log it)
                                                    |
                     SafetyPolicy: blocked app? money/send/delete? --> confirm dialog
                                                    |
                             execute the action (tap / type / scroll / back / open)
                                                    |
                             log it locally, repeat up to 8 steps
                                                    |
                                    foreground notification off
```

Files worth reading first:

| File | What it does |
| --- | --- |
| `AgentService.java` | the loop, the notification, the approval wait |
| `SafetyPolicy.java` | the blocklist and the approval rules |
| `ScreenText.java` | how the screen becomes text (and how it is capped) |
| `ActionParser.java` | the ten actions the model is allowed to ask for |
| `backend/worker.js` | the only place a key exists |
