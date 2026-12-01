<p align="center"><img src="docs/screenshots/splash.png" width="140" alt="heykiki splash: Kiki on green" /></p>

<h1 align="center">heykiki</h1>

<p align="center">
  <b>AI you own.</b><br/>
  An Android agent that works your apps. On-device when it can, cloud when it must.
</p>

<p align="center">
  <a href="#get-started"><b>Get started</b></a> ·
  <a href="#how-it-works">How it works</a>
</p>

<p align="center">
  <a href="https://github.com/fozagtx/Heykiki/releases/latest">
    <img src="https://img.shields.io/github/v/release/fozagtx/Heykiki?style=flat-square&color=a8d5b4" alt="latest release" />
  </a>
  <a href="https://github.com/fozagtx/Heykiki/releases/latest"><b>Download the APK →</b></a>
</p>

<p align="center">
  <img src="docs/screenshots/banner.png" alt="heykiki onboarding: AI you own, Cloud or offline, Watch it work" width="100%" />
</p>

## Status

This is a prototype, and it is honest about what it does.

**Works today**
- Answers questions (cloud Gemini)
- Opens an app you name, e.g. *"Open the Clock app"*
- Shows a live card with the app it is in, a screenshot, and the step count
- Picks the tier per request: cloud, or on-device where Gemini Nano exists
- Guides you through the accessibility permission, including Android's "Restricted setting" block

**Does not work yet**
- Multi-step tasks inside an app. *"Open Telegram and read the latest post"* is the goal; it is not reliable.
- Working without taking over your screen. Accessibility can only drive the foreground app, so Kiki pulls you into the app it is operating. Mika solves this with a background virtual screen; that is the next big piece.

**Known costs**
- Every cloud task is a paid Gemini call.
- Free-tier quota is per project, so everyone sharing the APK shares one pool.

## Test it now

**[Download the latest APK](https://github.com/fozagtx/Heykiki/releases/latest)** · Android 8.0+ · signed test build, not a store release

**No credentials needed.** Sign-in is anonymous and automatic, so there is nothing to log into.

1. Open the APK on an Android phone. Allow installs from this source, and tap **Install anyway** if Play Protect warns.
2. Walk the four-screen tour. The last page opens Accessibility settings for you.
3. If Android shows **"Restricted setting"** (it does this to apps installed outside the Play Store), tap **Open App info → ⋮ → Allow restricted settings**, then come back.
4. Turn on **Kiki Phone Control**. The page turns green once the service binds.
5. Type a task. **"Open the Clock app"** is the one that works. A question like *"What is the capital of Japan"* also answers.

**Check the hybrid split:** leave the toggle on **Cloud** for the Gemini tool-calling loop, then switch to **Local** to run entirely on-device. Local needs Gemini Nano (recent Pixel); on other phones it is greyed out with an explanation, by design.

**Best tested on a physical phone.** Emulators cannot run Gemini Nano, and Play Integrity will not attest on an emulator with an outdated Play Store.

*Cloud tasks need the Gemini Developer API enabled on the Firebase project. Without it the app reports that in the chat instead of failing silently.*

<br/>

## What Kiki is for

<table>
  <tr>
    <td width="33%" valign="top">
      <h3>🖱️ Works your apps</h3>
      The target: say <i>"Tell Sam I'm running late"</i> and watch it open Messages, type and send. Today it opens apps reliably; multi-step actions are still rough.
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

## On a real device

Captures from the running debug build — Android 15, no mockups, no edited copy.

<p align="center">
  <img src="docs/screenshots/device-onboarding.png" width="19%" alt="Onboarding: AI you own" />
  <img src="docs/screenshots/device-onboarding-accessibility.png" width="19%" alt="Onboarding: Give Kiki hands, opens Accessibility settings" />
  <img src="docs/screenshots/device-home.png" width="19%" alt="Chat with the Local / Cloud toggle and Connected status" />
  <img src="docs/screenshots/device-setup.png" width="19%" alt="Setup sheet: offline, phone control, cloud, routines" />
  <img src="docs/screenshots/device-routines.png" width="19%" alt="Routines empty state" />
</p>

<br/>

## Cloud or local

A switch above the input picks which brain answers.

| | Local | Cloud |
|---|---|---|
| Runs on | Your phone (Gemini Nano) | Google's Gemini |
| Cost | Free | API usage |
| Works offline | Yes | No |
| Can operate apps | No — it reads and answers | Yes, with tool calling |

If the phone can't run Nano, Local is greyed out and the app says so up front instead of failing halfway through a task.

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

**Use it:** [download the latest APK](https://github.com/fozagtx/Heykiki/releases/latest) and open it on your phone. The first-run tour walks you through turning on phone control.

**Build it:**

1. Create a Firebase project. Turn on **AI Logic** (Gemini Developer API) and **App Check**.
2. Put your `google-services.json` in `app/`.
3. Build and install:
   ```bash
   ./gradlew installDebug
   ```
4. On the phone: **Settings → Accessibility → Kiki Phone Control → On** — or let the onboarding button take you straight there.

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

> **About the images:** the composite images are design previews made from the app's real colours, fonts and copy — the conversations in them are examples. The [On a real device](#on-a-real-device) screenshots are unedited captures of the running build.

## License

Apache-2.0. See [LICENSE](LICENSE). Architecture patterns adapted from [Mika](https://github.com/wangzan101/Mika) (Apache-2.0).
