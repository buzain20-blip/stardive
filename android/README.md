# Stardive Android
An independent, native Android port in the Stardive fork. The upstream Swift app
and its iPhone runner remain unchanged. The Android module does not use the
iPhone runner, root, Accessibility access, USB debugging on end-user phones,
screen capture, or background listening.

## Install and use
Install the APK from this fork's Releases on Android 13 or newer. You can type a
command or use **Speak**. Voice uses your selected Android speech provider and
requires it to be installed. Choose Arabic (Egypt) or English with the toggle.
Read/edit the transcript, **Preview**, then **Run approved action**. Enable
**Read result aloud** if your Android speech engine has that language installed.

| Try | Output |
| --- | --- |
| `احسب ٥ في ٥` / `calculate 5 times 5` | Shows 25 |
| `افتح الإعدادات` / `open settings` | Opens Android Settings |
| `open Camera` | Opens the exact installed launcher app if unambiguous |
| `search for Abu Dhabi` | Opens a search in the browser |
| `directions to Reem Island` | Opens a Maps search |
| `draft I will be there at five` | Previews editable input / copyable draft; never sends |

The built-in commands work without a model key. The optional **Provider &
privacy** screen accepts your own OpenRouter API key and a model ID. A separate
button and confirmation send only the displayed text for interpretation, then
show a second action approval. Model charges may apply. The key is encrypted
locally with Android Keystore, no secret or personal URL ships in the APK.
Web and maps queries go to the displayed browser service only when approved.

## Scope of 0.1
The app launches Android activities through standard intents; it does not inspect
or tap arbitrary third-party apps. The status card and Stop button are in-app,
not a system-wide overlay. This is not feature parity with the upstream iOS
live-transcription, screen-driven runner and Dynamic Island.

## Build on Mac
Use JDK 17+, Gradle 9.5, Android SDK platform 36 and a local SDK installation.
Set ANDROID_HOME or add a local.properties file containing sdk.dir. From
`android/` run `gradle :app:assembleDebug` for a local test or
`gradle :app:assembleRelease` for an unsigned release. Sign with your own key
using Android SDK apksigner. Don't commit the keystore or credentials.

Run the local command tests:
```sh
mkdir -p /tmp/stardive-tests
javac -d /tmp/stardive-tests app/src/main/java/io/stardive/android/Commands.java tests/CommandTest.java
java -cp /tmp/stardive-tests io.stardive.android.CommandTest
```

The source keeps the upstream Apache-2.0 LICENSE and NOTICE.
