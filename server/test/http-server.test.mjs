import test from "node:test";
import assert from "node:assert/strict";
import { createPlannerHttpServer } from "../src/http-server.mjs";

function listen(server) {
  return new Promise((resolve) => {
    server.listen(0, "127.0.0.1", () => {
      const address = server.address();
      resolve(`http://127.0.0.1:${address.port}`);
    });
  });
}

function close(server) {
  return new Promise((resolve, reject) => {
    server.close((error) => (error ? reject(error) : resolve()));
  });
}

test("health endpoint works without a token", async () => {
  const server = createPlannerHttpServer({
    token: "test-token",
    planner: async () => {
      throw new Error("not called");
    },
  });
  const baseUrl = await listen(server);

  try {
    const response = await fetch(`${baseUrl}/health`);
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { ok: true });
  } finally {
    await close(server);
  }
});

test("planner endpoint rejects a missing token", async () => {
  const server = createPlannerHttpServer({
    token: "test-token",
    planner: async () => {
      throw new Error("not called");
    },
  });
  const baseUrl = await listen(server);

  try {
    const response = await fetch(`${baseUrl}/v1/next-action`, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: "{}",
    });
    assert.equal(response.status, 401);
  } finally {
    await close(server);
  }
});
