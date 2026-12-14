# 🎸 Guitaringo

**Build a daily guitar habit.** Guitaringo is a free, open-source Android app that turns
beginner guitar practice into short daily sessions with streaks, XP and a skill path,
and uses your phone's microphone to check that you actually played the chord.

> 🚧 **Status: beta, not released yet.** The Grade 1 path, tuner, chord check, metronome,
> strum-along scoring and play-along songs work. The audio features have so far only been
> tested with synthetic sound, not a real guitar. See [PLAN.md](PLAN.md) for the roadmap.

## Features
- 🔥 Daily goals, streaks, streak freezes, XP, levels and achievements
- 🗺️ A skill path through the eight essential beginner chords, with short lessons and quizzes
- 🎤 On-device microphone features: a tuner, a chord check that says which string or finger
  to fix, a strum counter for one-minute changes, and timing feedback when strumming along
- 🥁 A metronome with accents and tap tempo
- 🎵 Play-along songs: traditional and public-domain chord progressions with a scrolling chart
- ⏱️ One-minute chord-change drills with personal bests, and a free-practice timer
- 🧠 Mixed reviews that favour what you haven't practised lately
- 🔔 An optional daily reminder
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
- Songs are traditional or public-domain, and only their chord progressions are included:
  no lyrics, tabs or recordings.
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
