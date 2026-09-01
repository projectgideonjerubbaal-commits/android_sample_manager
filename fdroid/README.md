# Submitting Sample Manager Pro to F-Droid

This folder holds everything needed for a submission to the [F-Droid](https://f-droid.org)
catalog, following the [official quick-start guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).

| File / folder | Purpose |
| --- | --- |
| `com.samplemanager.yml` | Build metadata. **Reference copy** — the real file must go into the `fdroiddata` repo (see below). |
| `../fastlane/metadata/android/` | Store listing (descriptions, changelog, icon, screenshots) that F-Droid displays on the app page. |
| `../LICENSE` | Open-source license (MIT) — **required** for F-Droid inclusion. |

## Prerequisites (already configured in this project)

1. **Open-source license** — `LICENSE` (MIT) is present.
2. **Public git repository** — this repo is `public`. No proprietary/binary
   dependencies (pure Kotlin/Java + standard AndroidX/JetBrains libraries).
3. **Version tags** — every release commit must be tagged `v<versionName>`
   matching `android.defaultConfig.versionName` in `app/build.gradle.kts`.
4. **Unsigned release builds** — F-Droid signs APKs itself, so the `release`
   build type has **no** `signingConfig`.
5. **Reproducible-build settings** — deterministic resources enabled.

## Prerelease checklist (run for each release)

1. Bump `versionCode` / `versionName` in `app/build.gradle.kts`.
2. Build:
   ```bash
   ./gradlew :app:assembleDebug   # local testing
   ./gradlew :app:assembleRelease # unsigned APK, F-Droid will sign
   ```
3. Add a changelog at
   `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
4. Replace the placeholder screenshot in
   `fastlane/metadata/android/en-US/images/phoneScreenshots/` with a real one.
5. Commit and push, then tag the release:
   ```bash
   git tag -a v1.0 -m "Sample Manager Pro 1.0"
   git push origin v1.0
   ```

## Submitting the build metadata (the actual F-Droid submission)

The `com.samplemanager.yml` in this folder is a reference. To submit, add it
to the F-Droid data repo and open a merge request:

```bash
git clone https://gitlab.com/fdroid/fdroiddata.git
cd fdroiddata
git checkout -b com.samplemanager

# copy the reference file into the data repo
cp /path/to/android_sample_manager/fdroid/com.samplemanager.yml metadata/com.samplemanager.yml

git add metadata/com.samplemanager.yml
git commit -m "New App: com.samplemanager"
git push origin com.samplemanager
```

Then open a merge request in the [fdroiddata](https://gitlab.com/fdroid/fdroiddata)
repository from `com.samplemanager` → `master`. Wait for the packaging team to
review. You can test the metadata locally beforehand with the fdroidserver
tooling:

```bash
fdroid rewritemeta com.samplemanager   # normalize formatting
fdroid lint com.samplemanager          # check for issues
fdroid build com.samplemanager         # actually build from the metadata
```

(or use F-Droid's own CI on your fork — run it and check the pipeline logs).

## Keeping versions in sync

F-Droid's `AutoUpdateMode: Version` + `UpdateCheckMode: Tags` means new tagged
releases are picked up automatically, so after the initial merge you normally
only bump `versionCode`/`versionName`, add a changelog, and tag the release.
