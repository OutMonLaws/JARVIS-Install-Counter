const SITE_ORIGIN = "https://outmonlaws.github.io";

function response(body, status = 200, origin = SITE_ORIGIN) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "access-control-allow-origin": origin,
      "access-control-allow-methods": "GET, POST, OPTIONS",
      "access-control-allow-headers": "content-type",
      "cache-control": "no-store",
      "vary": "Origin"
    }
  });
}

async function hashInstallId(value) {
  const bytes = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest), byte => byte.toString(16).padStart(2, "0")).join("");
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const origin = request.headers.get("Origin") || "";
    const allowedOrigin = origin === SITE_ORIGIN ? origin : SITE_ORIGIN;

    if (request.method === "OPTIONS") {
      if (origin && origin !== SITE_ORIGIN) return response({ error: "ORIGIN_NOT_ALLOWED" }, 403);
      return new Response(null, {
        status: 204,
        headers: {
          "access-control-allow-origin": allowedOrigin,
          "access-control-allow-methods": "GET, POST, OPTIONS",
          "access-control-allow-headers": "content-type",
          "access-control-max-age": "86400",
          "vary": "Origin"
        }
      });
    }

    if (origin && origin !== SITE_ORIGIN) return response({ error: "ORIGIN_NOT_ALLOWED" }, 403);

    if (request.method === "GET" && url.pathname === "/count") {
      const row = await env.DB.prepare("SELECT COUNT(*) AS total FROM installations").first();
      return response({ count: Number(row?.total || 0) });
    }

    if (request.method === "POST" && url.pathname === "/install") {
      let payload;
      try {
        payload = await request.json();
      } catch {
        return response({ error: "INVALID_JSON" }, 400);
      }
      const installId = payload?.install_id;
      if (typeof installId !== "string" ||
          !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(installId)) {
        return response({ error: "INVALID_INSTALL_ID" }, 400);
      }

      const installHash = await hashInstallId(installId);
      await env.DB.prepare(
        "INSERT OR IGNORE INTO installations (install_hash) VALUES (?)"
      ).bind(installHash).run();
      const row = await env.DB.prepare("SELECT COUNT(*) AS total FROM installations").first();
      return response({ accepted: true, count: Number(row?.total || 0) });
    }

    return response({ error: "NOT_FOUND" }, 404);
  }
};
