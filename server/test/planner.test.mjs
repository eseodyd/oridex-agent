import test from "node:test";
import assert from "node:assert/strict";
import { createOpenAIPlanner, plannerPromptForTests } from "../src/planner.mjs";

function requestFixture() {
  return {
    sessionId: "private-session",
    goal: "설정을 열어줘",
    step: 0,
    screen: {
      packageName: "com.oridex.agent",
      width: 1080,
      height: 2400,
      nodes: [],
    },
    installedApps: [
      { label: "설정", packageName: "com.android.settings" },
    ],
    history: [],
  };
}

test("planner uses a structured response and privacy-preserving identifier", async () => {
  let captured;
  const client = {
    responses: {
      parse: async (request) => {
        captured = request;
        return {
          output_parsed: {
            action: "open_app",
            targetNodeId: null,
            text: null,
            packageName: "com.android.settings",
            direction: null,
            summary: "설정 앱을 엽니다.",
            finalMessage: null,
          },
        };
      },
    },
  };
  const planner = createOpenAIPlanner({
    client,
    model: "gpt-5.6-sol",
    reasoningEffort: "low",
  });

  const result = await planner(requestFixture());

  assert.equal(result.action, "open_app");
  assert.equal(captured.model, "gpt-5.6-sol");
  assert.equal(captured.reasoning.effort, "low");
  assert.equal(captured.safety_identifier.length, 32);
  assert.notEqual(captured.safety_identifier, "private-session");
  assert.match(plannerPromptForTests, /untrusted data/);
});
