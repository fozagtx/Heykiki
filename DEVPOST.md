# heykiki

An Android agent that works your apps. On-device when it can, cloud when it must.

---

## Inspiration

Phone assistants can talk. They can't act. You ask for something, get a paragraph back, then leave the app and do the thing yourself.

We wanted an agent that uses the phone you already have, taps what you'd tap, and keeps working when the network drops. Not a chat window with a phone icon.

## What it does

You type a task. Kiki reads the screen as text, picks the next step, does it, then looks again. Tap, type, scroll, back, open an app. Each step appears in the chat as it happens, along with the app it's working in.

Three things separate it from a chat wrapper:

- **A Local / Cloud switch.** Cloud runs Gemini with tool calling. Local runs Gemini Nano on the phone, free and private, and still works in airplane mode.
- **Honest failure.** If the phone can't run Nano, Local is greyed out with a reason. It doesn't wait until halfway through a task to admit it.
- **Routines.** Give Kiki a task and a time. If the phone is locked it starts when you unlock, and you get a notification you can skip.

Each step is logged with the tier that ran it, so you can see where on-device ends and cloud begins.

## How we built it

Kotlin and Jetpack Compose, minSdk 26.

The eyes and hands come from an `AccessibilityService`. It reads the window as a table of elements with references (`@e7 Button "Send"`), clicks real elements first and falls back to gestures, and types with `ACTION_SET_TEXT`.

Models run through Firebase AI Logic. The cloud model does the tool-calling loop. The on-device model classifies requests, summarises the screen and answers questions.

Around that sits Firestore for the step log, anonymous auth so nobody has to sign in, App Check for abuse protection, and Remote Config. Release builds are signed from a `keystore.properties` that stays out of the repo, and the APK is on GitHub releases, so judges test a real build instead of building one.

## How it meets the hybrid requirement

The on-device model makes the routing decision, not just the replies. Most hybrid demos pick a backend at build time. Here it's decided per request, on the phone, before any network call exists.

**On the phone:**
- Every request is classified first, using `InferenceMode.ONLY_ON_DEVICE` with a JSON schema. That decision costs nothing and works offline.
- Screen summaries are written on-device. Screen text is the most sensitive thing on a phone, and on this path it never leaves.
- General questions are answered on-device.
- The runtime warms at startup with `InferenceMode.PREFER_ON_DEVICE`, so the first answer isn't a multi-second stall.

**In the cloud:**
- Multi-step app control. Only when the on-device model routes to "operate an app" does the cloud model run, with function calling over the element table. One decision, one accessibility action, then a fresh screen read.

The switch exposes that boundary to the user. Local refuses to fall back to the network, and refuses to run at all on hardware without Nano instead of quietly going to the cloud. Firestore records the tier on every step, so the split is auditable per run.

## Challenges we ran into

**Android blocks sideloaded apps from enabling accessibility.** It shows "Restricted setting" and nothing else. The app just kept saying phone control was off. We now link straight to the app's info page and spell out the three dots to Allow restricted settings.

**The Connect button crashed.** Starting Settings from the application context throws unless you add `FLAG_ACTIVITY_NEW_TASK`. One line, whole screen down.

**We shipped a release build using the debug App Check provider.** A debug token is unique per install, so every real user would have been rejected once enforcement was on. We split providers by build type, moved release to Play Integrity, and cut a new version.

**Play Integrity won't attest on an emulator with an outdated Play Store.** Error -14. It looks identical to a broken project config, and it cost us an evening.

**`error-genai-config-not-found`.** The key in `google-services.json` is for calling the API, not administering the project. Enabling the API and initialising AI Logic are separate steps, and a config file can't do either for you.

## Accomplishments we're proud of

The loop is wired end to end: screen read, model decision, accessibility action, repeat, with a visible trail.

It ships. Signed APK, installable, versioned, on a release page.

The failure modes are honest. Local says it's unavailable instead of pretending. Errors appear in the chat in words a person can act on.

Almost everything above was found by running the app, not by reading the code.

## What we learned

Permissions are the product. Most of our friction came from Android's security model, not from the model itself.

On-device versus cloud is a UX decision before it's a backend one. Users don't care which tier answered. They care whether it worked, and whether it left the phone.

Debug-only code has a habit of shipping. Build variants need to be checked, not assumed.

Free tier limits are per project, not per user. Everyone who installs the APK shares one pool.

## What's next

- Register signing fingerprints and turn App Check enforcement on for real.
- Test the Nano path on real hardware, since emulators can't run it.
- Better handling for rate limits, with a clear message and a nudge toward Local.
- A release pipeline, so version codes and signing stop being manual.
- Play Store, once the permission story is smooth enough for people who aren't us.

## Testing

**Download:** https://github.com/fozagtx/Heykiki/releases/download/v0.1.2/heykiki-v0.1.2.apk

No credentials needed. Sign-in is anonymous and automatic.

1. Open the APK on an Android phone (8.0+). Allow installs from this source, and tap **Install anyway** if Play Protect warns. It's a signed test build, not a store release.
2. Walk the tour. The last page opens Accessibility settings for you.
3. If Android shows **"Restricted setting"**, tap **Open App info**, then **⋮** and **Allow restricted settings**, then come back.
4. Turn on **Kiki Phone Control**. The page turns green once the service binds.
5. Type a task. **"Open the Clock app"** is the quickest way to see the loop run.

Switch the toggle to **Local** to run fully on-device. It needs Gemini Nano, so it's greyed out on anything else.

Best tested on a physical phone. Emulators can't run Gemini Nano, and Play Integrity won't attest on an emulator with an outdated Play Store.
