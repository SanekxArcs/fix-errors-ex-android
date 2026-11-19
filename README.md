# Fix Errors AI for Android

The Android version of [Fix Errors AI](https://github.com/SanekxArcs/fix-errors-ex). A small floating button appears next to any text field. Tap it and the text in the field is corrected in place, using **your** Gemini key or a local LM Studio model. There are no servers in this project.

It is a personal build: it is installed from the APK in this repository's Releases, not from Google Play.

## What it can do

Everything the browser extension does, with the same actions and the same prompts:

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

Also from the extension: review before applying, editable prompts, a fallback provider, retry with another model, per-model budgets, an edit history with the changes highlighted, the dictionary of your frequent mistakes with an AI summary, and JSON export.

## How you use it

| Where | How |
|---|---|
| **Floating button** | **Tap** fixes spelling and grammar in the field (or only the selected text). **Hold** opens every action, the review panel and Reply Assist. **Drag** moves the button. **Tap while it is working** cancels. |
| **Text selection menu** | Select text in any app and pick **Fix grammar (AI)** or **AI Text Tools** next to Copy and Paste. |
| **Share** | Share text from any app to Fix Errors AI to open it in the review panel. |
| **Compose tab** | Type or paste text inside the app, pick an action, copy the result. |

## Install

1. On the phone, open this repository's **Releases** page and download `fix-errors-ai.apk`.
2. Open the file. Android asks to allow installing from your browser or file manager; allow it.
3. Open the app, go to **Settings** and paste a Gemini API key from [Google AI Studio](https://aistudio.google.com/apikey).
4. In **Settings**, tap **Open Accessibility settings** and turn on **Fix Errors AI**.

If the accessibility switch is greyed out as a "Restricted setting": open the app's **App info**, tap the **⋮** menu in the top right corner and choose **Allow restricted settings**. Android asks for this once for apps installed from a file.

The floating button does not appear in password fields, and some banking apps block it.

### LM Studio

On a phone, `localhost` is the phone itself. Enter the address of the computer that runs LM Studio on your Wi-Fi network, for example `http://192.168.1.20:1234`, and turn on **Serve on Local Network** in LM Studio.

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

### Releases

Pushing a tag builds the APK on GitHub Actions and attaches it to a new Release:

```sh
git tag v1.0.1
git push origin v1.0.1
```

Bump `versionCode` and `versionName` in `app/build.gradle.kts` first, or Android will not install the new APK over the old one.

### Signing key

Android only updates an app when the new APK is signed with the same key. That key is `release.p12` in this folder, with its password in `keystore.properties`. Both are ignored by git; GitHub Actions has a copy in the repository secrets. **Keep a backup of these two files.** Without them an update can only be installed after uninstalling the app, which deletes its history.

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
