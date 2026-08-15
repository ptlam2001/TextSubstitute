# TextSubstitute

System-wide text expander for Android. Type a shortcut trigger followed by **Space** and it expands into a predefined paragraph of unlimited length.

Works with any keyboard (Gboard, SwiftKey, etc.) — including Vietnamese, English, and Japanese input.

## Features

- Unlimited-length expansions (no 255-character Gboard dictionary limit)
- Space-triggered replacement in any app
- Cursor-aware: text after the cursor is preserved
- Backspace undo immediately after expansion
- JSON import/export for snippets
- System dark mode via `DayNight` theme
- No internet permission — all data stays on device
- Small APK (~2 MB, arm64-v8a only)

## Download

Get the latest APK from [GitHub Releases](https://github.com/ptlam2001/TextSubstitute/releases) or download directly:

[releases/TextSubstitute-v1.0.0-arm64.apk](releases/TextSubstitute-v1.0.0-arm64.apk) (~727 KB)

Or build locally:

```bash
./gradlew assembleRelease
```

APK output: `app/build/outputs/apk/release/app-release.apk`

## Setup

1. Install the APK.
2. Open **TextSubstitute** and tap **Enable accessibility service**.
3. If the service is grayed out (sideloaded app on Android 13+):
   - Open **App info → menu → Allow restricted settings**
   - Then enable the service under **Accessibility**.
4. Add snippets (trigger + expansion text).
5. In any app, type your trigger and press **Space**.

### Example

| Trigger | Expansion |
|---------|-----------|
| `!sig` | Your full email signature paragraph |
| `!addr` | Your full home address |

## Snippet JSON format

```json
{
  "snippets": [
    {
      "trigger": "!sig",
      "expansion": "Best regards,\nLam",
      "enabled": true
    }
  ]
}
```

## Requirements

- Android 8.0+ (API 26)
- arm64-v8a device (most modern phones)

## Author

Lam

## License

See [LICENSE](LICENSE).
