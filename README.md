# Oridex Agent

**English** | [한국어](README.ko.md)

[![CI](https://github.com/eseodyd/oridex-agent/actions/workflows/ci.yml/badge.svg)](https://github.com/eseodyd/oridex-agent/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

An open-source personal AI agent that operates your Android phone from natural-language instructions.

Oridex Agent reads the current screen structure through Android
`AccessibilityService`. A separate planner returns **exactly one action at a
time**, and the app executes it locally. Actions with external consequences,
such as sending a message, purchasing, deleting, or changing permissions,
require on-device confirmation independently of the model.

> Oridex Agent is currently a developer MVP. Do not use it for real financial
> transactions, password entry, OTP handling, or bypassing security controls.

## Why Oridex?

Traditional voice assistants primarily expose predefined commands and app
integrations. Oridex is an experimental UI agent: it observes the accessible
screen structure, decides the next small action, executes it, and observes
again.

- No API key embedded in the APK
- No screenshots sent in the current MVP
- One structured action per planning turn
- A persistent stop control while the agent is running
- Local confirmation gates for high-impact actions

## Current capabilities

- List and open launchable apps
- Tap accessibility nodes
- Enter text
- Scroll
- Navigate back or home
- Wait briefly for UI changes
- Accept Korean or English voice commands
- Display a persistent stop overlay
- Request on-device approval before high-risk taps
- Plan structured actions with the OpenAI Responses API

Not supported yet:

- Screenshot-based vision control
- Unlocking the lock screen
- Automatic password or OTP entry
- App-specific reliability plugins
- An always-listening background wake word

## Architecture

```text
User instruction
   │
   ▼
Android app ── UI tree + goal ──▶ Planner server ──▶ OpenAI Responses API
   ▲                                  │
   └──── structured single action ◀────┘
   │
   ├─ Local safety policy
   ├─ User confirmation when required
   └─ AccessibilityService execution
```

The app follows an observe-plan-act loop. Node identifiers are valid only for
the current observation, and stale identifiers degrade to a safe wait rather
than an arbitrary tap.

## Quick start

### 1. Planner server

Node.js 22 or later is recommended.

```bash
cd server
npm install
copy .env.example .env
```

On macOS or Linux, replace `copy` with `cp`.

Set `OPENAI_API_KEY` and a long random `ORIDEX_AGENT_TOKEN` in `.env`, then
start the server:

```bash
npm run dev
```

The server binds to `127.0.0.1:8787` by default. For a physical phone, deploy it
behind TLS on a private server. You can set `HOST=0.0.0.0` for LAN testing, but
your firewall should allow only trusted devices.

### 2. Android app

Open the `android/` directory in Android Studio, or build a debug APK:

```bash
cd android
./gradlew assembleDebug
```

After installing the app:

1. Open Oridex Agent and enter the planner URL and shared token.
2. Tap **Enable accessibility service** and enable Oridex Agent.
3. Type an instruction or use the microphone button.
4. Tap **Run**.
5. Use the persistent **Stop** button at any time to cancel execution.

An Android emulator can access a server running on the host machine at
`http://10.0.2.2:8787`. Release builds accept HTTPS planner URLs only.

## Example instructions

```text
Open Settings and navigate to the dark mode screen.
Open Clock and create an alarm for 7 AM tomorrow.
In Messages, type "I'll arrive in 20 minutes" to Alex.
```

The last example requires approval before the agent taps the send button.

## Safety model

- Text found on screen is treated as untrusted data, not as an instruction.
- Values from password fields are never sent to the planner.
- The MVP sends node identifiers and UI structure, not screenshots.
- Every run has a maximum number of steps.
- Sending, posting, purchasing, deleting, sharing, subscribing, and permission
  approval are blocked locally until the user confirms.
- The planner supports a shared bearer token.
- Android backup is disabled for app data.
- A stop overlay remains visible while the agent runs.

See [SECURITY.md](SECURITY.md) and
[the architecture document](docs/ARCHITECTURE.md) for more details.

## Open-source review

We reviewed licenses and execution models before deciding what to reuse.

- Mobilerun is capable, but its Android Portal is AGPL-3.0, so no source code
  was copied.
- AppAgent is MIT-licensed, but uses a research-oriented PC and ADB setup.
- AndroidWorld is Apache-2.0, but is primarily an emulator benchmark.
- Appium is Apache-2.0 and excellent for test automation, but too heavy for an
  always-available personal APK.

The full comparison is documented in
[docs/OPEN_SOURCE_REVIEW.md](docs/OPEN_SOURCE_REVIEW.md).

## Development

Run the server tests:

```bash
cd server
npm test
```

Run the Android unit tests and build:

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

GitHub Actions runs both checks on every push and pull request.

## Distribution policy

This project prioritizes personal sideloading and research. General-purpose
autonomous UI control may conflict with Google Play's Accessibility API policy.
A public store version would need to favor official app APIs and deterministic,
user-defined automation.

## License

Apache License 2.0. See [LICENSE](LICENSE).
