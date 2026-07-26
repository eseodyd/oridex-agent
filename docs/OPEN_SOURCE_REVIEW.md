# Open-source review

Review date: 2026-07-27

The goal was to find code suitable for a personal, on-device Android agent rather
than a PC-controlled test harness.

| Project | License | Execution model | Decision |
|---|---|---|---|
| [Mobilerun](https://github.com/droidrun/droidrun) | MIT for the Python framework | PC/server agent plus phone portal | Useful reference |
| [Mobilerun Portal](https://github.com/droidrun/mobilerun-portal) | AGPL-3.0 in the checked repository | Android AccessibilityService portal | No code copied |
| [AppAgent](https://github.com/TencentQQGYLab/AppAgent) | MIT | Python, multimodal model, ADB-connected phone | Action-space inspiration only |
| [AndroidWorld](https://github.com/google-research/android_world) | Apache-2.0 | Emulator benchmark and Python environment | Future evaluation reference |
| [Appium UiAutomator2](https://github.com/appium/appium-uiautomator2-driver) | Apache-2.0 | PC-hosted mobile test automation | Too heavy for the app runtime |
| [RunAnywhere SDKs](https://github.com/RunanywhereAI/runanywhere-sdks) | Custom Apache-derived terms | On-device inference SDK | Deferred pending legal review |

## Why a clean implementation

The most directly relevant Android portal is AGPL-3.0. AGPL can be a valid choice,
but copying it would determine the licensing posture of the combined application.
Oridex Agent therefore implements the MVP directly against documented Android
platform APIs and uses only permissively licensed libraries.

No source code from the reviewed agent repositories is included in this project.

## Design ideas retained

- Small, explicit action vocabulary
- Observe-plan-act loop with a hard step limit
- Accessibility tree before vision
- One action per planning turn
- Emulator-based deterministic evaluation as a future CI target
