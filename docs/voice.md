# Arabic voice on an Android 12 Go phone

## The three paths, in order

1. **The system speech dialog** (`RecognizerIntent`). Another app listens and hands back text.
   The app itself never opens the microphone, so it needs no microphone permission and costs
   nothing between uses. This is the path to hope for.
2. **In-app listening** (`SpeechRecognizer`). Used only when there is no dialog but a
   recognition service exists. One utterance, then the recogniser is destroyed. Needs
   `RECORD_AUDIO`, which is requested at that moment only.
3. **Typing.** If neither exists, the app says so in Arabic and puts the cursor in the text
   box. It never just fails.

`VoicePlan.decide(systemDialog, inApp)` picks the path and `VoicePlanTest` covers all four
combinations, so the degradation is pinned by a test rather than by hope.

## The battery rules, kept

* No wake word, no always-on microphone, no background listening.
* The microphone opens only from his tap (app button, home shortcut, or quick-settings tile)
  and closes on the first result, on any error, or when the screen is left (`onPause`).
* The recogniser is destroyed immediately after use, not kept warm.
* While the microphone is open, a black banner says "بسمعك… اتكلم مرة واحدة" and a red
  "إيقاف السماع" button is on screen, so the state is never invisible.

## What is proven and what is not

Proven here, without a phone: the build compiles, 44 unit tests pass, the manifest asks for
`RECORD_AUDIO` and declares visibility of `RecognitionService` and `RECOGNIZE_SPEECH`, and the
three-path decision logic is tested.

Not proven here: which path his Realme C30s actually has. Android Go phones often ship without
the Google app, and `SpeechRecognizer` needs a recognition service - usually Google's. So on his
phone the likely outcomes are the system dialog if the Google app is present, and **typing** if
it is not. Arabic accuracy, if it does listen, is unknown until he tries it.

## If typing turns out to be the only path

Two honest options, neither built yet:

1. **Record and transcribe on our Worker.** Send the audio to the Worker, have the model
   transcribe the Arabic, return the text. Works on any phone. The cost: his voice leaves the
   phone, which breaks the "text only, nothing but text" posture and would need its own switch
   and its own warning.
2. **A small offline Arabic model inside the APK.** Nothing leaves the phone, but the smallest
   general Arabic model in Vosk's list is 318 MB, which is not realistic on a 3 GB Go device,
   and accuracy would be modest. This is not a viable default.

That is a decision for him, not a default.
