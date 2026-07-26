import test from "node:test";
import assert from "node:assert/strict";
import { normalizeAction, PlanRequestSchema } from "../src/schema.mjs";

function requestFixture() {
  return {
    sessionId: "session-1",
    goal: "설정을 열어줘",
    step: 0,
    screen: {
      packageName: "com.oridex.agent",
      width: 1080,
      height: 2400,
      nodes: [
        {
          id: "0/1",
          text: "설정",
          contentDescription: "",
          viewId: "",
          className: "android.widget.Button",
          bounds: { left: 10, top: 10, right: 200, bottom: 100 },
          clickable: true,
          editable: false,
          scrollable: false,
          enabled: true,
          password: false,
        },
      ],
    },
    installedApps: [
      { label: "설정", packageName: "com.android.settings" },
    ],
    history: [],
  };
}

test("request fixture is valid", () => {
  assert.equal(PlanRequestSchema.safeParse(requestFixture()).success, true);
});

test("stale node IDs become a safe wait", () => {
  const normalized = normalizeAction(
    {
      action: "tap",
      targetNodeId: "missing",
      text: null,
      packageName: null,
      direction: null,
      summary: "누르기",
      finalMessage: null,
    },
    requestFixture(),
  );
  assert.equal(normalized.action, "wait");
});

test("password typing is blocked", () => {
  const request = requestFixture();
  request.screen.nodes[0].editable = true;
  request.screen.nodes[0].password = true;

  const normalized = normalizeAction(
    {
      action: "type_text",
      targetNodeId: "0/1",
      text: "secret",
      packageName: null,
      direction: null,
      summary: "입력",
      finalMessage: null,
    },
    request,
  );
  assert.equal(normalized.action, "fail");
});
