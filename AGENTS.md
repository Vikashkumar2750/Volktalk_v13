# Voktalk: instructions for AI coding tools

Voktalk is an Android voice room app written in Kotlin with Jetpack Compose. Voice runs on Jitsi and data is in Firebase.

## Before any change a user can see

**Read [`DESIGN.md`](DESIGN.md) first, every time.** It holds the colours, text styles, spacing, shared parts, wording
and behaviour of the whole app. Use the parts it lists. Do not invent new colours, sizes, buttons or dialogs.

Rules that matter most:

- Colours come from `ui/theme/Color.kt`, text from `MaterialTheme.typography`, corners from `VdaaCorners`.
- One coral main action per screen. No borders, no ALL CAPS, no emoji in labels.
- Every screen must work in light and dark mode.
- Do not remove a feature, a `testTag` or a `contentDescription`.
- If you add or change a shared part, update `DESIGN.md` in the same change.

## Where things are

- `app/src/main/java/com/example/ui/theme`: colours, type, shapes
- `app/src/main/java/com/example/ui/components`: shared parts, sheets and dialogs
- `app/src/main/java/com/example/ui/screens`: pages
- `app/src/main/java/com/example/ui/viewmodel`: state and actions
- `app/src/main/java/com/example/data`: Firebase, audio, moderation, payments
- `infrastructure`: token server and voice server. Setup steps are in `GUIDE.md` and `guide_oracle.md`.

## Check your work

- Build: `./gradlew :app:compileDebugKotlin`
- Tests: `./gradlew :app:testDebugUnitTest`. `DesignGuideTest` fails when a screen adds colours, font sizes or outlined
  buttons of its own.
- The build needs `app/google-services.json`. It is private. Never commit it, and never commit keys or passwords.
