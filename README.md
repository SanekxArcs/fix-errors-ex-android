<p align="center">
  <img src="docs/icon.png" width="96" alt="Fix Errors AI icon" />
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://shieldcn.dev/header/transparent.svg?title=Fix+Errors+AI+for+Android&subtitle=Type+anywhere.+Tap+the+button.+The+text+is+fixed+in+place.&mode=dark&align=center" />
    <img alt="Fix Errors AI for Android" src="https://shieldcn.dev/header/transparent.svg?title=Fix+Errors+AI+for+Android&subtitle=Type+anywhere.+Tap+the+button.+The+text+is+fixed+in+place.&mode=light&align=center" />
  </picture>
</p>

<p align="center">
  <img alt="Version 1.0.0" src="https://shieldcn.dev/badge/version-1.0.0-16A34A.svg?variant=secondary&logo=android" />
  <img alt="Android 8.0 and newer" src="https://shieldcn.dev/badge/Android-8.0%2B-3DDC84.svg?variant=secondary&logo=android" />
  <img alt="Kotlin and Jetpack Compose" src="https://shieldcn.dev/badge/Kotlin-Compose-7F52FF.svg?variant=secondary&logo=kotlin" />
  <img alt="Bring your own AI" src="https://shieldcn.dev/badge/AI-bring%20your%20own-F59E0B.svg?variant=secondary&logo=googlegemini" />
  <img alt="No servers" src="https://shieldcn.dev/badge/servers-none-7C3AED.svg?variant=secondary&logo=shield" />
</p>

<p align="center">
  A small floating button sits next to any text field on the phone.<br/>
  Tap it and the text is corrected in place, using <b>your</b> Gemini key or a local LM Studio model.
</p>

---

The Android version of [Fix Errors AI](https://github.com/SanekxArcs/fix-errors-ex). It is a personal build: it is installed from the APK in this repository's Releases, not from Google Play.

## How you use it

| Where | How |
|---|---|
| **Floating button** | **Tap** fixes spelling and grammar in the field, or only in the selected text. **Hold** opens every action, the review panel and Reply Assist. **Drag** moves the button. **Tap while it is working** cancels. |
| **Text selection menu** | Select text in any app and pick **Fix grammar (AI)** or **AI Text Tools** next to Copy and Paste. |
| **Share** | Share text from any app to Fix Errors AI to open it in the review panel. |
| **Compose tab** | Type or paste text inside the app, pick an action, copy the result. |

## What it can do

Everything the browser extension does, with the same actions and the same prompts.

| Action | Result |
|---|---|
| Fix spelling and grammar | Corrected text, same language, same meaning |
| Add polish | More professional, more eloquent |
| Change tone | Formal, Casual, Empathetic, or with emojis |
| Official email | Rewritten as a business email |
| Shorter / longer | Condensed or expanded |
| Translate | Polish, Ukrainian, English (US) |
| Format | Markdown or a Slack message |
| Fix keyboard layout | Ukrainian and English layout mix-ups, done locally with no AI call |
| Reply Assist | Refines your reply to match the tone of the conversation |
| Custom prompt | Uses the text as a one-off prompt |

Around the actions:

- **Review before applying.** See the result, edit it, run another action on it, then apply.
- **Editable prompts.** Change the instruction behind each action.
- **Fallback provider.** If Gemini fails, the request goes to LM Studio, or the other way round.
- **Retry with another model** when a model is overloaded or too slow.
- **Per-model budgets.** Requests and tokens per minute and per day, so a free key is not burned by accident.
- **History.** The last 500 edits with the changes highlighted, plus token and time totals.
- **Mistakes dictionary.** What gets corrected most often, with an AI summary of the patterns.
- **JSON export** of settings, history and mistakes.

## Install

1. Download `fix-errors-ai.apk` from this repository's **Releases** page.
2. Install it (see the Play Protect note below).
3. Open the app, go to **Settings** and paste a Gemini API key from [Google AI Studio](https://aistudio.google.com/apikey).
4. In **Settings**, tap **Open Accessibility settings** and turn on **Fix Errors AI**.

<details>
<summary><b>Google Play Protect blocks the installation</b></summary>

<br/>

The app needs the Accessibility permission to read and replace text in other apps. Play Protect blocks APKs that ask for it when they are opened from a browser, a messenger or a file manager, and it offers no "install anyway" button. Two ways around it:

- **Install from a computer.** Turn on USB debugging on the phone, connect it with a cable and run `adb install fix-errors-ai.apk`, or press Run in Android Studio.
- **Pause Play Protect.** Play Store → your avatar → **Play Protect** → gear icon → turn off **Scan apps with Play Protect**. Install the APK, then turn scanning back on.

</details>

<details>
<summary><b>The Accessibility switch says "Restricted setting"</b></summary>

<br/>

Android asks for this once for apps installed from a file.

1. Try to turn the switch on once, so Android shows the restriction message.
2. Open the app's **App info** (hold the app icon → App info).
3. Tap the **⋮** menu in the top right corner and choose **Allow restricted settings**.
4. Go back to Accessibility and turn the switch on.

</details>

<details>
<summary><b>Using LM Studio</b></summary>

<br/>

On a phone, `localhost` is the phone itself. Enter the address of the computer that runs LM Studio on your Wi-Fi network, for example `http://192.168.1.20:1234`, and turn on **Serve on Local Network** in LM Studio.

</details>

The floating button does not appear in password fields, and some banking apps block it.

## Privacy

- The text of a field is read only when you use the button. Nothing is watched or logged while you type.
- Text is sent only to the provider you configured: Google Gemini, or your own LM Studio server.
- Settings, prompts, history and the mistakes dictionary stay on the phone.

## Build

Open the folder in Android Studio and press Run, or from a terminal:

```sh
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest   # tests for the diff, layout fixer and mistakes dictionary
```

Built with Android Gradle Plugin 9.5, Gradle 9.9 and Kotlin 2.4. Gradle runs on JDK 25, the one bundled with Android Studio, and downloads it by itself when it is missing.

### Releases

Pushing a tag builds the APK on GitHub Actions and attaches it to a new Release:

```sh
git tag v1.0.1
git push origin v1.0.1
```

Bump `versionCode` and `versionName` in `app/build.gradle.kts` first, or Android will not install the new APK over the old one.

### Signing key

Android only updates an app when the new APK is signed with the same key. That key is `release.p12` in this folder, with its password in `keystore.properties`. Both are ignored by git; GitHub Actions has a copy in the repository secrets. **Keep a backup of these two files.** Without them an update can only be installed after uninstalling the app, which deletes its history.

A build started with Run in Android Studio is signed with a debug key instead. Uninstall it before installing a release APK.

## Layout

```
app/src/main/java/com/sanekxarcs/fixerrors/
  core/      Actions and prompts, layout fixer, text diff, mistakes dictionary
  data/      Settings, history and budgets stored on the phone
  ai/        Gemini and LM Studio requests, fallback, timeouts
  service/   The accessibility service: floating button, reading and replacing text
  ui/        The app screens and the panel that opens over other apps
```

The actions, the prompts and the model list mirror `extension for browsers/public/constants.js` in the main repository. Update both when you change one.
