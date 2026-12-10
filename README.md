# BGTube

A background player for Android. Play YouTube links and your own video or music files with the screen off or while using other apps.

Early test build (0.1.0) · Android 8.0 or newer · Not affiliated with YouTube or Google.

**Download:** https://bgtube.vercel.app

## Features

- **Background playback** with notification and lock screen controls
- **Video or audio only**, switchable without losing your place
- **Local files**: open from the app, or use Share / "Open with" from other apps
- **Player controls**: speed up to 2x, quality choice, 10 second skip, full screen, touch lock
- **YouTube hand-off** (optional): a floating button and a "Play as audio" notification while the YouTube app is playing

Live streams are not supported yet.

## Screenshots

<img src="docs/screenshots/app.png" alt="Illustration of the BGTube main screen, empty and while playing" width="700">

<img src="docs/screenshots/website.png" alt="BGTube download page" width="700">

## Permissions

Both are optional and only needed for the YouTube hand-off.

| Permission | Used for |
|---|---|
| Notification access | Seeing whether YouTube is playing, with its title and channel |
| Display over other apps | Drawing the floating button |

## Build

Requires JDK 17 or newer and the Android SDK (compile SDK 35).

```bash
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew :app:lintDebug            # lint
```

## Project layout

| Path | Contents |
|---|---|
| `app/src/main/java/com/bgtube/player` | Stream resolution and Media3 playback service |
| `app/src/main/java/com/bgtube/ui` | Compose screens |
| `app/src/main/java/com/bgtube/overlay` | YouTube detection, floating button, notification |
| `website/` | Download page; put the APK next to `index.html` as `BGTube.apk` |

Built with Kotlin, Jetpack Compose, Media3 and [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0). YouTube changes often, so keep the extractor updated.

## License

[GPL-3.0](LICENSE). Contributions and forks are welcome under the same license.
