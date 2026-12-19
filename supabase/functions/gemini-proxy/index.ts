// Authenticated proxy to the Gemini API. The API key never reaches the app.
// Access rules (Pro/trial + daily quota) are enforced in Postgres via consume_ai_quota().
import { createClient } from "npm:@supabase/supabase-js@2.45.4";

const ALLOWED_MODELS = new Set(["gemini-4-hydrogen", "gemini-3.5-flash-lite"]);
const MAX_BODY_BYTES = 6_000_000; // scanned exercise images are sent inline
const DAILY_LIMIT = Number(Deno.env.get("AI_DAILY_LIMIT") ?? "60");

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, content-type, apikey",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { headers: cors });
  if (req.method !== "POST") return json({ error: "METHOD_NOT_ALLOWED" }, 405);

  const auth = req.headers.get("Authorization");
  if (!auth) return json({ error: "UNAUTHENTICATED" }, 401);

  const raw = await req.text();
  if (raw.length > MAX_BODY_BYTES) return json({ error: "PAYLOAD_TOO_LARGE" }, 413);

  let body: { model?: string; request?: Record<string, unknown> };
  try { body = JSON.parse(raw); } catch { return json({ error: "BAD_JSON" }, 400); }
  if (!body.model || !ALLOWED_MODELS.has(body.model) || typeof body.request !== "object" || !body.request) {
    return json({ error: "BAD_REQUEST" }, 400);
  }

  // Run as the caller so auth.uid() inside the SQL function is the real user.
  const supabase = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: auth } },
  });
  const { data: gate, error: gateErr } = await supabase.rpc("consume_ai_quota", { p_limit: DAILY_LIMIT });
  if (gateErr) return json({ error: "GATE_FAILED" }, 500);
  if (gate === "NO_ACCESS") return json({ error: "PRO_REQUIRED" }, 403);
  if (gate === "QUOTA") return json({ error: "DAILY_QUOTA_EXCEEDED" }, 429);

  const key = Deno.env.get("GEMINI_API_KEY");
  if (!key) return json({ error: "SERVER_MISCONFIGURED" }, 500);

  const upstream = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${body.model}:generateContent`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": key },
      body: JSON.stringify(body.request),
      signal: AbortSignal.timeout(55_000),
    },
  ).catch(() => null);
  if (!upstream) return json({ error: "UPSTREAM_TIMEOUT" }, 504);

  return new Response(await upstream.text(), {
    status: upstream.status,
    headers: { ...cors, "Content-Type": "application/json" },
  });
});
