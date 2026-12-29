# What the safety rails actually do

All of this is code in the app, not a promise in a README.

| Rail | Where | What it does |
| --- | --- | --- |
| Package blocklist | `SafetyPolicy.isBlockedPackage` | Before any step, the current app's package is checked. If it matches a bank or payment app, the task stops and says so. Matching is by exact name and by fragments (`bank`, `pay`, `wallet`, `cash`, `fawry`, `instapay`, `mada`, `visa`, `mastercard`, ...), so a new bank app is caught by its name. |
| Approval before money / sending / deleting | `SafetyPolicy.confirmationNeeded` | If the command he said, the step's target, or the element about to be tapped contains money/send/delete words, a full-screen confirm dialog appears. Nothing runs until he taps أوافق. The dialog times out after 60 seconds and counts as "no". |
| Text only, no pictures | `ScreenText`, `ScreenReader` | The app has no screenshot, no MediaProjection, no bitmap and no image code at all. It sends text and flags only. |
| One action per step | `ActionParser`, `Action` | Only ten action types exist. Anything else the model returns becomes a refusal. |
| Log he can read | `ActionLog`, `LogActivity` | Every step is appended locally with time, source (local/model), type, target, result and CPU ms. Never uploaded. Long-press in the log clears it. |
| No key on the phone | `Backend`, `backend/worker.js` | The phone posts to our Worker; the key is a Worker secret. |

What it does not do:

* It cannot stop a step the model got wrong but that looks harmless (tapping the wrong
  search result, for example). It is a careful assistant, not a guarantee.
* It cannot read apps that refuse accessibility (many games, some banking apps, some
  apps with `FLAG_SECURE`). It will say it found nothing rather than guess.
* The keyword gate is a filter, not understanding. An unusual phrasing of a payment can
  slip past the words list; the package blocklist is the harder wall behind it.
