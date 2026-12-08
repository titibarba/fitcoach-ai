import Anthropic from "@anthropic-ai/sdk";
import { type Env, RateLimiter, handleAssistant, toErrorResponse } from "./assistant";

const limiter = new RateLimiter(20);

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/health") return Response.json({ ok: true });
    if (url.pathname !== "/v1/assistant") return Response.json({ error: { code: "not_found", message: "Introuvable." } }, { status: 404 });
    try {
      // Clé fournie explicitement : dans Workers, elle vient du secret ANTHROPIC_API_KEY.
      const client = new Anthropic({ apiKey: env.ANTHROPIC_API_KEY });
      const reply = await handleAssistant(request, env, (params) => client.beta.messages.create(params), limiter);
      return Response.json(reply, { headers: { "Cache-Control": "no-store" } });
    } catch (error) {
      return toErrorResponse(error);
    }
  },
};
