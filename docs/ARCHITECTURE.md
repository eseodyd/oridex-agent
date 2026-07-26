# Architecture

## Components

### Android application

The Android app owns all device-side authority.

- `AgentAccessibilityService` reads the current accessibility tree and executes
  approved actions.
- `AgentRuntime` runs a bounded observe-plan-act loop.
- `PlannerClient` sends a redacted tree and the user goal to the planner server.
- `SafetyPolicy` independently gates high-impact actions.
- `AgentOverlayController` keeps stop and confirmation controls visible.

The planner cannot directly call Android APIs. It can only propose one action from
a small allowlist. This makes every action observable and locally enforceable.

### Planner server

The Node server:

1. authenticates the Android client with a bearer token;
2. validates and size-limits the request;
3. sends the goal, installed apps, current tree, and short history to the OpenAI
   Responses API;
4. requests a structured `AgentAction`;
5. returns exactly one validated action.

The server uses `gpt-5.6-sol` with low reasoning by default. Both model and
reasoning effort can be changed through environment variables.

## Action space

| Action | Description | Local confirmation |
|---|---|---|
| `open_app` | Launch an installed package | No |
| `tap` | Click a node from the current tree | Based on node label |
| `type_text` | Set text on a non-password field | Sensitive fields blocked |
| `scroll` | Scroll a node or the active screen | No |
| `back` | Android global back | No |
| `home` | Android global home | No |
| `wait` | Wait briefly for UI changes | No |
| `finish` | End the task successfully | No |
| `fail` | End with a clear blocker | No |

Coordinate-only clicks are deliberately excluded from the MVP. Every tap must
refer to a node visible in the latest accessibility snapshot.

## Trust boundaries

```text
Trusted
  User-authored goal
  Android local safety policy
  Explicit approval tap

Untrusted
  Screen text
  App content
  Planner output
  Network responses
  Notification and web content
```

The model output is treated as an untrusted proposal. Schema validation, step
limits, node resolution, password checks, and confirmation gates all execute
outside the model.

## Future work

- Optional vision fallback with explicit screen-sharing consent and redaction
- Signed app-specific skills for stable workflows
- Android Keystore-backed client token storage
- TLS certificate pinning for a single-user deployment
- Evaluation suite based on deterministic demo apps
- Optional Shizuku adapter for narrowly scoped, user-approved system actions
