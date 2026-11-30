# heykiki

**The AI agent that still works when the internet doesn't.**

heykiki is an on-device-first Android AI agent inspired by [Mika](https://github.com/wangzan101/Mika) (Apache-2.0). Turn on airplane mode and Kiki still reads your screen, summarizes your chats and operates your apps — free and private, because it runs **Gemini Nano on your phone**. Only genuinely hard thinking falls back to cloud Gemini through Firebase AI Logic's hybrid inference.

## The problem

Cloud AI agents die without connectivity — subway, airplane, travel abroad, rural areas. Meanwhile modern Pixels ship with a capable on-device model that apps rarely use. heykiki routes *every step* of a task to the tier it deserves:

| Tier | What runs there | Why |
|---|---|---|
| ✦ On-device (Gemini Nano) | Screen classification, element matching, screen summarization | Free · private · works offline · <1s |
| ☁ Cloud (Gemini Flash) | Multi-step planning, tool calling, world knowledge | Needs reasoning the local model can't do |

The routing is visible in the product: every reply carries a badge — `✦ ran on-device · free · private` or `☁ ran in cloud` — and every step is logged.

## Built with

- **Firebase AI Logic** (`firebase-ai` 18.2.0) — cloud Gemini Developer API backend, function calling, structured output
- **Firebase AI Logic On-Device** (`firebase-ai-ondevice` 16.0.0-beta08) — Gemini Nano via ML Kit Prompt API / AICore
- **Firebase App Check** (debug provider for dev; Play Integrity for production)
- **Firebase Auth** (anonymous), **Firestore** (step telemetry — the hybrid ledger), **Remote Config** (ready for routing policy)
- Kotlin 2.4 · Jetpack Compose · AccessibilityService for eyes & hands on other apps

## The agent loop

```
user task → Nano classifies the task (on-device, offline-capable)
          ├─ SUMMARIZE_SCREEN → Nano summarizes the raw screen text → done (no network!)
          └─ ACTION_TASK      → cloud loop with function calls:
                screen table (@eN elements from accessibility tree)
                  ↓ Gemini (cloud, tool calling)
                tap @e5 / type @e2 "…" / scroll / back / open_app
                  ↓ executed via AccessibilityService (click → gesture fallback)
                result appended → repeat until done()
```

## Screens architecture

The screen is read as a compact numbered-element table (`@e1 Button "Send" clickable`), the pattern proven by Mika — the model plans over text, not screenshots. Taps prefer real accessibility clicks and fall back to injected gestures; typing uses `ACTION_SET_TEXT`.

## Run it

1. Create a Firebase project, enable AI Logic (Gemini Developer API) and App Check enforcement.
2. Drop your `google-services.json` into `app/`.
3. Build & install: `./gradlew installDebug`
4. Enable **Kiki Phone Control** in Accessibility settings.
5. On a supported Pixel, the app checks + downloads the on-device model on first launch ("✦ Gemini Nano ready — works offline").
6. **The demo:** turn on airplane mode → tap *"✦ Summarize screen"* → it works. ☁ never leaves the phone.

## License

Apache-2.0 (see [LICENSE](LICENSE)). Architecture patterns adapted from [Mika](https://github.com/wangzan101/Mika).
