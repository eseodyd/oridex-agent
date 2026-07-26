import { z } from "zod";

const boundedText = (max) => z.string().max(max);

export const RectSchema = z.object({
  left: z.number().int(),
  top: z.number().int(),
  right: z.number().int(),
  bottom: z.number().int(),
});

export const UiNodeSchema = z.object({
  id: boundedText(80),
  text: boundedText(300),
  contentDescription: boundedText(300),
  viewId: boundedText(300),
  className: boundedText(200),
  bounds: RectSchema,
  clickable: z.boolean(),
  editable: z.boolean(),
  scrollable: z.boolean(),
  enabled: z.boolean(),
  password: z.boolean(),
});

export const InstalledAppSchema = z.object({
  label: boundedText(120),
  packageName: boundedText(220),
});

export const HistoryItemSchema = z.object({
  step: z.number().int().min(0).max(20),
  action: boundedText(40),
  summary: boundedText(300),
  result: boundedText(300),
});

export const PlanRequestSchema = z.object({
  sessionId: boundedText(120),
  goal: boundedText(2_000),
  step: z.number().int().min(0).max(20),
  screen: z.object({
    packageName: boundedText(220),
    width: z.number().int().positive().max(10_000),
    height: z.number().int().positive().max(10_000),
    nodes: z.array(UiNodeSchema).max(220),
  }),
  installedApps: z.array(InstalledAppSchema).max(250),
  history: z.array(HistoryItemSchema).max(20),
});

// Every field is required and nullable where it is not used. This shape maps
// cleanly to OpenAI Structured Outputs without optional-property ambiguity.
export const AgentActionSchema = z.object({
  action: z.enum([
    "open_app",
    "tap",
    "type_text",
    "scroll",
    "back",
    "home",
    "wait",
    "finish",
    "fail",
  ]),
  targetNodeId: z.string().max(80).nullable(),
  text: z.string().max(1_000).nullable(),
  packageName: z.string().max(220).nullable(),
  direction: z.enum(["up", "down"]).nullable(),
  summary: z.string().min(1).max(300),
  finalMessage: z.string().max(500).nullable(),
});

export function normalizeAction(action, request) {
  const nodeIds = new Set(request.screen.nodes.map((node) => node.id));
  const packageNames = new Set(
    request.installedApps.map((app) => app.packageName),
  );

  if (action.action === "tap" || action.action === "type_text") {
    if (!action.targetNodeId || !nodeIds.has(action.targetNodeId)) {
      return {
        action: "wait",
        targetNodeId: null,
        text: null,
        packageName: null,
        direction: null,
        summary: "화면이 변경되어 대상 요소를 다시 확인합니다.",
        finalMessage: null,
      };
    }
  }

  if (action.action === "type_text") {
    const node = request.screen.nodes.find(
      (candidate) => candidate.id === action.targetNodeId,
    );
    if (!node?.editable || node.password || action.text == null) {
      return {
        action: "fail",
        targetNodeId: null,
        text: null,
        packageName: null,
        direction: null,
        summary: "비밀번호 또는 편집 불가능한 필드에는 자동 입력하지 않습니다.",
        finalMessage: "안전 정책 때문에 해당 입력을 중단했습니다.",
      };
    }
  }

  if (action.action === "open_app") {
    if (!action.packageName || !packageNames.has(action.packageName)) {
      return {
        action: "fail",
        targetNodeId: null,
        text: null,
        packageName: null,
        direction: null,
        summary: "설치된 앱 목록에서 실행 대상을 찾지 못했습니다.",
        finalMessage: "요청한 앱을 찾지 못했습니다.",
      };
    }
  }

  if (action.action === "scroll" && !action.direction) {
    return { ...action, direction: "down" };
  }

  return action;
}
