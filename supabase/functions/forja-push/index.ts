// Forja · notificaciones push de amigos (Firebase Cloud Messaging, API v1)
// La app llama esta función después de enviar o aceptar una solicitud.
// Solo avisa por filas reales de forja_friends que todavía no se han notificado,
// así que no sirve para mandar avisos a cualquiera ni repetirlos.
// Secreto necesario: FCM_SERVICE_ACCOUNT (el JSON completo de la cuenta de servicio de Firebase).
import { createClient } from "npm:@supabase/supabase-js@2.47.10";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (o: unknown, status = 200) =>
  new Response(JSON.stringify(o), { status, headers: { ...cors, "Content-Type": "application/json" } });

type SA = { client_email: string; private_key: string; project_id: string };
let sa: SA | null = null;
try { sa = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "null"); } catch { sa = null; }

const b64url = (b: Uint8Array) => btoa(String.fromCharCode(...b)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const enc = new TextEncoder();

let cached: { token: string; exp: number } | null = null;
async function googleToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cached && cached.exp - 60 > now) return cached.token;
  const head = b64url(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claim = b64url(enc.encode(JSON.stringify({
    iss: sa!.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  })));
  const pem = sa!.private_key.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(`${head}.${claim}`)));
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: `${head}.${claim}.${b64url(sig)}` }),
  });
  const j = await r.json();
  if (!r.ok || !j.access_token) throw new Error("google token: " + r.status);
  cached = { token: j.access_token, exp: now + (j.expires_in ?? 3600) };
  return cached.token;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "método no permitido" }, 405);
  if (!sa?.client_email || !sa?.private_key || !sa?.project_id) return json({ sent: 0, reason: "sin configurar" });

  const url = Deno.env.get("SUPABASE_URL")!;
  const userClient = createClient(url, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } },
  });
  const { data: { user } } = await userClient.auth.getUser();
  if (!user) return json({ error: "sin sesión" }, 401);

  const db = createClient(url, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { data: me } = await db.from("forja_profiles").select("nick").eq("user_id", user.id).maybeSingle();
  const nick = (me?.nick || "Alguien").slice(0, 20);
  const now = new Date().toISOString();

  // Se marca la fila antes de enviar: si dos llamadas llegan juntas, solo una avisa.
  const avisos: { to: string; title: string; body: string }[] = [];
  const { data: reqs } = await db.from("forja_friends").update({ req_n: now })
    .eq("a", user.id).eq("status", "pending").is("req_n", null).select("b");
  for (const r of reqs ?? []) avisos.push({ to: r.b, title: "Nueva solicitud de amistad", body: `${nick} quiere ser tu amigo en Forja` });
  const { data: accs } = await db.from("forja_friends").update({ acc_n: now })
    .eq("b", user.id).eq("status", "accepted").is("acc_n", null).select("a");
  for (const r of accs ?? []) avisos.push({ to: r.a, title: "Solicitud aceptada", body: `${nick} ahora es tu amigo en Forja. Ya pueden comparar su progreso.` });
  if (!avisos.length) return json({ sent: 0 });

  const { data: toks } = await db.from("forja_push").select("token,user_id").in("user_id", avisos.map((a) => a.to));
  if (!toks?.length) return json({ sent: 0, reason: "sin dispositivos" });

  const access = await googleToken();
  let sent = 0;
  for (const a of avisos) {
    for (const t of toks.filter((x) => x.user_id === a.to)) {
      const r = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
        method: "POST",
        headers: { Authorization: `Bearer ${access}`, "Content-Type": "application/json" },
        body: JSON.stringify({ message: { token: t.token, data: { title: a.title, body: a.body, open: "amigos" }, android: { priority: "HIGH" } } }),
      });
      if (r.ok) { sent++; continue; }
      const err = await r.text();
      // Token viejo (app desinstalada o reinstalada): se borra
      if (r.status === 404 || /UNREGISTERED|registration-token-not-registered/.test(err)) {
        await db.from("forja_push").delete().eq("token", t.token);
      }
    }
  }
  return json({ sent });
});
