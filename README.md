# 🎸 Guitaringo

**Build a daily guitar habit.** Guitaringo is a free, open-source Android app that turns
beginner guitar practice into short daily sessions with streaks, XP and a skill path,
and uses your phone's microphone to check that you actually played the chord.

> 🚧 **Status: early development.** The app skeleton builds, but there are no lessons yet. See [PLAN.md](PLAN.md) for the design and roadmap.

## Planned features
- 🔥 Daily goals, streaks and streak freezes
- 🗺️ A skill path from your first chord to barre chords, in a proven beginner order
- 🎤 Mic-based chord checking, tuner and strumming-timing feedback (all on-device)
- ⏱️ One-minute chord-change drills with personal bests
- 🧠 Spaced repetition so old chords stay fresh
- 📴 Works offline, with no ads, no accounts and no tracking

## Disclaimer

**Guitaringo is an independent hobby project. It is not affiliated with, endorsed by,
sponsored by, or connected to JustinGuitar, Justin Sandercoe, Musopia, Duolingo, or any
other company or person mentioned here.** All trademarks belong to their owners and are
mentioned only for reference.

- The lesson order is loosely modelled on common free beginner curricula, including the
  free [JustinGuitar Beginner Course](https://justinguitar.com/begin). Guitaringo does
  **not** contain, copy or redistribute any of their videos, text, images or other content.
  All explanations and diagrams in this app are original. Optional links to external free
  lessons open the original website. Please support the original creators.
- Song exercises use chord progressions only. No lyrics or tabs are included.
- Microphone audio is processed **on your device only** and never uploaded. It is only stored if you turn on
  "Save chord-check recordings" in Settings (off by default), and then only on your phone.
- Guitaringo is provided **"as is", without warranty of any kind** (see [LICENSE](LICENSE)).
  It is not a substitute for a qualified teacher. Take breaks and stop if you feel pain.
  The authors are not responsible for any injury, damage or loss.

## Building
Requires a full JDK 17+ (with `javac`) and the Android SDK.

```sh
./gradlew assembleDebug          # set JAVA_HOME if your default Java has no javac
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Contributing
Lessons will be plain JSON files, so you can contribute content without writing Kotlin.
Guidelines will follow once the app skeleton exists.

## License
[MIT](LICENSE) © 2026 Ziv Peltz
