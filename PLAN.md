# Guitaringo — gamified guitar practice app (Android)

> **Guitaringo** is an independent, open-source project. It is **not affiliated with, endorsed
> by, or sponsored by JustinGuitar / Justin Sandercoe or Duolingo**. See README.md → Disclaimer.
> This file is the full plan. When resuming,
> tell Claude: *"Read PLAN.md and start Phase N."* Progress is tracked in the checklist at the bottom.

## 1. Goal

A public, open-source Android app that keeps learners motivated to learn guitar by wrapping a structured
beginner curriculum (modelled on the *order and skills* of the free JustinGuitar Beginner
Course) in Duolingo-style mechanics: daily streaks, XP, short sessions, a skill path,
and — the killer feature — **the phone listens through the mic and checks if I actually
played the chord/note right.**

Non-goals (for v1): accounts/cloud sync, social leaderboards, iOS, monetisation.
Distribution: GitHub releases (APK) first; F-Droid / Play Store later (Phase 9).

## 2. Content & legal approach (decided)

- **Do not copy** Justin's videos, text, diagrams or branding into the app. His content is
  free to watch, not free to redistribute.
- **Do** use the same *curriculum order* (chords, skills, practice routines — facts about
  guitar aren't copyrightable) and write our own short explanations.
- Each lesson has an optional **"Watch Justin's lesson"** button that deep-links to the
  matching lesson on justinguitar.com / YouTube. Watching = the "learn" step; the app = the
  "practice + prove it" step. This keeps the app useful *alongside* the course I'm already doing.
- Chord diagrams are rendered by our own code from fingering data (no copied images).

### 2.1 Public-project rules (because the repo is public)
- Never use "JustinGuitar", "Justin", "Duolingo" or their logos/colours in the app name,
  icon, store listing or screenshots. Mentions only as plain-text references with the
  disclaimer ("independent; not affiliated").
- In-app **About / Disclaimer screen** (same text as README) + one-time notice on first launch.
- "Watch the lesson" links are optional and configurable; ship a setting to hide them. Link
  text: "Watch a free video lesson (external site)", not branded.
- Curriculum JSON contains only our own words, chord fingerings and external URLs — no
  scraped text, images or video.
- No copyrighted song lyrics/tabs; songs use chord progressions only (+ title/artist as
  reference) or public-domain/original songs.
- Licence: **MIT** for code; curriculum JSON also MIT (our own text).
- Privacy: mic audio is processed on-device only, never stored or uploaded (debug WAV
  recording is opt-in and local). No analytics, no ads, no network except opening links.
  Add a short PRIVACY.md before any store release.

## 3. Curriculum (Beginner Grade 1 → 3)

JustinGuitar's Beginner Course = 3 grades, ~23 modules, ~200 lessons. Grade 1 = the
8 essential open chords + basic 8th-note strumming. Grade 1 "pass" bar: play the 8 chords
from memory in any order, and ~30 clean changes/minute between any pair.
Module titles confirmed via search results (2026-12-11; justinguitar.com and its forum block
automated fetches): M1 A & D chords + first song · M2 Rhythm & chord changes + first riff (E) ·
M3 Capo, minor chords & up strums (Em, Am) · M4 Metronome, stretches & a strum pattern (Dm) ·
M5 Basic theory & strumming (C) · M6 **unverified**, assumed G · M7 Air changes, dynamics &
consolidation. Grade 1 is built as units g1u0–g1u7 in `assets/curriculum/grade1.json`:

| Unit | Skills | Practice types |
|---|---|---|
| 0. Getting started | Parts of guitar, string names, chord diagrams, tuning, posture | Quizzes, tuning timer |
| 1. D and A (M1) | D, A; D↔A changes; first down strums | Learn, quizzes, 1-min changes |
| 2. E and rhythm (M2) | E; counting; A/D/E changes | Changes, A–D–E progression |
| 3. Minor chords (M3) | Em, Am; up strums; capo | Changes, down-up practice |
| 4. Dm and metronome (M4) | Dm; metronome; D DU UDU pattern; finger stretches | Pattern practice, changes |
| 5. C and theory (M5) | C; musical alphabet; major vs minor | Theory quizzes, changes |
| 6. The G chord (M6?) | G; 8-chord review | Changes, review quiz |
| 7. Consolidation (M7) | Air changes, dynamics, Grade 1 check | Practice, final quiz |
| 7–12. Grade 2 | Fmaj7, Cadd9, power chords, Am/Em pentatonic intro, 16th strumming, Asus/Dsus | Note detection for riffs |
| 13–18. Grade 3 | F barre, Bm barre, 12-bar blues, fingerstyle intro, more strum patterns | Barre chord check, blues shuffle |

Content lives in JSON (`assets/curriculum/*.json`) so new lessons need no code changes.

## 4. Core features

### 4.1 Motivation loop (the Duolingo part)
- **Daily goal** (5/10/15/20 min of practice) → completing it extends the **streak** 🔥.
- **Streak freeze** (earned every 7-day streak, max 2 banked).
- **XP** per exercise; level badge; weekly XP chart.
- **Skill path**: units as nodes on a vertical path; locked until previous unit passed.
- **Crowns / mastery** per unit (1–3): re-practice old units to keep them "fresh"; units decay
  if not practiced for N days (spaced repetition — keeps old chords alive).
- **Daily reminder notification** at chosen time + "streak in danger" reminder at 8pm.
- **Achievements**: first chord, 7/30/100-day streak, 30 changes/min, Grade 1 passed, etc.
- **Practice log**: total minutes, chord-change records per pair (personal bests).

### 4.2 Exercise types
1. **Learn card** — chord diagram + our explanation + "watch Justin" link.
2. **Chord check (mic)** — "Play D". App listens, shows ✅/❌ + which strings sound wrong-ish.
3. **One-minute changes** — classic JustinGuitar drill: alternate two chords for 60 s; app
   counts changes via mic (onset + chord match) or manual tap fallback. Stores PB.
4. **Strum along** — metronome + scrolling strum pattern; mic onset detection scores timing.
5. **Diagram quiz** — "Which chord is this?" / "Tap the fingers for G" (no guitar needed —
   good for commute review).
6. **Ear quiz** — major vs minor, same vs different chord (pre-recorded/synthesized audio).
7. **Song practice** — chord progression scroll at adjustable BPM (we write progressions;
   no copyrighted lyrics), link to song lesson.
8. **Tuner** — always accessible tool.

### 4.3 Session format
Lesson = 5–10 exercises, ~5 min. Mistakes cost a heart? → **No hearts** (punishing on a
physical instrument); instead failed items get re-queued at the end of the lesson.

## 5. Tech stack (decided)

- **Kotlin + Jetpack Compose** (Material 3), single-activity, Navigation-Compose.
- **Room** (SQLite) for progress/streaks/logs; **DataStore** for settings.
- **Manual DI** (`AppContainer` in the Application class) — chose this over Hilt in Phase 1 to
  keep the AGP 9 build simple; revisit only if wiring gets painful. **WorkManager** + **AlarmManager** for reminders/notifications.
- **Audio**: `AudioRecord` (44.1 kHz mono PCM16), processing on a background coroutine.
  - Pitch (tuner, single notes): **YIN or MPM** implemented ourselves (~150 lines) — avoids
    TarsosDSP's GPL. TarsosDSP is a fine reference implementation.
  - Chords: **FFT → chromagram (12 pitch classes) → cosine match vs chord templates**
    (template = expected pitch classes, weighted by harmonics). Only need to distinguish
    the chord *asked for* from "wrong", which is far easier than open-ended recognition.
    Reference: CrystalBall (Kotlin, FFT+chromagram+templates, no NDK).
  - Onsets (strum timing / counting changes): spectral-flux onset detector.
  - Fallback/upgrade path: a small TFLite model trained on recorded chords if templates
    prove too noisy.
- **Min SDK 26**, target 36, compileSdk 37.2 (AndroidX libs require ≥37.1). AGP 9.5.3 (built-in
  Kotlin 2.5.0), Gradle 9.9.4, KSP 2.3.15. Versions in `gradle/libs.versions.toml`. Build with Gradle Kotlin DSL + version catalog.
- Build/test from CLI: `./gradlew assembleDebug`, install via `adb install` on my phone.

### Package layout
```
app/src/main/java/.../
  data/        Room entities, DAOs, CurriculumRepository (JSON loader), ProgressRepository
  domain/      StreakCalculator, XpRules, MasteryDecay, LessonEngine (queue, re-queue)
  audio/       MicRecorder, Fft, Chromagram, ChordMatcher, PitchDetector(YIN), OnsetDetector
  ui/          path/, lesson/, exercises/*, tuner/, stats/, settings/, components/ChordDiagram
  notify/      ReminderWorker, StreakDangerReceiver
assets/curriculum/  units.json, chords.json (fingerings + pitch classes), lessons/*.json
```

### Data model (Room)
- `UnitProgress(unitId, crowns, lastPracticedAt, unlocked)`
- `ExerciseResult(id, exerciseId, timestamp, success, score, durationSec)`
- `DailyActivity(date, practiceSeconds, xp, goalMet)` → streak derived from consecutive goalMet days (+ freezes)
- `ChangeRecord(chordA, chordB, bestPerMinute, date)`
- `Achievement(id, unlockedAt)`
- `StreakState(freezesBanked, …)`

## 6. Phases (each ≈ one work session)

**Phase 1 — Skeleton**: Gradle project, Compose, Hilt, Room, navigation, theme, bottom nav
(Path / Practice / Tuner / Stats). Builds and runs on phone.

**Phase 2 — Curriculum data** ✅: `chords.json` (24 chords, Grade 1–3), Grade 1 lessons
(8 units, 24 lessons), `ChordDiagram` composable, exercise types info / learn_chord / choice /
identify_chord / find_diagram / practice (timer) / changes (manual count, saves personal
best). Lesson engine re-queues misses, finish screen shows XP. Path tab lists units with
checkmarks; Chords tab is a chord library. Unit tests validate all lesson JSON and check
every fingering's notes. Nothing is locked yet (Phase 3).

**Phase 3 — Gamification** ✅: daily goal (minutes) + streak with freezes (replayed from
history, no stored state), XP levels, Today card on the Path, units/lessons unlock in order (or
unlock a unit by hand), crowns per unit, "getting rusty" review prompt after 10 days, mixed
review (spaced repetition weighted by staleness), practice timer for free practice, changes drill
for any chord pair, Progress tab (streak, level, 7-day chart, records, achievements), Settings,
first-launch welcome screen with disclaimer, daily reminder notification (AlarmManager, rescheduled
on boot). Verified on the emulator, including the reminder firing.

**Phase 4 — Audio I: tuner + pitch** ✅: `MicInput` (AudioRecord, UNPROCESSED/VOICE_RECOGNITION
source), YIN pitch detector (no TarsosDSP), smoothing tracker, Tuner tab (note, cents gauge,
tighten/loosen advice, strings ticked off once held in tune) and the same tuner inside the tuning
lesson (`"tool": "tuner"` on a practice step). Debug builds accept
`--es synthetic_audio "110,146.83"` on `am start` to replace the mic with test tones, which is how
the emulator checks were done. Unit tests: every open string detected within 2 cents. Not yet
checked with a real guitar. Also fixed the six issues found in Phase 3.

**Phase 5 — Audio II: chord check** ✅: radix-2 FFT, chroma from interpolated spectral peaks,
templates built from each chord's real voicing plus string harmonics, `StrumListener` (adaptive
noise floor instead of a calibration screen, onset by loudness jump, chroma averaged over the
ringing part). `chord_check` steps after every new chord and in the Grade 1 check; one per review.
Fails a strum if a chord tone is missing; hints name the string and finger ("don't strum the low E
string", "check finger 2 on the high E string"). "I played it right" override after two tries.
Opt-in "Save chord-check recordings" writes 3 s WAV clips to the app's external files folder for
tuning. Tests: all 24 chords recognised over 4 randomised synthetic strums each, every wrong pair of
the 8 essentials rejected. Real-guitar accuracy still unknown. Also fixed the three Phase 4 issues.

**Phase 6 — Audio III: rhythm** ✅: `ClickTrack` renders clicks on exact samples and `Metronome`
streams it through `AudioTrack` (2.4/3.2 kHz pings). `OnsetDetector`: SuperFlux-style spectral
flux in 60–1500 Hz (reference = louder of the frames 2–3 hops back, max-filtered across bins),
adaptive threshold, a noise floor that is the quietest moment of the last 2 s, timing taken from
the start of the rise. It ignores the metronome's own clicks. `RhythmScorer` removes the phone's
constant latency (circular mean, then median) and scores beats hit within ±70 ms, plus the RMS
wobble. UI: the Tuner tab became **Tools** (tuner + metronome with tap tempo, accent, 2/3/4/6
beats per bar); `strum_along` lesson steps (four Grade 1 practice steps converted) with count-in,
scrolling bar chart and a timing score; `"tool": "metronome"` practice steps; the changes drill
counts strums with the mic and pre-fills the count; **Play along** in the Practice tab with six
traditional or public-domain songs (chords only) that log practice time. Tests: strums found at
70–120 BPM, over ringing chords, with clicks mixed in, none in silence or noise; latency removed;
misses, extras and wobble scored. Emulator: 100% / ±3 ms on synthetic strums, 14 strums heard in
the changes drill. Not yet checked with a real guitar.

**Phase 7 — Grade 2 & 3 content + polish** ✅: `grade2.json` and `grade3.json` (7 units and
21 lessons each, original text in the course's topic order: pick grip, A minor pentatonic, eighth
notes, Fmaj7 → small F → full F, alternate picking, G/Cadd9, improvising, sus chords, fingerstyle,
songwriting, power chords and palm muting, A7/D7/E7 and the 12-bar blues, shuffle; practice
planning, a finger workout, note names, tab, a traditional melody, moving shapes, finger strumming,
picking patterns, triads, B7 and the blues in E, hammer-ons and pull-offs, chords in keys, vibrato,
G7/C7, Bm). Four new chords (D5, G5, C5, a small F). New `play_notes` step: notes as
`"string-fret"`, drawn as tab with the current note highlighted, followed by `NoteFollower`
(±half a semitone, two readings to confirm, octave slips accepted) on the tuner's YIN pipeline,
with an "I played it" button. **Exams**: `"exam": true` lessons (Grade 1 check plus one per new
grade) pass only with ≤ 2 mistakes; failing keeps the XP but not the completion; 🏆 on the path.
Achievements: Grade 2 / Grade 3 graduate, Encore (a whole song), On the beat (≥ 90 %); strum-along
and song scores are saved for them. Songs give +10 XP for finishing. Confetti on good finishes
(skipped when animations are off), synthesized sound effects and haptics on answers (each with a
Settings switch), animated lesson progress bar, single-colour themed icon layer, and backup:
**Save to file / Restore** in Settings (whole database plus settings as JSON through the system file
picker, with a confirmation that summarises the backup). Phase 6 fixes: a `retain` helper keeps the
play-along, chord check, note listener, strum counter and metronome alive through rotation and
light/dark switches (timers use `rememberSaveable`); finishing a song is worth XP; the strum-along
tip says the mic hears your voice. Tests: 58 (note following on a synthesized scale, backup round
trip and bad files, every chord taught before it's used, each grade ends with an exam). Emulator:
scale followed note by note, progress kept through rotation and dark mode, song kept playing through
rotation (128/128 beats, +11 XP, both new achievements), exam failed with 3 mistakes then passed,
backup saved and restored. Found and fixed during the check: two `retain` calls on one screen shared
a key and crashed the song screen.

**Phase 8 — Make it lovely, skip ahead, more songs, real-guitar fixes**

Ziv's feedback after trying the test build: the UI looks plain and ugly, there's no way to skip
lessons you already know (Ziv is already a few lessons in), and there aren't enough songs. The
tools haven't been tried with a real guitar yet. Phase 8 is split into four parts, done in this
order. After each part: tests, emulator check, screenshots sent to Ziv, commit, push, and a new
test build on GitHub Releases (`v0.1.0-betaN`, same debug key, so it installs over the old one and
keeps progress).

*8a — Skip ahead (small, needed first)*
- **"Where are you?" on first launch**: after the welcome screen, "I'm brand new" or "I know some
  already" → a list of units with what each teaches ("D, A and your first change", "E and
  counting", …). Picking one marks everything before it as skipped and unlocks it.
- **On the path, any time**: tapping a locked unit offers **Jump here**, with two choices:
  - *Quick check*: 8 questions drawn from the skipped units (chord names, diagrams, theory), pass
    with ≤ 2 mistakes, like the grade exams. Passing jumps there and gives the unit 1 crown.
  - *Just skip*: honour system, one confirm.
  Tapping a locked *lesson* inside an open unit offers "Skip to this lesson" the same way.
- **Skipped ≠ done**: a skipped lesson counts for unlocking but shows a hollow check and the text
  "Skipped · tap to do it anyway". Skipped lessons still feed mixed reviews (a cheap way to find
  gaps). Grade achievements need the grade exam *passed*, not skipped. An "Undo skip" item in the
  unit's menu puts things back.
- **Data**: `LessonCompletion.skipped: Boolean` (default false) → the first Room migration,
  version 1 → 2, written as an `@AutoMigration` with the exported schemas, plus a migration test.
  Backup format version 2 (version-1 files still load; the new field defaults to false).
- **Tests**: skipping unlocks the target and everything before it; undo restores; streak/XP
  unaffected (skipping earns no XP); the quick check pass/fail rules; backup v1 → v2.

*8b — More songs (target ≈ 30, up from 6)*
- **Rules (unchanged, stricter wording)**: only traditional songs or songs first published before
  1930 whose writers died more than 70 years ago, so they're public domain in the US and EU. Chord
  progressions, title and origin only; no lyrics, no recordings, no arrangements from copyrighted
  recordings. Each song gets a line in a new `SONGS.md` saying where it comes from and why it's
  public domain. If unsure about a song, leave it out.
- **Candidates**, grouped by the chords they need (keys chosen for open chords):
  - One or two chords, for day one: Frère Jacques (D), Row, Row, Row Your Boat (D), Mary Had a
    Little Lamb (D A), Go Tell Aunt Rhody (G D), Clementine (D A).
  - Three chords: Oh! Susanna (D G A), Red River Valley (G C D), Home on the Range (G C D),
    She'll Be Coming 'Round the Mountain (G C D), Swing Low, Sweet Chariot (D G A), Michael, Row
    the Boat Ashore (D G A), Down by the Riverside (G C D), Worried Man Blues (G C D), Jingle Bells
    (G C D), Twinkle, Twinkle, Little Star (D G A), Auld Lang Syne (D G A), The Wild Rover (G C D).
  - With minor chords: Whiskey in the Jar (G Em C D), Molly Malone (G Em Am D, 3/4), Wayfaring
    Stranger (Am Dm E), Shenandoah (D G A Em), Greensleeves (Am C G E, 3/4), Scarborough Fair
    (traditional ballad, Am G D).
  - Grade 2–3 chords: House of the Rising Sun (traditional; Am C D F E, 6/8 counted in 3s), Silent
    Night (C G7 F, 3/4), Danny Boy / Londonderry Air (C F G7 Am), a 12-bar blues in A and one in E,
    with shuffle.
- **Song data gets**: a suggested strum pattern (e.g. `"D DU UDU"`, shown above the chart and
  used to set the click to 8ths), optional capo, difficulty (1–3 picks), origin/year, and tags.
- **Song list**: "Ready to play" (all chords learned) first, then "Learn X to unlock", a chord
  filter, favourites, and each song's best score and times played.
- **My songs**: add your own chord chart for any song you're learning (title + bars like
  `G | C | D | G`, chords from the library). Stored only on the phone (new Room table, same
  migration as 8a, included in backups) and never shipped with the app, so Ziv can practise real
  songs without the app containing copyrighted material.
- **Scoring with patterns**: when a song has a strum pattern, count only the beats (the up strums
  in between aren't "extra"), so playing a real pattern doesn't lower the score.
- **Tests**: every song parses, uses library chords and splits bars evenly; SONGS.md lists every
  song id; my-songs parser errors are readable.

*8c — Make it lovely (the big one)*

Research summary (sources below): playful apps that still feel clear use **a small shape
language with rounded edges everywhere** and few shapes per illustration; **bright colour on a
calm background**; **chunky, tactile buttons**; **motion that gives feedback** rather than
decoration, kept consistent so it isn't annoying on the 50th time; and a **reduce-motion
option**. Material 3 Expressive in Compose provides springy motion (`MotionScheme.expressive()`),
shape morphing (`MaterialShapes`) and expressive defaults through `MaterialExpressiveTheme`. The
goal is Guitaringo's own look: warm, cosy, "sunset bedroom-jam", not a copy of any other app (no
owl, no green, no copied components or characters).

1. **Design system first** (`ui/theme`, plus a debug-only "Gallery" screen to review it):
   - *Type*: a rounded display face (Fredoka or Baloo 2) for headings and Nunito for text, both
     SIL Open Font License, bundled in the app and listed in About.
   - *Colour*: warm cream background, tangerine primary (#E8590C family), plus teal, sunflower,
     berry and plum accents; each grade gets its own colour (Grade 1 tangerine, Grade 2 teal,
     Grade 3 plum) so moving up feels like a new area. Separate tuned dark palette (warm charcoal,
     not grey). Contrast checked for text ≥ 4.5:1.
   - *Shapes*: big radii (20–28 dp cards, pill buttons), pill-shaped soft shadows, no sharp corners.
   - *Components*: `ChunkyButton` (coloured block with a darker bottom lip that presses down with a
     spring and a haptic tick), `BouncyCard`, `PillChip`, `ProgressPill` with a moving shine,
     `StatBubble`, `SpeechBubble`.
   - *Mascot "Pip"*: an original guitar-pick character built from one rounded triangle, two eyes and
     a mouth, drawn in Compose (no image files) so it can animate. Moods: hi, thinking, happy,
     oops, celebrating, sleepy (streak at risk). Used sparingly: welcome, finish screen, answer
     feedback, empty states, reminder notification.
   - *Motion*: expressive springs for presses and entrances, staggered list entrances, shape morph
     on the Start button, XP numbers counting up; everything off when system animations are off or
     the new "Reduce motion" setting is on.
2. **Screens, one at a time** (screenshot light + dark, send to Ziv, adjust):
   - *Path*: replace the list with a winding trail of round lesson nodes in the grade colour, unit
     banners with a small illustration, the current lesson bobbing with a "Start" bubble, done
     nodes with a check, skipped nodes hollow, exams as a trophy gate, locked nodes faded with a
     lock. Tapping a node opens a small card (title, steps, Start / Practise again / Skip). The
     Today card becomes a flame with a goal ring around it.
   - *Lesson*: chunky answer cards, a feedback panel that slides up from the bottom (teal "Nice!",
     berry "Not quite", with Pip's face), a streak-in-a-lesson counter ("3 in a row!"), nicer
     chord diagrams (wood-tinted fretboard, coloured finger dots, fingers drop in one by one).
   - *Finish*: Pip celebrating, XP counting up, three stat bubbles (XP, accuracy, time), streak
     flame animation, then achievements.
   - *Tools*: tuner as a big dial with a springy needle and the six strings drawn as tuning pegs on
     a headstock; metronome as a swinging pendulum / pulsing beat circles.
   - *Practice, Songs, Progress, Settings*: card styles, song cards with difficulty picks and the
     chord bubbles, progress chart restyled (bars in grade colour, goal line), achievement badges
     as round medals that shine when earned.
   - *Bottom bar and app icon*: custom icons, bouncy selection; app icon redrawn with Pip.
3. **Checks**: every screen at font scale 1.3 and on a small screen (360 dp wide), TalkBack labels
   still present, contrast, no animation when reduce-motion is on, cold start time not worse.

*8d — Real-guitar check and fixes*
- **Mic test screen** (Settings → "Test the microphone"): live level meter, detected note, chroma
  bars and strum blips, so problems can be seen and described. Option to save a 5-second clip to
  share when something mis-hears.
- **Checklist for Ziv** (with a real guitar, quiet room, then with a bit of noise): tune all six
  strings with the tuner; chord check on D, A, E, Am, C, G, F (right chord → pass; one muted string
  → hint); one-minute changes with "count my strums"; a strum-along at 60 and 90 BPM; a song with
  "Score my timing"; the pentatonic scale note exercise; a picking pattern.
- Fix what comes back: thresholds in `ChordMatcher`, `OnsetDetector`, `PitchReader`; probably
  onset-gating for note following in picking patterns (strings still ringing).
- Carried over from Phase 7: announce achievements earned on the song screen; check the themed
  icon on a real launcher.

*Phase 8 — what was built (2026-12-14)*
- **8a** "Where are you?" screen after the welcome (shown once to existing users too); tapping a
  locked lesson opens a sheet with "Quick check first" (8 questions from earlier lessons, weighted
  towards later ones; pass with ≤2 mistakes) or "Just skip to here". Skipped lessons show a hollow
  ↷ node, count for unlocking and reviews, but earn no XP, crowns or lesson achievements; a grade
  badge needs its exam passed for real. "Undo N skipped" on each unit banner. Room 1→2
  auto-migration (checked on the emulator over Phase 7 data), backup format v2. *Change from the
  plan:* passing a quick check skips without awarding a crown.
- **8b** 35 songs (29 new), all traditional/public domain or written for the app; why each is free
  to use is in SONGS.md (a test checks every song is listed). Left out on purpose: minstrel-era
  songs, and songs whose familiar version is a later copyrighted arrangement (House of the Rising
  Sun, Scarborough Fair, Worried Man Blues). Songs have level, optional capo and strumming pattern;
  the list has "My songs", "Ready to play", "Coming up", a chord filter, favourites, play count and
  best score. "My songs": type a chord chart (checked as you type), stored on the phone and in
  backups. Pattern-aware scoring scores against the pattern on an eighth-note grid; the player can
  pick "↓ every beat" instead. Achievements are announced on the song screen.
- **8c** Fredoka + Nunito (OFL, bundled, licences in assets), warm palette with a colour per grade,
  tuned dark palette, chunky press-down buttons/cards, progress pills with a shine, Pip the pick
  mascot (6 moods, blinks, bobs), streak flame with goal ring, winding path with round nodes and a
  bobbing START, quiz cards that wiggle when wrong and a sliding feedback panel, "N in a row",
  finish screen with XP count-up, finger-coloured chord diagrams, tuner dial with springy needle and
  a 3+3 headstock, metronome pendulum, medals, custom bottom bar, Pip launcher icon (+ themed
  icon), Reduce motion setting (also follows Android's "remove animations"), a debug-only design
  gallery. Checked at 360 dp with font scale 1.3, light and dark.
- **8d** Settings → "Test the microphone": loudness, tuner note, 12 note-class bars and closest
  chord, strum blips, "save the last 5 seconds" as WAV. Real-guitar checklist below.
- **Test-build pipeline**: `.github/workflows/test-build.yml` runs the unit tests on every push
  to main, builds `0.1.0-build.N` (versionCode 1000+N) signed with a dedicated test key (repo
  secrets `TEST_KEYSTORE_BASE64`/`TEST_KEYSTORE_PASSWORD`; locally in `local.properties`), publishes
  it as a pre-release and keeps the newest 5. Ziv installs updates with Obtainium.

*Real-guitar checklist for Ziv (feeds Phase 9 fixes)*
1. Settings → Test the microphone: play each open string. Does the note show right? Strum G, C, D,
   Em. Is the "sounds most like" chord right? Does every strum make a blip, and no blips when quiet?
   If anything is off, "Save the last 5 seconds" and send the file.
2. Tools → Tuner: tune all six strings; does the needle settle, and does each peg get its tick?
3. A chord-check step (e.g. in "D and A"): does it accept a clean chord within 2 tries, and name
   the right string when one is muted?
4. A song with "Score my timing" on, both "↓ every beat" and "Pattern": does the score feel fair?
5. One-minute changes with the mic counting: is the count close to what you played?
6. The pentatonic / riff "Play the notes" steps: does it follow you note by note?
7. Anything that looks wrong or feels slow on your phone (screenshots welcome).

**Phase 9 — Release** (when everything above is done). First: fixes from the real-guitar
checklist above (thresholds in `ChordMatcher`, `OnsetDetector`, `PitchReader`; onset-gating for
picking patterns), and check the themed icon on a real launcher. Then: About/Disclaimer screen, PRIVACY.md,
signed release APK via GitHub Actions + GitHub Releases, screenshots in README, CONTRIBUTING.md
(how to add lessons and songs in JSON), optionally F-Droid (fastlane metadata) / Play Store.
Release builds use a different key from the test builds, so the notes must say: back up, uninstall,
install, restore. Test backup in a minified release build (R8 + kotlinx.serialization).

**Later / maybe**: home-screen streak widget (Glance), Wear OS reminder, TFLite chord model,
translations.

## 7. Risks & mitigations
- **Chord detection accuracy** (cheap phone mics, room noise, out-of-tune guitar) → force
  tuner check before audio exercises; only verify the *expected* chord; generous thresholds;
  always offer a "I played it right" override so a false negative never kills motivation.
- **Scope creep** → Phase 3 ends with a usable app; audio is additive.
- **Curriculum drift** from Justin's site → content is JSON; links can be updated without code.

## 8. Dev environment
- Needs a full **JDK 17+ with `javac`**. On this machine the system Java 25 is runtime-only, so
  build with `JAVA_HOME=~/.jdks/jdk-17 ./gradlew assembleDebug`.
- Android SDK at `~/Android/Sdk` (has platform-tools; no cmdline-tools). AGP downloads missing
  platforms itself. `local.properties` (gitignored) points to it.
- APK output: `app/build/outputs/apk/debug/app-debug.apk`.
- Tests: `./gradlew testDebugUnitTest` (lesson engine, curriculum JSON validation, chord notes).
- Emulator: the existing AVD `Neviim_Test` points at a missing android-34 image. What works: an
  AVD on `system-images/android-36.1/google_apis_playstore/x86_64` started headless with
  `-no-window -no-audio -gpu swangle_indirect -feature -BluetoothEmulation,-Uwb -wipe-data`
  (the default gpu mode segfaults). `~/.android/adbkey.pub` must exist (`adb pubkey ~/.android/adbkey`)
  or the Play Store image stays "unauthorized". Drive it with `adb shell uiautomator dump` + `input tap`.
- Phone with USB debugging enabled (`adb devices` shows it).

## 9. Progress checklist
- [x] Phase 1 — Skeleton (2026-12-10: theme, 4-tab nav, Room DB, DataStore settings, launcher icon)
- [x] Phase 2 — Curriculum data + basic exercises (2026-12-11; not yet tested on a device)
- [x] Phase 3 — Gamification (usable MVP) (2026-12-14, verified on emulator)
- [x] Phase 4 — Tuner / pitch detection (2026-12-14, emulator + synthetic audio; needs a real-guitar check)
- [x] Phase 5 — Chord check (2026-12-14, emulator + synthetic audio; needs a real-guitar check)
- [x] Phase 6 — Rhythm / changes / songs (2026-12-14, emulator + synthetic audio; needs a real-guitar check)
- [x] Phase 7 — Grade 2–3 content + polish (2026-12-14, emulator + synthetic audio; needs a real-guitar check)
- [x] Phase 8 — Lovely UI, skip ahead, more songs, mic test, test-build pipeline (2026-12-14,
  emulator + synthetic audio; real-guitar checklist pending)
  - [x] 8a Skip ahead  - [x] 8b More songs  - [x] 8c Design + screens  - [x] 8d Mic test screen
- [ ] Phase 9 — Public release (privacy, CI signed releases, screenshots)
- [x] Repo created: https://github.com/zivpeltz/guitaringo (README, LICENSE, disclaimer)

## Sources consulted
- https://justinguitar.com/begin — course overview (3 grades, 23 modules, 204 lessons)
- https://community.justinguitar.com/t/how-to-pass-grade-1/2478 — Grade 1 pass criteria
- https://community.justinguitar.com/c/beginner-guitar-course-grade-one/a-d-chords-your-first-song/136 — Module 1
- https://github.com/mkay/CrystalBall — Kotlin chord detection (FFT + chromagram + templates)
- https://github.com/st-h/TarsosDSP — YIN/MPM pitch reference (GPL; reference only)
- https://justinguitar.com/classes/beginner-guitar-course-grade-two and
  https://justinguitar.com/classes/beginner-guitar-course-grade-three — Grade 2 and 3 module order
- https://community.justinguitar.com/c/beginner-guitar-course-grade-two/41 and
  https://community.justinguitar.com/c/beginner-guitar-course-grade-three/practice-exploring-gym/264
  (plus the other module categories) — topics per module
- https://blog.duolingo.com/shape-language-duolingos-art-style/ and
  https://design.duolingo.com/illustration — rounded shape language, few shapes (principles only)
- https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html
  — Material 3 Expressive in Compose: expressive motion scheme, MaterialShapes morphing
- https://rjroy.github.io/ideas/exploring-whimsy/research/whimsy-in-software-design — whimsy that
  carries meaning vs decoration, reduced motion
- https://smashingmagazine.com/2016/08/experience-design-essentials-animated-microinteractions-in-mobile-apps
  — micro-interactions: feedback, consistency, purpose
- https://lingoly.io/duolingo-jump-here/ — "jump here" placement quiz pattern (third-party)
