import Anthropic from "@anthropic-ai/sdk";
import { SYSTEM_PROMPT } from "./prompt";
import { TOOLS } from "./tools";

export const MODEL = "claude-opus-5-5";
export const MAX_MESSAGES = 80;
export const MAX_BODY_BYTES = 400_000;

export interface Env {
  ANTHROPIC_API_KEY: string;
  /** Jetons d'accès de l'application, séparés par des virgules (configurés comme secret). */
  APP_ACCESS_TOKENS: string;
}

/** Ce que l'application reçoit : le contenu brut (à renvoyer tel quel au tour suivant) et la raison d'arrêt. */
export interface AssistantReply {
  content: Anthropic.Beta.BetaContentBlock[];
  stop_reason: string | null;
  stop_details: unknown;
  model: string;
}

export type CreateMessage = (
  params: Anthropic.Beta.MessageCreateParamsNonStreaming,
) => Promise<Anthropic.Beta.BetaMessage>;

export class HttpError extends Error {
  constructor(readonly status: number, readonly code: string, message: string) {
    super(message);
  }
}

/** Comparaison à temps constant (pas de fuite par chronométrage). */
export function safeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const x = enc.encode(a);
  const y = enc.encode(b);
  let diff = x.length ^ y.length;
  for (let i = 0; i < Math.max(x.length, y.length); i++) diff |= (x[i] ?? 0) ^ (y[i] ?? 0);
  return diff === 0;
}

export function authenticate(header: string | null, configured: string | undefined): string {
  const tokens = (configured ?? "").split(",").map((t) => t.trim()).filter((t) => t.length >= 16);
  if (tokens.length === 0) throw new HttpError(500, "not_configured", "Serveur non configuré (APP_ACCESS_TOKENS).");
  const presented = header?.startsWith("Bearer ") ? header.slice(7).trim() : "";
  const match = tokens.find((t) => safeEqual(t, presented));
  if (!match) throw new HttpError(401, "unauthorized", "Jeton d'accès invalide.");
  return match;
}

/**
 * Validation stricte : seuls des rôles user/assistant, le premier message vient de l'utilisateur.
 * L'application ne peut ni modifier la consigne système, ni choisir le modèle, ni ajouter des outils.
 */
export function validateMessages(body: unknown): Anthropic.Beta.BetaMessageParam[] {
  if (typeof body !== "object" || body === null || !Array.isArray((body as { messages?: unknown }).messages)) {
    throw new HttpError(400, "invalid_request", "Champ « messages » manquant.");
  }
  const messages = (body as { messages: unknown[] }).messages;
  if (messages.length === 0 || messages.length > MAX_MESSAGES) {
    throw new HttpError(400, "invalid_request", `Entre 1 et ${MAX_MESSAGES} messages.`);
  }
  messages.forEach((m, i) => {
    const role = (m as { role?: unknown })?.role;
    const content = (m as { content?: unknown })?.content;
    if (role !== "user" && role !== "assistant") throw new HttpError(400, "invalid_request", `Rôle invalide au message ${i}.`);
    if (i === 0 && role !== "user") throw new HttpError(400, "invalid_request", "Le premier message doit venir de l'utilisateur.");
    if (typeof content !== "string" && !Array.isArray(content)) {
      throw new HttpError(400, "invalid_request", `Contenu invalide au message ${i}.`);
    }
  });
  return messages as Anthropic.Beta.BetaMessageParam[];
}

/** Requête envoyée à Claude : tout ce qui est stable (outils, consigne) précède la conversation, pour le cache. */
export function buildRequest(messages: Anthropic.Beta.BetaMessageParam[]): Anthropic.Beta.MessageCreateParamsNonStreaming {
  return {
    model: MODEL,
    max_tokens: 16000,
    // Effort moyen : bon équilibre pour une conversation de coaching avec outils.
    output_config: { effort: "medium" },
    system: SYSTEM_PROMPT,
    tools: TOOLS,
    tool_choice: { type: "auto" },
    cache_control: { type: "ephemeral" },
    // Si une demande est déclinée par les filtres de sécurité, l'API la relance sur un modèle de repli.
    betas: ["server-side-fallback-2026-07-01"],
    fallbacks: "default",
    messages,
  };
}

/** Limitation de débit simple par jeton (mémoire de l'instance ; compléter par les règles Cloudflare). */
export class RateLimiter {
  private hits = new Map<string, number[]>();
  constructor(private readonly perMinute: number, private readonly now: () => number = Date.now) {}

  check(key: string): void {
    const t = this.now();
    const recent = (this.hits.get(key) ?? []).filter((h) => t - h < 60_000);
    if (recent.length >= this.perMinute) {
      this.hits.set(key, recent);
      throw new HttpError(429, "rate_limited", "Trop de requêtes, réessayez dans une minute.");
    }
    recent.push(t);
    this.hits.set(key, recent);
  }
}

export async function handleAssistant(
  request: Request,
  env: Env,
  createMessage: CreateMessage,
  limiter: RateLimiter,
): Promise<AssistantReply> {
  if (request.method !== "POST") throw new HttpError(405, "method_not_allowed", "POST uniquement.");
  const token = authenticate(request.headers.get("Authorization"), env.APP_ACCESS_TOKENS);
  limiter.check(token);
  const length = Number(request.headers.get("Content-Length") ?? "0");
  if (length > MAX_BODY_BYTES) throw new HttpError(413, "too_large", "Conversation trop longue.");
  const text = await request.text();
  if (text.length > MAX_BODY_BYTES) throw new HttpError(413, "too_large", "Conversation trop longue.");
  let body: unknown;
  try {
    body = JSON.parse(text);
  } catch {
    throw new HttpError(400, "invalid_json", "JSON invalide.");
  }
  const messages = validateMessages(body);
  const response = await createMessage(buildRequest(messages));
  return {
    content: response.content,
    stop_reason: response.stop_reason,
    stop_details: response.stop_details ?? null,
    model: response.model,
  };
}

/** Traduit les erreurs de l'API en réponses sans détail interne (aucun contenu de conversation journalisé). */
export function toErrorResponse(error: unknown): Response {
  let status = 502;
  let code = "upstream_error";
  let message = "Le service d'IA est momentanément indisponible.";
  if (error instanceof HttpError) {
    status = error.status; code = error.code; message = error.message;
  } else if (error instanceof Anthropic.RateLimitError) {
    status = 429; code = "upstream_rate_limited"; message = "Service d'IA saturé, réessayez dans un moment.";
  } else if (error instanceof Anthropic.AuthenticationError) {
    status = 500; code = "upstream_auth"; message = "Clé d'API du serveur invalide.";
  } else if (error instanceof Anthropic.BadRequestError) {
    status = 400; code = "upstream_bad_request"; message = "Requête refusée par le service d'IA.";
  } else if (error instanceof Anthropic.APIConnectionError) {
    status = 504; code = "upstream_unreachable"; message = "Service d'IA injoignable.";
  }
  console.error(`assistant_error code=${code} status=${status}`);
  return Response.json({ error: { code, message } }, { status });
}
