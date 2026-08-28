# AutoTyperIME

Android IME keyboard with a clipboard-based word auto-typer.

## Build

GitHub Actions workflow:

`.github/workflows/build.yml`

The workflow builds:

`app/build/outputs/apk/debug/app-debug.apk`

and uploads it as an Actions artifact.

## Features

- Android InputMethodService keyboard
- Clipboard text loading
- Min/max random words per message
- WPM setting
- Start/stop
- Enter/send action through the current editor
- RU/EN IME subtypes

## Important

The exact "send" behavior depends on the target application's editor and IME action. Some applications expose a Send action; others expose Enter.
