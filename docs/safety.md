# How the safety actually works (v0.2)

The model is not trusted. Every action, wherever it came from, passes the same gate.

```
model or local rules -> Gate.execute()
                          read screen -> Policy verdict
                             ALLOW   -> do it
                             CONFIRM -> overlay on top of the target app -> re-read the screen
                                        -> refuse if the target changed -> do it
                             BLOCK   -> nothing happens, and it says why
```

## The parts, and where they live

| Part | File | What it does |
| --- | --- | --- |
| One gate | `Gate.java` | The only file in the app that calls `performAction` or opens another app. A unit test fails the build if either appears anywhere else. |
| One verdict | `Policy.java` | ALLOW / CONFIRM / BLOCK. Pure Java, unit-tested. |
| Per-task allowlist | `Scope.java` | Taken from his words alone: which action types, which apps, and the exact text he is allowed to type. Anything outside it needs a tap. |
| Hard blocklist | `SafetyPolicy.java` | Banks and payment apps: refused outright, no approval offered. His own package is refused too, so the app can never read its own screen (which holds the app token). |
| Second tier | `SafetyPolicy.isSensitivePackage` | Play Store, installers, permission controller, Settings: allowed, but every single step needs his tap. |
| Confirmation | `OverlayConfirm.java` | Drawn over the target app with `TYPE_ACCESSIBILITY_OVERLAY`, touch only, ignores touches passing through another window, denies itself after 30 seconds. |
| Stale target | `Gate.execute` | After he approves, the screen is read again. If the hash or the label of the button changed, the action is refused and logged as `stale`. |
| Passwords | `ScreenModel`, `Policy` | A password field is never sent (shown as `••••`) and typing into one is blocked. |
| One-time codes | `TextNorm` | 4-8 digit runs on a line about a code become `####`, Arabic-Indic digits included (`٤٨٣٩٢٠`). A code sitting alone in its own node is caught too. |
| Binding | `ScreenModel`, `ActionParser` | Every answer carries `seq`, `screen_hash` and the node `label`. The phone executes only if all three still match the screen in front of him. |
| No-effect detection | `Gate.changed` | `performAction` returning true is not proof. The screen must actually change within 2.5s, otherwise the step is logged `no_effect` and the same step twice stops the task. |
| Budget | `TaskClock`, `ScreenBudget` | 8 steps, 90 seconds of our own work (his confirmation time does not count), 60 nodes and 3500 characters per screen. |
| Log | `ActionLog` | Every step, with the scope, the verdict and the result, on the phone only. |

## What it still cannot do

* It cannot guarantee a correct choice of button: an unlabelled or misleadingly labelled
  control can still be tapped if it is inside the scope. That is why unknown buttons and
  money/send/delete words always ask.
* It cannot read apps that block accessibility, and it says so instead of guessing.
* The allowlist comes from his words, so a vague command ("اعمل اللي محتاج") produces a wide
  scope. It is still bounded by the blocklist, the sensitive tier and the confirmation rules.
