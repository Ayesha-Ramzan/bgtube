# BGTube

Android app: paste a YouTube link, play it in the background (screen off, other apps), switch Video/Audio mode, and get a floating icon that opens the video playing in the YouTube app.

Early test build (0.1.0), Android 8.0 or newer. Not affiliated with YouTube or Google.

## Screenshots

### App

<img src="docs/screenshots/app.png" alt="BGTube playing a video on an Android phone" width="300">

### Download page

<img src="docs/screenshots/website.png" alt="BGTube download page" width="700">

## Build

```bash
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # unit tests
```

The download page is `website/index.html`; put the APK next to it as `BGTube.apk`.

## Docs

See `CLAUDE.md`, `kb/plan.md`, `kb/decisions.md`.
