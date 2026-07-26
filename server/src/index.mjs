import "dotenv/config";
import { createPlannerHttpServer } from "./http-server.mjs";
import { createOpenAIPlanner } from "./planner.mjs";

const host = process.env.HOST || "127.0.0.1";
const port = Number.parseInt(process.env.PORT || "8787", 10);

if (!process.env.ORIDEX_AGENT_TOKEN) {
  console.warn(
    "Warning: ORIDEX_AGENT_TOKEN is empty. Set a long random token before exposing the server.",
  );
}

const server = createPlannerHttpServer({
  planner: createOpenAIPlanner(),
});

server.listen(port, host, () => {
  console.log(`Oridex Agent planner listening on http://${host}:${port}`);
});
