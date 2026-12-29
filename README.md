# مساعد · Mosaed

تطبيق أندرويد بيفهم أوامر مصرية وينفذها على التليفون نفسه: يفتح تطبيق، يدوس على زرار،
يكتب، ينزل في الشاشة. الكود كله هنا، مفتوح، ومفيش أي مفتاح جواه.

An Android assistant that carries out Egyptian-Arabic commands on the phone itself: open an
app, tap a labelled button, type, scroll. The whole thing is here, in the open, with no key
inside it.

**الحالة / Status:** v0.3.0 - the loop works for local commands with no network
("افتح يوتيوب", "اضغط بحث", "اكتب ..."), and for anything else through our own backend.

---

## Three things, and nothing invented

Mosaed does exactly three things:

1. **Open an installed app** - "open YouTube", "افتح جوجل".
2. **Open a website** - "open youtube.com", "افتح موقع google.com".
3. **Search inside an app for a named thing** - "open channel MrBeast", "افتح قناة محمد صلاح",
   "شغل أغنية كذا". That is a model task: it opens the app and searches for what he named.

Anything else says so plainly. A command that names a channel, a video or a song is never
treated as an app lookup, so "no app by that name" can no longer happen for those.

The interface is English first; the switch at the top turns it into Arabic, and the choice is
remembered.

## What the number on the screen means

After a task the app shows one line: "Processor time for that task: N ms". That is the CPU
time this app used **during that task only**, measured from the phone's own counters. It is not
idle drain and it is not a background cost: when no task is running there is no timer, no
scheduled job, no receiver and no accessibility event subscription, so the idle figure is zero.
A unit test (`BackgroundWorkTest`) fails the build if anything periodic is ever added. The full
per-step detail, including the CPU of every task, is in the log.

---

## خطوات التجربة على التليفون - خمس خطوات

امشي عليهم بالترتيب، وبعد كل خطوة قوللي حصل إيه بالظبط.

**١) ثبّت التطبيق**
نزّل `mosaed-v0.2.1-debug.apk` من صفحة Releases، واضغط عليه، ولو ظهر تحذير «مصدر غير معروف»
اختار «تثبيت» (التطبيق مش على Play، وده مقصود - شوف تحت).
- **المفروض تشوف:** أيقونة خضراء اسمها «مساعد» على الشاشة.
- **لو ما ظهرتش:** ابعتلي نص الرسالة اللي ظهرت، أو سكرين.

**٢) شغّل إذن خدمة الوصول**
افتح «مساعد» → اضغط «تشغيل إذن خدمة الوصول» → في القايمة اللي هتفتح دوّر على «مساعد» →
شغّله → وافق على التحذير → ارجع للتطبيق.
- **المفروض تشوف:** كلمة «جاهز» فوق في التطبيق.
- **لو ملقيتش «مساعد» في القايمة:** ابعتلي سكرين لشاشة إمكانية الوصول.

**٣) أول أمر، بدون إنترنت**
اكتب في الخانة: `افتح يوتيوب` واضغط «نفّذ».
- **المفروض تشوف:** يوتيوب بيفتح، وإشعار «مساعد شغال» يظهر ثانية ويختفي، وفي التطبيق مكتوب
  «فتحت يوتيوب».
- **لو ظهر أي خطأ:** ابعتهولي زي ما هو بكلماته.

**٤) أمر تاني على الشاشة اللي قدامك**
ارجع للتطبيق واكتب `انزل` واضغط نفّذ، وبعدها جرّب `اضغط على <اسم زرار شايفه>`.
- **المفروض تشوف:** الشاشة بتنزل، أو الزرار بيتدوس.
- **لو قال «مش لاقي»:** ده طبيعي لو الاسم مش مكتوب بالظبط على الزرار - ابعتلي اسم الزرار زي ما هو مكتوب.

**٥) الصوت**
اضغط «اتكلم» وقول `افتح يوتيوب`.
- **المفروض تشوف:** برنامج الصوت بتاع التليفون بيفتح، أو - لو مش موجود - التطبيق يقولك اكتب
  الأمر بدل ما يفشل.
- **لو حصل حاجة تانية:** ابعتلي اللي ظهر.

**حاجة واحدة لسه ناقصة:** الأوامر اللي محتاجة «فهم» (زي «دوّر على فيديو عن القطط») محتاجة
مفتاح الموديل على الخادم، وده لسه مستني موافقتك في الصباح. الأوامر الخمسة اللي فوق كلها شغالة
من غيره.

---

## بالعربي

### بيعمل إيه دلوقتي

* **أوامر محلية بدون إنترنت:** `افتح <تطبيق>` · `اضغط <نص>` · `اكتب <نص>` · `انزل` · `اطلع` ·
  `ارجع` · `الرئيسية` · `بطل`. دي بتتنفذ على التليفون من غير أي اتصال.
* **أي أمر تاني** بيروح لخادمنا (Worker صغير إحنا كاتبينه في `backend/`)، والخادم هو الوحيد
  اللي شايل مفتاح الموديل. بيرجع خطوة واحدة، التطبيق ينفذها، وبعدها يبعت الشاشة الجديدة
  وياخد الخطوة اللي بعدها. أقصى عدد خطوات 8.
* **بحث قبل ما يتصرف:** لو الأمر محتاج معلومة مش على الشاشة (سعر، موعد، نتيجة، معنى)،
  الخادم بيعمل بحث واحد بس، يقرا أهم النتائج، وبعدها ينفذ. البحث بيظهر في السجل بسؤاله
  ومصدره. مفيش بحث في الخلفية، وواحد لكل مهمة. التفاصيل في `docs/research.md`.
* **إدخال بالصوت:** زرار «اتكلم» بيفتح محرك الكلام العربي في التليفون (`ar-EG`)، وبعدها
  بينفذ اللي اتقال.

### مش بيعمل إيه

*دي نفس الكلام المكتوب جوه التطبيق تحت زرار «نفّذ»، عشان يبقى قدامك وقت الرفض.*


* **مش بيصوّر الشاشة.** مفيش كود لتصوير الشاشة ولا صور خالص في التطبيق. بيبعت نص بس.
* **مش بيشتغل جوه تطبيقات البنوك والدفع.** فيه قايمة محظورة بالكود، ولما التطبيق الحالي
  يكون واحد منها المهمة بتقف وبتقول كده.
* **مش بيشتغل في التطبيقات اللي بتمنع قراءة الشاشة** (ألعاب كثيرة، بعض تطبيقات البنوك،
  وأي تطبيق بيستخدم `FLAG_SECURE`). في الحالة دي بيقول «مش لاقي» ومش بيخمّن.
* **كلمات السر والأكواد:** لو الشاشة فيها خانة كلمة سر، التطبيق بيوقف ومش بيبعت الشاشة خالص.
  وأي كود تحقق (4-8 أرقام جنب كلمة «كود» أو «OTP») بيتبدل بـ`####` قبل ما يتبعت.
* **تطبيقات المتجر والإعدادات:** مش محظورة، بس كل خطوة جواها محتاجة موافقتك.
* **الوقوف:** في زرار «إيقاف» في الإشعار وزرار «قف» في التطبيق. وأي مهمة بتقف لوحدها بعد 8 خطوات أو 90 ثانية.
* **بوابة واحدة:** كل خطوة - من الموديل أو من الأمر المحلي - بتعدي على نفس الفحص: مسموح،
  محتاج تأكيد، أو ممنوع. والتأكيد بيظهر فوق التطبيق نفسه، ولمس بس، وبيسقط لوحده بعد 30 ثانية.
* **نطاق لكل مهمة:** المسموح بيتحدد من كلامك إنت، والباقي بيطلب موافقتك.
* **مش بديل عن إنك تراجع.** لو الموديل اختار خطوة غلط شكلها عادي (نتيجة بحث غلط مثلًا)،
  التطبيق مش هيعرف. عشان كده فيه سجل بكل خطوة، وفيه تأكيد قبل أي دفع أو إرسال أو حذف.

### الأذونات - كل واحد ليه إيه

| الإذن | ليه |
| --- | --- |
| **خدمة الوصول (Accessibility)** | هي الحاجة الوحيدة اللي بتخلي التطبيق يقدر يقرا نص الشاشة ويدوس زرار. من غيرها التطبيق مش بيعمل حاجة. **وقت المهمة بس** - الخدمة مضبوطة إنها تستقبل صفر أحداث من النظام، فمفيش حاجة بتصحّيها. |
| **الإنترنت** | عشان يبعت الأمر ونص الشاشة لخادمنا وياخد الخطوة الجاية. |
| **حالة الشبكة** | عشان خيار «الواي فاي بس» يشتغل. |
| **خدمة في المقدمة (Foreground service)** | إشعار واحد بيظهر وقت المهمة بس، وبيتشال أول ما تخلص. |
| **QUERY_ALL_PACKAGES** | عشان يلاقي التطبيق باسمه («افتح يوتيوب»). مش بيقرا أي بيانات من التطبيقات. |

مفيش إذن كاميرا، ولا ميكروفون دائم، ولا إذن كتابة على التخزين، ولا حساب.

### التركيب

1. نزّل الـ APK من صفحة Releases في الريبو ده.
2. ثبّته (هيطلب منك تسمح بالتركيب من مصدر غير معروف - التطبيق مش على Play، شوف تحت).
3. افتح «مساعد» → اضغط «تشغيل إذن خدمة الوصول» → دوّر على «مساعد» في القايمة → شغّله.
4. اكتب `افتح يوتيوب` واضغط نفّذ. المفروض يفتح يوتيوب من غير إنترنت ومن غير مفتاح.

### الخادم (اختياري للأوامر المحلية، مطلوب لأي أمر تاني)

شوف `backend/README.md`. باختصار: تعمل Worker على Cloudflare (مجاني)، تحط
`GEMINI_API_KEY` و`APP_TOKEN` كأسرار، وتكتب في التطبيق عنوان الخادم ونفس `APP_TOKEN`.

### البطارية

مفيش استماع دايم، مفيش مؤقتات، مفيش مهام مجدولة، مفيش إشعارات غير وقت المهمة. التفاصيل
والقياس في `docs/power.md`.

---

## In English

### What it does now

* **Local commands, no network:** `افتح <app>` · `اضغط <text>` · `اكتب <text>` · `انزل` ·
  `اطلع` · `ارجع` · `الرئيسية` · `بطل`.
* **It looks things up instead of guessing:** when the model needs a fact that is not on the
  screen, the Worker runs one search (Wikipedia by default; Tavily or Serper if a key is set),
  reads a short digest, then answers with the real action. One lookup per task, logged with
  its sources, never in the background. See `docs/research.md`.
* **Anything else** goes to our own small Worker (`backend/`), which is the only place that
  holds the model key. It returns one action, the phone executes it, sends the new screen,
  and gets the next step. Hard cap: 8 steps.
* **Voice:** "اتكلم" uses the phone's Arabic speech dialog (`ar-EG`) when there is one, listens
  in-app for a single utterance when there is not, and falls back to typing when the phone has
  no recogniser at all. The microphone opens on a tap and closes on the first result or when he
  leaves the screen. See `docs/voice.md`.

### What it does not do

* **No screenshots.** There is no screen-capture code and no image code in the app. Text only.
* **It refuses banking and payment apps** by package name, and says so.
* **It cannot read apps that block accessibility** (many games, some banking apps,
  `FLAG_SECURE`). It says it found nothing instead of guessing.
* **It is not a guarantee.** A wrong-but-harmless step can still happen. That is why there
  is a local log of every step and a confirmation before anything pays, sends or deletes.

### Why it is not on Google Play

Google's policy does not allow an app whose main purpose is general automation of other apps
through the accessibility API. So this is sideloaded, from GitHub Releases, by him, on his
phone. That is a deliberate choice, not an oversight.

### The safety model in one line

Every action passes one gate (`Gate.java`), which asks one verdict function (`Policy.java`),
which applies the allowlist taken from his words (`Scope.java`). A unit test fails the build if
anything else in the app touches another app. Details: `docs/safety.md`.

### Build it yourself

Two ways, both in this repo:

```bash
./gradlew testDebugUnitTest   # 25 unit tests: safety rules, action parsing, screen text, HTTP contract
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

or push a tag and let `.github/workflows/build.yml` build it on GitHub's machines and attach
the APK to the Release (`git tag v0.1.0 && git push --tags`).

### Layout

```
app/src/main/java/eg/mosaed/agent/   the app
app/src/test/java/eg/mosaed/agent/   unit tests (run on a normal computer)
backend/worker.js                    the only place a model key lives
docs/                                architecture, safety, power
```

### Licence

MIT. Read it, change it, keep the notice.
