# 🎸 Guitaringo

**Build a daily guitar habit.** Guitaringo is a free, open-source Android app that turns
beginner guitar practice into short daily sessions with streaks, XP and a skill path,
and uses your phone's microphone to check that you actually played the chord.

> 🚧 **Status: beta, not released yet.** All three beginner grades, the tuner, chord check,
> note following, metronome, strum-along scoring and play-along songs work. The audio features
> have so far only been tested with synthetic sound, not a real guitar. See [PLAN.md](PLAN.md)
> for the roadmap.

## Features
- 🎸 Pip, a friendly guitar-pick mascot, and a warm, playful look (light and dark)
- 🔥 Daily goals, streaks, streak freezes, XP, levels and achievements
- ⏭️ Already play a bit? Start further along, or take a quick check to jump ahead
- 🗺️ A skill path through three beginner grades (66 short lessons): chords up to
  F and Bm, the pentatonic scale, power chords, the blues, fingerstyle, keys and more, with an
  exam at the end of each grade
- 🎤 On-device microphone features: a tuner, a chord check that says which string or finger
  to fix, scales and riffs shown as tab that follow you note by note, a strum counter for
  one-minute changes, and timing feedback when strumming along
- 🥁 A metronome with accents and tap tempo
- 🎵 35 play-along songs: traditional and public-domain chord progressions with strumming
  patterns ([where they come from](SONGS.md)), plus your own chord charts
- ⏱️ One-minute chord-change drills with personal bests, and a free-practice timer
- 🧠 Mixed reviews that favour what you haven't practised lately
- 🔔 An optional daily reminder, sound effects and vibration (each can be turned off)
- 💾 Back up your progress to a file and restore it on a new phone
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
- Songs and melodies are traditional or public-domain. Play-along songs include only chord
  progressions, and a few lessons show short note-for-note melodies of traditional tunes. There
  are no lyrics or recordings.
- Microphone audio is processed **on your device only** and never uploaded. It is only stored if you turn on
  "Save chord-check recordings" in Settings (off by default), and then only on your phone.
- Guitaringo is provided **"as is", without warranty of any kind** (see [LICENSE](LICENSE)).
  It is not a substitute for a qualified teacher. Take breaks and stop if you feel pain.
  The authors are not responsible for any injury, damage or loss.

## Test builds
Every push to `main` runs the tests and publishes a test APK as a GitHub
[pre-release](https://github.com/zivpeltz/guitaringo/releases). To get them automatically on
Android, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium) with
"Include prereleases" on. Test builds can have rough edges.

## Building
Requires a full JDK 17+ (with `javac`) and the Android SDK.

```sh
./gradlew assembleDebug          # set JAVA_HOME if your default Java has no javac
adb install app/build/outputs/apk/debug/app-debug.apk
```

Fonts: [Fredoka](https://fonts.google.com/specimen/Fredoka) and
[Nunito](https://fonts.google.com/specimen/Nunito), both under the SIL Open Font License 1.1
(texts in `app/src/main/assets/licenses`).

## Contributing
Lessons will be plain JSON files, so you can contribute content without writing Kotlin.
Guidelines will follow once the app skeleton exists.

## License
[MIT](LICENSE) © 2026 Ziv Peltz
