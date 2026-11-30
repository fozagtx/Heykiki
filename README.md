<p align="center"><img src="docs/screenshots/splash.png" width="140" alt="heykiki splash: Kiki on green" /></p>

<h1 align="center">heykiki</h1>

<p align="center">
  <b>AI you own.</b><br/>
  An Android agent that works your apps for you.<br/>
  Cloud when you need power. On your phone when you need privacy.
</p>

<p align="center">
  <a href="#get-started"><b>Get started</b></a> ·
  <a href="#how-it-works">How it works</a>
</p>

<p align="center">
  <img src="docs/screenshots/banner.png" alt="heykiki onboarding: AI you own, Cloud or offline, Watch it work" width="100%" />
</p>

<br/>

## What Kiki does

<table>
  <tr>
    <td width="33%" valign="top">
      <h3>🖱️ Works your apps</h3>
      Say <i>"Tell Sam I'm running late."</i> Kiki opens Messages, types and sends, one step at a time.
    </td>
    <td width="33%" valign="top">
      <h3>👀 Shows everything</h3>
      A live card shows the app Kiki is in and what it sees. Tap <b>Open</b> to jump there.
    </td>
    <td width="33%" valign="top">
      <h3>✈️ Works offline</h3>
      In airplane mode Kiki still reads and sums up your screen with Gemini Nano. Free and private.
    </td>
  </tr>
</table>

<br/>

## The dashboard

One screen for everything: ask, watch Kiki work, open the app, check your setup.

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="100%" alt="Chat ready, Kiki working, task done, setup sheet" />
</p>

<br/>

## Routines

Give Kiki a task and a time: *"Every weekday at 8:30, tell me my unread messages."* If your phone is locked, Kiki waits and starts the moment you unlock. A notification lets you skip it.

<p align="center">
  <img src="docs/screenshots/routines.png" width="100%" alt="Routines: empty state, list, new routine editor, waiting notification on the lock screen" />
</p>

<br/>

## Meet Kiki

<p align="center"><img src="docs/screenshots/app-icon.png" width="80%" alt="heykiki app icon on a home screen" /></p>

Kiki's face tells you what it's doing, so you're never left guessing.

<p align="center">
  <img src="docs/screenshots/mascot-moods.png" width="80%" alt="Kiki, a lavender pointer with two eyes, in six moods" />
</p>

<br/>

## First run

A short tour where Kiki's pointer shows what it can do: search, read, type and post.

<p align="center">
  <img src="docs/screenshots/walkthrough.gif" width="260" alt="Onboarding: Kiki's pointer moves across a collage of apps" />
</p>

<br/>

## Cloud or phone. You pick.

|  | **Cloud** | **On your phone** |
|---|---|---|
| Model | Gemini Flash | Gemini Nano |
| Best for | Multi-step tasks in your apps | Reading and summing up your screen |
| Internet | Needed | Not needed |
| Cost | API usage | Free |
| Privacy | Sent to Google's Gemini API | Stays on the phone |

<br/>

## Get started

1. Create a Firebase project. Turn on **AI Logic** (Gemini Developer API) and **App Check**.
2. Put your `google-services.json` in `app/`.
3. Build and install:
   ```bash
   ./gradlew installDebug
   ```
4. On the phone: **Settings → Accessibility → Kiki Phone Control → On**.

**Try it offline:** turn on airplane mode, open any app, come back and tap the 👁 button.

**Needs:** Android 8.0+. Offline mode needs a phone with Gemini Nano (recent Pixels). Screen previews need Android 11+.

<br/>

## How it works

```
you ask Kiki something
   │
   ▼
Gemini Nano sorts the request (on the phone, works offline)
   ├─ "sum up my screen"       → Nano reads the screen → answer. No network.
   └─ "do something in an app" → cloud loop:
         read the screen as a list of elements (@e1 Button "Send")
           ↓ Gemini Flash picks the next step
         tap · type · scroll · back · open app
           ↓ done through Android Accessibility
         repeat until finished
```

<details>
<summary><b>Under the hood</b></summary>

<br/>

- **Kotlin** + **Jetpack Compose**
- **Firebase AI Logic** (`firebase-ai` 18.2.0): cloud Gemini with function calling
- **Firebase AI Logic On-Device** (`firebase-ai-ondevice` 16.0.0-beta08): Gemini Nano
- **Firebase App Check**, **Auth** (anonymous), **Firestore** (step log), **Remote Config**
- **AccessibilityService**: reads the screen as text and acts on other apps. Taps use real clicks first, then gestures. Typing uses `ACTION_SET_TEXT`.
- **Screen previews**: `takeScreenshot` (Android 11+), scaled down and kept in memory only. The agent itself reads text, not images.
- **Type**: Gloock + Manrope (SIL Open Font License)

</details>

<br/>

> **About the images:** these are design previews made from the app's real colours, fonts and copy. The conversations and app screens in them are examples. Device recordings are coming.

## License

Apache-2.0. See [LICENSE](LICENSE). Architecture patterns adapted from [Mika](https://github.com/wangzan101/Mika) (Apache-2.0).
