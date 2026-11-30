<h1 align="center">heykiki</h1>

<p align="center">
  <b>AI you own.</b><br/>
  An Android agent that works your apps for you, in the cloud when you need power<br/>
  and fully on your phone when you need privacy.
</p>

<p align="center">
  <a href="#get-started">Get started</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#built-with">Built with</a>
</p>

<p align="center">
  <img src="docs/screenshots/banner.png" alt="heykiki onboarding: AI you own, Cloud or offline, Does it for you" width="100%" />
</p>

---

## Why heykiki

Most AI assistants are someone else's chatbot, running on someone else's servers. Kiki is yours. It lives on your phone, reads your screen and taps, types and scrolls in your apps for you.

You choose where the thinking happens:

|  | **Cloud** | **On your phone** |
|---|---|---|
| Model | Gemini Flash | Gemini Nano |
| Good for | Multi-step tasks, planning, world knowledge | Reading and summarizing your screen, quick decisions |
| Needs internet | Yes | No, works in airplane mode |
| Cost | API usage | Free |
| Privacy | Sent to Google's Gemini API | Never leaves the phone |

Every reply is labelled so you always know which one ran.

## What it does

**Reads your screen.** Ask "what's on my screen?" and Kiki summarizes it. With Gemini Nano this works with no internet at all.

**Works your apps.** "Reply to Sam that I'm running late." Kiki finds the app, taps, types and sends, one visible step at a time.

**Shows its work.** Each step shows whether it ran on your phone or in the cloud, and every step is logged.

## Meet Kiki

Kiki is the little buddy at the top of the chat. Its face shows what the agent is doing right now, and the status under it says it in words.

<p align="center">
  <img src="docs/screenshots/mascot-moods.png" width="80%" alt="Kiki's moods: ready, reading your screen, done, thinking, tapping, hit a snag" />
</p>

While Kiki works in another app, a card appears right in the chat: the app's name and icon, what Kiki is doing, a live preview of that screen, and an **Open** button to jump straight there. The preview stays on your phone (Android 11 and newer).

<p align="center">
  <img src="docs/screenshots/chat-working.png" width="280" alt="Chat while Kiki is typing in Messages, with Kiki's view showing the screen" />
</p>

## A look inside

<p align="center">
  <img src="docs/screenshots/walkthrough.gif" width="280" alt="Onboarding: Kiki's pointer moves across a collage of apps, searching, reading, typing and posting" />
</p>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/splash.png" width="200" /><br/><sub>Splash</sub></td>
    <td align="center"><img src="docs/screenshots/page1.png" width="200" /><br/><sub>AI you own</sub></td>
    <td align="center"><img src="docs/screenshots/page2.png" width="200" /><br/><sub>Cloud or offline</sub></td>
    <td align="center"><img src="docs/screenshots/page3.png" width="200" /><br/><sub>Watch it work</sub></td>
  </tr>
  <tr>
    <td align="center" colspan="2"><img src="docs/screenshots/chat-empty.png" width="200" /><br/><sub>Chat, ready for a task</sub></td>
    <td align="center" colspan="2"><img src="docs/screenshots/chat-done.png" width="200" /><br/><sub>Each reply shows where it ran</sub></td>
  </tr>
</table>

> These images are design previews of the onboarding and chat screens rendered from the same colours, fonts and copy as the app. Device screenshots and a screen recording are coming.

## How it works

```
you ask Kiki something
   │
   ▼
Gemini Nano sorts the request (on the phone, works offline)
   ├─ "summarize my screen"  → Nano reads the screen text → answer. No network.
   └─ "do something in an app" → cloud loop:
         read screen as a numbered list of elements (@e1 Button "Send")
           ↓ Gemini Flash picks the next step
         tap @e5 · type @e2 "…" · scroll · back · open app
           ↓ done through Android Accessibility
         repeat until the task is finished
```

Kiki reads the screen as text, not screenshots. Taps use real accessibility clicks first and fall back to gestures; typing uses `ACTION_SET_TEXT`.

## Built with

- **Kotlin** and **Jetpack Compose**
- **Firebase AI Logic** (`firebase-ai` 18.2.0) for cloud Gemini with function calling
- **Firebase AI Logic On-Device** (`firebase-ai-ondevice` 16.0.0-beta08) for Gemini Nano
- **Firebase App Check**, **Auth** (anonymous), **Firestore** (step log) and **Remote Config**
- **Android AccessibilityService** to read the screen and act on other apps
- Type: **Gloock** and **Manrope** (SIL Open Font License)

## Get started

1. Create a Firebase project. Turn on AI Logic (Gemini Developer API) and App Check.
2. Put your `google-services.json` in `app/`.
3. Build and install:
   ```bash
   ./gradlew installDebug
   ```
4. On the phone, turn on **Kiki Phone Control** in Settings → Accessibility.
5. On a supported Pixel, Kiki downloads Gemini Nano on first launch and shows *"Gemini Nano ready: works offline"*.

**Try it offline:** turn on airplane mode, open any app, and tap **Summarize screen**.

## Requirements

- Android 8.0 (API 26) or newer
- Offline mode needs a phone that supports Gemini Nano (recent Pixels)

## License

Apache-2.0. See [LICENSE](LICENSE). Architecture patterns adapted from [Mika](https://github.com/wangzan101/Mika) (Apache-2.0).
