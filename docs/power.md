# Battery: what is true by construction, and how to measure it

## Rules and how each one is enforced

1. **No always-on listening.** There is no wake word and no background microphone. Voice
   input is a normal speech-recognition dialog that opens only when he taps "اتكلم" or the
   quick-settings tile.
2. **No timers, no polling, no scheduled work.** The app has no `Handler`, no
   `AlarmManager`, no `JobScheduler`, no `WorkManager`, no `SyncAdapter` and no
   `BroadcastReceiver`. You can check with `grep -rn "Handler\|AlarmManager\|JobScheduler\|WorkManager" app/src`.
3. **Events only during a task.** `eventTypes = 0` when idle; `WINDOW_STATE_CHANGED |
   WINDOW_CONTENT_CHANGED` from the moment a task starts until the moment it ends, because a
   stale node cache is a correctness bug. Idle cost stays zero.
4. **Foreground notification only during a task.** It is created in `startTask()` and
   removed in `finishTask()`. The service returns `START_NOT_STICKY`, so Android will not
   restart it after a kill.
5. **Text-only, and Wi-Fi only if he wants.** `text_only` is always true on the wire;
   "اتصل بالخادم على الواي فاي بس" stops the model call on mobile data.
6. **A task cannot run away.** 8 steps maximum and a 90 second cap of the app's own work -
   time he spends deciding on a confirmation does not count against it (`TaskClock`). He can
   also stop it instantly from the notification or the "قف" button.
7. **The only timer in the app** is the 30 second confirmation window, and it exists only while
   a confirmation is on screen.
8. **Self-measurement.** Each task records the CPU milliseconds the app used (from
   `/proc/self/stat`) and shows them in the result line and in the log.

## What the CPU line means

The line after a task ("Processor time for that task: N ms") is that task's CPU only, from
`/proc/self/stat`. It is not idle cost. Idle cost is zero by construction: no timers, no jobs,
no receivers, no event subscription. `BackgroundWorkTest` enforces the first three and the
event rule as a build-time test.

## Measuring it on his phone

```bash
# CPU and wakeups for this app only
adb shell dumpsys batterystats eg.mosaed.agent | head -60

# confirm nothing is scheduled
adb shell dumpsys alarm | grep -i mosaed        # expect: nothing
adb shell dumpsys jobscheduler | grep -i mosaed # expect: nothing

# the accessibility service, and that it holds no events
adb shell dumpsys accessibility | grep -A3 mosaed
```

Expectation, stated honestly: idle cost is the accessibility service being *bound* (a few
MB of memory, no CPU). There is no way to fully unbind an accessibility service per task on
Android 12 - `disableSelf()` exists but it forces him to re-enable it in Settings every
time, which is worse. What this app removes is every *reason* to wake up.
