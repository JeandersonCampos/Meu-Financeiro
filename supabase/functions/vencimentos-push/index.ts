import webpush from "npm:web-push@3.6.7";
import { timingSafeEqual } from "node:crypto";
import { createClient } from "npm:@supabase/supabase-js@2.89.0";

const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
  { auth: { persistSession: false, autoRefreshToken: false } });
const encoder = new TextEncoder();
function endpointPermitido(endpoint: string) {
  try {
    const url = new URL(endpoint);
    const host = url.hostname;
    return url.protocol === "https:" && !url.port && !url.username && !url.password &&
      (host === "fcm.googleapis.com" || host === "updates.push.services.mozilla.com" ||
       host === "web.push.apple.com" || host.endsWith(".push.apple.com") ||
       host.endsWith(".notify.windows.com"));
  } catch {
    return false;
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response(null, { status: 405 });
  const token = req.headers.get("x-cron-token") ?? "";
  if (!/^[a-f0-9]{64}$/.test(token)) return new Response(null, { status: 401 });
  const config = await db.rpc("vencimentos_push_segredos");
  if (config.error) return new Response(null, { status: 503 });
  const segredos = Object.fromEntries(config.data.map(({ nome, valor }) => [nome, valor]));
  const esperado = segredos.financeiro_push_token;
  if (!esperado || token.length !== esperado.length ||
      !timingSafeEqual(encoder.encode(token), encoder.encode(esperado))) return new Response(null, { status: 401 });

  const chave = await db.from("vencimentos_push_config").select("chave_publica").single();
  if (chave.error || !segredos.financeiro_vapid_private) return new Response(null, { status: 503 });
  const data = new Intl.DateTimeFormat("en-CA", { timeZone: "America/Manaus", year: "numeric", month: "2-digit", day: "2-digit" });
  const partes = Object.fromEntries(data.formatToParts(new Date()).map(({ type, value }) => [type, value]));
  const dia = partes.year + "-" + partes.month.padStart(2, "0") + "-" + partes.day.padStart(2, "0");
  const inscritos = await db.rpc("vencimentos_push_pendentes", { dia });
  if (inscritos.error) return new Response(null, { status: 503 });

  let enviados = 0, falhas = 0;
  for (let i = 0; i < inscritos.data.length; i += 10) {
    await Promise.all(inscritos.data.slice(i, i + 10).map(async (d) => {
      const dispositivo = () => db.from("vencimentos_push_dispositivos");
      if (!endpointPermitido(d.endpoint)) {
        await dispositivo().delete().eq("user_id", d.user_id).eq("endpoint", d.endpoint);
        return;
      }
      try {
        await webpush.sendNotification({ endpoint: d.endpoint, keys: { p256dh: d.p256dh, auth: d.auth } },
          "vencimentos", { TTL: 3600, timeout: 4000, vapidDetails: {
            subject: "https://jeandersoncampos.github.io/Meu-Financeiro/",
            publicKey: chave.data.chave_publica, privateKey: segredos.financeiro_vapid_private
          } });
        const { error } = await dispositivo().update({ ultimo_envio: dia })
          .eq("user_id", d.user_id).eq("endpoint", d.endpoint);
        if (error) falhas++;
        else enviados++;
      } catch (e) {
        if ([404, 410].includes(e.statusCode)) {
          await dispositivo().delete().eq("user_id", d.user_id).eq("endpoint", d.endpoint);
        } else falhas++;
      }
    }));
  }
  return Response.json({ enviados, falhas });
});
