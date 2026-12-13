# Margin

A reading journal for Android, modelled on Remi: keep one sentence from what you read, and the app asks you about it again later until it sticks.

## What it does

- **Books**: search by title, author or ISBN (Open Library adds the cover, author and page count), or add one by hand. Track your current page.
- **Reading timer**: start it from a book. It keeps running in a lock-screen notification with a Stop button, and adds up reading time per book.
- **Keep a thought**: type or speak one sentence, tag the chapter, and add an optional anchor (a 2–5 word cue).
- **Revisit**: each thought comes back after 1 day, 3 days, 1 week, 3 weeks and 2 months. You see the anchor, answer from memory, then reveal what you kept and mark it Got it / Partly / Missed. Got it moves it up a step, Partly keeps it on the same step, Missed starts it again tomorrow.
- **Daily reminder**: around 9am, only when something is due.
- **Book page**: progress, reading time and thoughts grouped by chapter. Tap a thought to edit, delete or share it.
- **Share cards**: turn a thought, or a finished book, into an image for the share sheet.
- **Export**: all thoughts as one Markdown file (fits straight into Obsidian), plus a full JSON backup you can restore from.
- **Optional AI**: paste your own Anthropic API key in Settings and Claude will tidy a thought and suggest an anchor, and judge your answer when a thought comes back. Off by default; everything else works without it.

All data is stored on the phone in a single JSON file. Nothing leaves it except book searches (Open Library) and, if you turn it on, the AI calls.

## Get the APK without installing anything (GitHub)

1. Create a new **private** repository on GitHub and upload the contents of this folder (keep the `.github` folder).
2. Open the repo's **Actions** tab. The *Build APK* workflow runs on every push (or press *Run workflow*).
3. When it finishes (about 5 minutes), open the run and download **Margin-apk** at the bottom. Unzip it to get `app-debug.apk`.
4. Copy the APK to your phone and open it. Android will ask you to allow installs from that app (Files or Chrome) the first time.

## Build in Android Studio

1. Open this folder in Android Studio (Ladybug or newer) and let Gradle sync.
2. Plug in your phone with USB debugging on, and press **Run**, or use *Build → Build APK(s)*.

## Project layout

```
app/src/main/java/app/margin/
  MainActivity.kt          navigation between screens
  MarginApp.kt             start-up: load data, notification channels, daily reminder
  data/Models.kt           Book, Thought, ReadingSession, Settings
  data/Repository.kt       all reads and writes (JSON file in app storage)
  data/Srs.kt              the revisit schedule
  data/BookSearch.kt       Open Library search
  data/ClaudeClient.kt     optional AI tidy/check calls
  data/Exporter.kt         Markdown and JSON export
  notify/                  lock-screen timer, daily reminder worker
  share/ShareCard.kt       share-image rendering
  ui/                      Compose screens
```

Tech: Kotlin 2.0, Jetpack Compose (Material 3), Navigation, WorkManager, kotlinx.serialization, Coil. Min Android 8.0, target Android 15.
