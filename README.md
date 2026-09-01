# Sample Manager Pro for Android 🎛️

A native **Kotlin + Jetpack Compose** port of the Electron `sample_manager` desktop app.
It keeps the same studio-grade dark interface and core feature set, adapted to the
Android platform and its **Storage Access Framework (SAF)** model.

## Feature parity with the desktop app

**Audio intelligence** (ported 1:1 from `electron/taggingUtils.ts` in `analysis/Analysis.kt`):
- Tag inference from file/folder names (`Kick`, `Snare`, `808`, `Vocal`, …)
- BPM detection from names and metadata
- Musical **key & Camelot-wheel** detection (`C Maj`, `F# Min`, `8A` → `A Min`, …)
- **Loop / One-Shot** classification and high-level **category** detection
  (Drums, Bass/808, Synth, Vocals, Keys, Guitars, Percussion, FX)

**Library & navigation**:
- Smart views: All Samples, ⭐ Favorites, Loops, One-Shots, Recently Added
- Folder tree (from SAF-picked folders), multi-dimensional filters
  (Category, Type, Key, BPM range, tags, search) and all six sort options
- Sets & playlists, per-sample and batch tagging, batch favorite, multi-select
- Persistent cache via **Room/SQLite**

**Studio player deck**:
- Real-time varispeed pitch/transpose (−12…+12 semitones) and speed (½ / 1 / 2×)
- Reverse audition, gapless beat-synced loop region with `Auto-Fit`, bar/beat
  presets (½ / 1 / 2 / 4 / 8 bars), halve/double, and loop-window shift
- Live waveform with loop region + playhead, peak normalization and volume/mute
- Custom **AudioTrack** PCM engine (`audio/AudioEngine.kt`) for precise control,
  and a WAV/RIFF parser (`audio/WavParser.kt`) for header metadata + decode

**OS integration (Android equivalents)**:
- Pick sample folders via the SAF `OpenDocumentTree` picker
- `Show in folder` → launches DocumentsUI on the tree root
- `Copy path` → Android clipboard
- "Drag to DAW" → **Share** the sample file out (ExoPlayer/DAW-compatible apps)

## Build

Prerequisites: JDK 17+, Android SDK (`local.properties` → `sdk.dir`, or `ANDROID_HOME`).

```bash
./gradlew :app:assembleDebug      # debug APK
./gradlew :app:assembleRelease    # release APK
```

Output APKs land in `app/build/outputs/apk/<variant>/`.

## Project layout

```
app/src/main/java/com/samplemanager/
  analysis/    Port of tag / BPM / key / type / category detection
  audio/       WavParser + AudioEngine (AudioTrack PCM playback)
  data/        Room database, DAOs, LibraryRepository (scan/persist)
  saf/         Storage Access Framework helpers (folder pick, enumerate, read)
  model/       Sample, SampleSet, FilterState, enums
  ui/          MainViewModel (reactive state, mirrors SampleContext) + Compose screens
```

## Notes / differences vs. desktop

- Samples are read through **SAF content URIs**, so there is no raw filesystem path.
  This is why the model stores a `path` that is actually a `content://` URI.
- "Reveal in OS File Manager" and "Drag to DAW" are mapped to the closest Android
  equivalents (DocumentsUI / Share sheet).
- Metadata BPM/key embedded in tag headers is read best-effort; filename heuristics
  (the dominant path in the desktop app) are fully supported.
- No binary-minification in the release build (kept simple; safe for signing).

## F-Droid / open-source distribution

This project is set up for submission to the F-Droid catalog. See
[`fdroid/README.md`](fdroid/README.md) for the full workflow.

- **License:** MIT (`LICENSE`).
- **Store listing:** fastlane metadata lives in `fastlane/metadata/android/`
  (title, short/full description, changelog, icon, feature graphic, screenshots).
  F-Droid pulls these automatically for the app's store page.
- **Release builds** are intentionally **unsigned**, so F-Droid can reproducibly
  sign them with its own key. Build with `./gradlew :app:assembleRelease` — the
  resulting APK is unsigned and can be installed/verified locally with
  `apksigner sign` and `apksigner verify`.
- **Reproducible-build settings** are enabled in `app/build.gradle.kts`
  (deterministic resources, no generated vector PNGs).
- **Versioning for F-Droid:** when cutting a release, bump `versionCode` and
  `versionName` in `app/build.gradle.kts`, add a matching
  `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and tag the
  release commit `v<versionName>`. F-Droid's `AutoUpdateMode: Version` +
  `UpdateCheckMode: Tags` picks it up automatically.

