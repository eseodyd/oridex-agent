import { createServer } from "node:http";
import { timingSafeEqual } from "node:crypto";
import { PlanRequestSchema } from "./schema.mjs";

const MAX_BODY_BYTES = 1_000_000;

function json(response, status, body) {
  const payload = JSON.stringify(body);
  response.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "content-length": Buffer.byteLength(payload),
    "cache-control": "no-store",
    "x-content-type-options": "nosniff",
  });
  response.end(payload);
}

function tokenMatches(actual, expected) {
  if (!expected) return true;
  if (!actual) return false;

  const actualBuffer = Buffer.from(actual);
  const expectedBuffer = Buffer.from(`Bearer ${expected}`);
  return (
    actualBuffer.length === expectedBuffer.length &&
    timingSafeEqual(actualBuffer, expectedBuffer)
  );
}

async function readJsonBody(request) {
  const chunks = [];
  let size = 0;

  for await (const chunk of request) {
    size += chunk.length;
    if (size > MAX_BODY_BYTES) {
      const error = new Error("Request body too large");
      error.statusCode = 413;
      throw error;
    }
    chunks.push(chunk);
  }

  return JSON.parse(Buffer.concat(chunks).toString("utf8"));
}

export function createPlannerHttpServer({
  planner,
  token = process.env.ORIDEX_AGENT_TOKEN || "",
} = {}) {
  if (typeof planner !== "function") {
    throw new TypeError("planner must be a function");
  }

  return createServer(async (request, response) => {
    try {
      if (request.method === "GET" && request.url === "/health") {
        return json(response, 200, { ok: true });
      }

      if (request.method !== "POST" || request.url !== "/v1/next-action") {
        return json(response, 404, { error: "Not found" });
      }

      if (!tokenMatches(request.headers.authorization, token)) {
        return json(response, 401, { error: "Unauthorized" });
      }

      const parsed = PlanRequestSchema.safeParse(await readJsonBody(request));
      if (!parsed.success) {
        return json(response, 400, {
          error: "Invalid request",
          issues: parsed.error.issues.map((issue) => ({
            path: issue.path.join("."),
            message: issue.message,
          })),
        });
      }

      const action = await planner(parsed.data);
      return json(response, 200, action);
    } catch (error) {
      const status = Number.isInteger(error.statusCode)
        ? error.statusCode
        : error instanceof SyntaxError
          ? 400
          : 500;
      return json(response, status, {
        error: status === 500 ? "Planner request failed" : error.message,
      });
    }
  });
}
