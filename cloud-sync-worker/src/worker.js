const MAX_BODY_BYTES = 512 * 1024;
const SESSION_TTL_MS = 90 * 24 * 60 * 60 * 1000;
const DEVICE_CODE_TTL_MS = 5 * 60 * 1000;
const GOOGLE_EXCHANGE_TTL_MS = 2 * 60 * 1000;
const AUTH_PBKDF2_ITERS = 100000;
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function jsonResp(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS"
    }
  });
}

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function htmlResp(title, message, redirectUrl = "", status = 200) {
  const safeTitle = escapeHtml(title);
  const safeMsg = escapeHtml(message);
  const safeUrl = escapeHtml(redirectUrl);
  const redirectBlock = redirectUrl
    ? `<script>setTimeout(function(){ window.location.href = ${JSON.stringify(redirectUrl)}; }, 120);</script>
       <a class="btn" href="${safeUrl}">Mở lại QUANGLN TV</a>`
    : "";
  const html = `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${safeTitle}</title>
  <style>
    body{margin:0;background:#040914;color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:20px;box-sizing:border-box}
    .card{max-width:440px;width:100%;background:#0d1628;border:1px solid #1e2d45;border-radius:18px;padding:24px;text-align:center}
    h1{margin:0 0 10px;font-size:19px;color:#22d3ee}
    p{margin:0 0 18px;font-size:14px;line-height:1.55;color:#cbd5e1}
    .btn{display:inline-block;background:#22d3ee;color:#03111e;text-decoration:none;font-weight:700;font-size:14px;padding:11px 22px;border-radius:999px}
  </style>
</head>
<body>
  <div class="card">
    <h1>${safeTitle}</h1>
    <p>${safeMsg}</p>
    ${redirectBlock}
  </div>
</body>
</html>`;
  return new Response(html, {
    status,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

function bytesToB64(bytes) {
  let s = "";
  for (let i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
  return btoa(s);
}

function b64ToBytes(b64) {
  const bin = atob(b64.trim());
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function randomB64(len = 24) {
  const buf = new Uint8Array(len);
  crypto.getRandomValues(buf);
  return bytesToB64(buf).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function randomUserCode(len = 6) {
  const buf = new Uint8Array(len);
  crypto.getRandomValues(buf);
  let out = "";
  for (let i = 0; i < len; i++) out += CODE_ALPHABET[buf[i] % CODE_ALPHABET.length];
  return out;
}

async function sha256Hex(str) {
  const data = new TextEncoder().encode(str);
  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", data));
  return Array.from(digest).map(b => b.toString(16).padStart(2, "0")).join("");
}

async function hashAuthVerifier(verifierB64, authSaltB64) {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(verifierB64),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", hash: "SHA-256", salt: b64ToBytes(authSaltB64), iterations: AUTH_PBKDF2_ITERS },
    key,
    256
  );
  return bytesToB64(new Uint8Array(bits));
}

function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

async function readBoundedJson(request) {
  const cl = Number(request.headers.get("content-length") || "0");
  if (cl > MAX_BODY_BYTES) throw new Error("PAYLOAD_TOO_LARGE");
  const reader = request.body?.getReader();
  if (!reader) return {};
  const chunks = [];
  let total = 0;
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    total += value.byteLength;
    if (total > MAX_BODY_BYTES) throw new Error("PAYLOAD_TOO_LARGE");
    chunks.push(value);
  }
  if (total === 0) return {};
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const c of chunks) {
    merged.set(c, offset);
    offset += c.byteLength;
  }
  return JSON.parse(new TextDecoder().decode(merged));
}

async function requireAuth(request, env) {
  const hdr = request.headers.get("Authorization") || "";
  const token = hdr.startsWith("Bearer ") ? hdr.slice(7).trim() : "";
  if (!token) return null;
  const tokenHash = await sha256Hex(token);
  const now = Date.now();
  const row = await env.DB.prepare(
    "SELECT s.user_id, u.email, u.auth_provider, u.display_name, u.e2ee_mode, u.kdf_salt, u.auth_salt, u.auth_hash, s.token_hash " +
    "FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.expires_at_ms > ?"
  ).bind(tokenHash, now).first();
  return row || null;
}

async function issueSession(env, userId) {
  const token = randomB64(32);
  const tokenHash = await sha256Hex(token);
  const now = Date.now();
  await env.DB.prepare(
    "INSERT INTO sessions (token_hash, user_id, created_at_ms, expires_at_ms) VALUES (?, ?, ?, ?)"
  ).bind(tokenHash, userId, now, now + SESSION_TTL_MS).run();
  return token;
}

function normIdentifier(raw) {
  const trimmed = String(raw || "").trim();
  if (!trimmed || trimmed.length > 160) return null;
  if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmed)) {
    return { id: trimmed.toLowerCase(), kind: "password" };
  }
  const digits = trimmed.replace(/[\s.\-()]/g, "");
  if (/^0\d{8,10}$/.test(digits)) {
    return { id: "+84" + digits.slice(1), kind: "phone" };
  }
  if (/^84\d{8,10}$/.test(digits)) {
    return { id: "+" + digits, kind: "phone" };
  }
  if (/^\+\d{8,15}$/.test(digits)) {
    return { id: digits, kind: "phone" };
  }
  return null;
}

async function cleanupExpired(env) {
  const now = Date.now();
  await env.DB.batch([
    env.DB.prepare("DELETE FROM device_codes WHERE expires_at_ms <= ?").bind(now),
    env.DB.prepare("DELETE FROM sessions WHERE expires_at_ms <= ?").bind(now),
    env.DB.prepare("DELETE FROM google_exchanges WHERE expires_at_ms <= ?").bind(now)
  ]);
}

function hasGoogleConfig(env) {
  return Boolean(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_SECRET);
}

function buildDeepLink(params) {
  const qs = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && String(v) !== "") qs.set(k, String(v));
  }
  return `quanglntv://auth/google?${qs.toString()}`;
}

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") return jsonResp({ ok: true });
    const url = new URL(request.url);
    const path = url.pathname;

    try {
      if (path === "/health" && request.method === "GET") {
        return jsonResp({
          ok: true,
          service: "quangln-tv-sync",
          version: "1.1.0",
          google: hasGoogleConfig(env)
        });
      }

      if (path === "/v1/auth/providers" && request.method === "GET") {
        return jsonResp({
          google: hasGoogleConfig(env),
          phone: true,
          email: true
        });
      }

      if (path === "/v1/auth/google/start" && request.method === "GET") {
        const state = String(url.searchParams.get("state") || "").trim();
        if (!hasGoogleConfig(env)) {
          const backUrl = buildDeepLink({ error: "google_not_configured", state });
          return htmlResp(
            "Chưa cấu hình Google OAuth",
            "Máy chủ đồng bộ chưa được gắn GOOGLE_CLIENT_ID và GOOGLE_CLIENT_SECRET miễn phí. Hãy cấu hình 2 secret trên Cloudflare Worker hoặc quay lại đăng nhập bằng Email / SĐT (+84).",
            backUrl,
            503
          );
        }
        const redirectUri = `${url.origin}/v1/auth/google/callback`;
        const authParams = new URLSearchParams({
          client_id: String(env.GOOGLE_CLIENT_ID),
          redirect_uri: redirectUri,
          response_type: "code",
          scope: "openid email profile",
          prompt: "select_account",
          state
        });
        return Response.redirect(`https://accounts.google.com/o/oauth2/v2/auth?${authParams.toString()}`, 302);
      }

      if (path === "/v1/auth/google/callback" && request.method === "GET") {
        const state = String(url.searchParams.get("state") || "").trim();
        const oauthErr = String(url.searchParams.get("error") || "").trim();
        if (oauthErr) {
          return htmlResp(
            "Đã hủy đăng nhập Google",
            "Bạn đã hủy hoặc từ chối quyền đăng nhập Google. Bấm nút bên dưới để quay lại QUANGLN TV.",
            buildDeepLink({ error: oauthErr, state })
          );
        }
        if (!hasGoogleConfig(env)) {
          return htmlResp(
            "Chưa cấu hình Google OAuth",
            "Thiếu secret Google OAuth trên Worker.",
            buildDeepLink({ error: "google_not_configured", state }),
            503
          );
        }
        const code = String(url.searchParams.get("code") || "").trim();
        if (!code) {
          return htmlResp(
            "Thiếu mã xác thực Google",
            "Không nhận được mã ủy quyền từ Google.",
            buildDeepLink({ error: "missing_code", state }),
            400
          );
        }
        const redirectUri = `${url.origin}/v1/auth/google/callback`;
        const tokenResp = await fetch("https://oauth2.googleapis.com/token", {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: new URLSearchParams({
            code,
            client_id: String(env.GOOGLE_CLIENT_ID),
            client_secret: String(env.GOOGLE_CLIENT_SECRET),
            redirect_uri: redirectUri,
            grant_type: "authorization_code"
          }).toString()
        });
        const tokenData = await tokenResp.json().catch(() => ({}));
        if (!tokenResp.ok || !tokenData.access_token) {
          return htmlResp(
            "Không xác thực được Google",
            "Google từ chối mã đăng nhập. Vui lòng thử lại trong QUANGLN TV.",
            buildDeepLink({ error: "token_exchange_failed", state }),
            401
          );
        }
        const infoResp = await fetch("https://openidconnect.googleapis.com/v1/userinfo", {
          headers: { Authorization: `Bearer ${tokenData.access_token}` }
        });
        const info = await infoResp.json().catch(() => ({}));
        const sub = String(info.sub || "").trim();
        const emailNorm = normIdentifier(info.email);
        const displayName = String(info.name || "").trim().slice(0, 80);
        if (!sub || !emailNorm) {
          return htmlResp(
            "Thiếu thông tin Google",
            "Không đọc được email từ tài khoản Google.",
            buildDeepLink({ error: "missing_profile", state }),
            400
          );
        }

        let user = await env.DB.prepare(
          "SELECT id, email, auth_provider, display_name, e2ee_mode, kdf_salt, quick_e2ee_key FROM users WHERE google_sub = ?"
        ).bind(sub).first();
        let isNewUser = 0;

        if (!user) {
          user = await env.DB.prepare(
            "SELECT id, email, auth_provider, display_name, e2ee_mode, kdf_salt, quick_e2ee_key FROM users WHERE email = ?"
          ).bind(emailNorm.id).first();
          if (user) {
            await env.DB.prepare(
              "UPDATE users SET google_sub = ?, display_name = COALESCE(NULLIF(?, ''), display_name) WHERE id = ?"
            ).bind(sub, displayName, user.id).run();
            user.display_name = displayName || user.display_name || "";
          } else {
            const userId = crypto.randomUUID();
            await env.DB.prepare(
              "INSERT INTO users (id, email, kdf_salt, auth_salt, auth_hash, created_at_ms, auth_provider, google_sub, display_name, e2ee_mode, quick_e2ee_key) " +
              "VALUES (?, ?, '', '', '', ?, 'google', ?, ?, '', '')"
            ).bind(userId, emailNorm.id, Date.now(), sub, displayName).run();
            user = {
              id: userId,
              email: emailNorm.id,
              auth_provider: "google",
              display_name: displayName,
              e2ee_mode: "",
              kdf_salt: "",
              quick_e2ee_key: ""
            };
            isNewUser = 1;
          }
        } else if (displayName && displayName !== user.display_name) {
          await env.DB.prepare("UPDATE users SET display_name = ? WHERE id = ?").bind(displayName, user.id).run();
          user.display_name = displayName;
        }

        const sessionToken = await issueSession(env, user.id);
        const exchangeCode = randomB64(24);
        await env.DB.prepare(
          "INSERT INTO google_exchanges (exchange_code, user_id, email, display_name, is_new_user, e2ee_mode, kdf_salt, quick_e2ee_key, token, expires_at_ms) " +
          "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        ).bind(
          exchangeCode,
          user.id,
          user.email,
          user.display_name || displayName,
          isNewUser,
          user.e2ee_mode || "",
          user.kdf_salt || "",
          user.quick_e2ee_key || "",
          sessionToken,
          Date.now() + GOOGLE_EXCHANGE_TTL_MS
        ).run();
        ctx.waitUntil(cleanupExpired(env));

        const deepLink = buildDeepLink({ code: exchangeCode, state });
        return htmlResp(
          "Đăng nhập Google thành công",
          "Đang quay lại ứng dụng QUANGLN TV để hoàn tất đồng bộ E2EE...",
          deepLink
        );
      }

      if (path === "/v1/auth/google/complete" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const exchangeCode = String(body.exchangeCode || "").trim();
        if (!exchangeCode) return jsonResp({ error: "Thiếu mã trao đổi Google" }, 400);
        const row = await env.DB.prepare(
          "SELECT * FROM google_exchanges WHERE exchange_code = ? AND expires_at_ms > ?"
        ).bind(exchangeCode, Date.now()).first();
        if (!row) return jsonResp({ error: "Phiên đăng nhập Google đã hết hạn, vui lòng thử lại" }, 404);
        await env.DB.prepare("DELETE FROM google_exchanges WHERE exchange_code = ?").bind(exchangeCode).run();
        return jsonResp({
          ok: true,
          email: row.email,
          displayName: row.display_name || "",
          authProvider: "google",
          token: row.token,
          isNewUser: Boolean(row.is_new_user),
          e2eeMode: row.e2ee_mode || "",
          kdfSalt: row.kdf_salt || "",
          quickE2eeKey: row.quick_e2ee_key || ""
        });
      }

      if (path === "/v1/auth/e2ee-setup" && request.method === "POST") {
        const session = await requireAuth(request, env);
        if (!session) return jsonResp({ error: "Chưa đăng nhập" }, 401);
        const body = await readBoundedJson(request);
        const mode = String(body.mode || "").trim().toLowerCase();
        if (mode === "pin") {
          const kdfSalt = String(body.kdfSalt || "").trim();
          const pinVerifier = String(body.pinVerifier || "").trim();
          if (!kdfSalt || !pinVerifier) {
            return jsonResp({ error: "Thiếu thông tin mã PIN đồng bộ 6 số" }, 400);
          }
          const authSaltBuf = new Uint8Array(16);
          crypto.getRandomValues(authSaltBuf);
          const authSalt = bytesToB64(authSaltBuf);
          const authHash = await hashAuthVerifier(pinVerifier, authSalt);
          await env.DB.prepare(
            "UPDATE users SET e2ee_mode = 'pin', kdf_salt = ?, auth_salt = ?, auth_hash = ?, quick_e2ee_key = '' WHERE id = ?"
          ).bind(kdfSalt, authSalt, authHash, session.user_id).run();
          return jsonResp({ ok: true, e2eeMode: "pin" });
        }
        if (mode === "quick") {
          const quickE2eeKey = String(body.quickE2eeKey || "").trim();
          if (quickE2eeKey.length < 32 || quickE2eeKey.length > 64) {
            return jsonResp({ error: "Khóa đồng bộ nhanh không hợp lệ" }, 400);
          }
          await env.DB.prepare(
            "UPDATE users SET e2ee_mode = 'quick', quick_e2ee_key = ? WHERE id = ?"
          ).bind(quickE2eeKey, session.user_id).run();
          return jsonResp({ ok: true, e2eeMode: "quick" });
        }
        return jsonResp({ error: "Chế độ E2EE không hợp lệ" }, 400);
      }

      if (path === "/v1/auth/pin/verify" && request.method === "POST") {
        const session = await requireAuth(request, env);
        if (!session) return jsonResp({ error: "Chưa đăng nhập" }, 401);
        const body = await readBoundedJson(request);
        const pinVerifier = String(body.pinVerifier || "").trim();
        if (!pinVerifier || !session.auth_salt || !session.auth_hash) {
          return jsonResp({ error: "Tài khoản chưa thiết lập mã PIN đồng bộ" }, 400);
        }
        const candidateHash = await hashAuthVerifier(pinVerifier, session.auth_salt);
        if (!timingSafeEqualStr(candidateHash, session.auth_hash)) {
          return jsonResp({ error: "Mã PIN đồng bộ 6 số không đúng" }, 401);
        }
        return jsonResp({ ok: true });
      }

      if (path === "/v1/auth/salt" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const parsed = normIdentifier(body.identifier || body.email);
        if (!parsed) return jsonResp({ error: "Email hoặc Số điện thoại không hợp lệ" }, 400);
        const user = await env.DB.prepare(
          "SELECT kdf_salt, auth_provider, e2ee_mode FROM users WHERE email = ?"
        ).bind(parsed.id).first();
        if (!user) return jsonResp({ error: "Tài khoản chưa tồn tại" }, 404);
        if (!user.kdf_salt) {
          return jsonResp({ error: "Tài khoản này đăng nhập bằng Google, hãy bấm Tiếp tục với Google" }, 400);
        }
        return jsonResp({
          kdfSalt: user.kdf_salt,
          identifier: parsed.id,
          authProvider: user.auth_provider || parsed.kind,
          e2eeMode: user.e2ee_mode || "password"
        });
      }

      if (path === "/v1/auth/register" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const parsed = normIdentifier(body.identifier || body.email);
        const kdfSalt = String(body.kdfSalt || "").trim();
        const authVerifier = String(body.authVerifier || "").trim();
        if (!parsed || !kdfSalt || !authVerifier) {
          return jsonResp({ error: "Thiếu thông tin đăng ký (Email/SĐT hoặc mật khẩu)" }, 400);
        }
        const exists = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(parsed.id).first();
        if (exists) {
          const label = parsed.kind === "phone" ? "Số điện thoại" : "Email";
          return jsonResp({ error: `${label} này đã được đăng ký` }, 409);
        }

        const userId = crypto.randomUUID();
        const authSaltBuf = new Uint8Array(16);
        crypto.getRandomValues(authSaltBuf);
        const authSalt = bytesToB64(authSaltBuf);
        const authHash = await hashAuthVerifier(authVerifier, authSalt);
        await env.DB.prepare(
          "INSERT INTO users (id, email, kdf_salt, auth_salt, auth_hash, created_at_ms, auth_provider, display_name, e2ee_mode, quick_e2ee_key) " +
          "VALUES (?, ?, ?, ?, ?, ?, ?, '', 'password', '')"
        ).bind(userId, parsed.id, kdfSalt, authSalt, authHash, Date.now(), parsed.kind).run();

        const token = await issueSession(env, userId);
        return jsonResp({
          ok: true,
          email: parsed.id,
          authProvider: parsed.kind,
          displayName: "",
          e2eeMode: "password",
          token
        }, 201);
      }

      if (path === "/v1/auth/login" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const parsed = normIdentifier(body.identifier || body.email);
        const authVerifier = String(body.authVerifier || "").trim();
        if (!parsed || !authVerifier) return jsonResp({ error: "Thiếu Email/SĐT hoặc mật khẩu" }, 400);
        const user = await env.DB.prepare(
          "SELECT id, email, auth_salt, auth_hash, auth_provider, display_name, e2ee_mode FROM users WHERE email = ?"
        ).bind(parsed.id).first();
        if (!user || !user.auth_salt || !user.auth_hash) {
          return jsonResp({ error: "Sai tài khoản hoặc mật khẩu" }, 401);
        }
        const candidateHash = await hashAuthVerifier(authVerifier, user.auth_salt);
        if (!timingSafeEqualStr(candidateHash, user.auth_hash)) {
          return jsonResp({ error: "Sai tài khoản hoặc mật khẩu" }, 401);
        }
        const token = await issueSession(env, user.id);
        return jsonResp({
          ok: true,
          email: user.email,
          authProvider: user.auth_provider || parsed.kind,
          displayName: user.display_name || "",
          e2eeMode: user.e2ee_mode || "password",
          token
        });
      }

      if (path === "/v1/auth/logout" && request.method === "POST") {
        const session = await requireAuth(request, env);
        if (session) {
          await env.DB.prepare("DELETE FROM sessions WHERE token_hash = ?").bind(session.token_hash).run();
        }
        return jsonResp({ ok: true });
      }

      if (path === "/v1/sync/pull" && request.method === "GET") {
        const session = await requireAuth(request, env);
        if (!session) return jsonResp({ error: "Chưa đăng nhập" }, 401);
        const row = await env.DB.prepare(
          "SELECT revision, ciphertext, iv, updated_at_ms FROM sync_blobs WHERE user_id = ?"
        ).bind(session.user_id).first();
        if (!row) return jsonResp({ exists: false, revision: 0, ciphertext: "", iv: "", updatedAtMs: 0 });
        return jsonResp({
          exists: true,
          revision: row.revision,
          ciphertext: row.ciphertext,
          iv: row.iv,
          updatedAtMs: row.updated_at_ms
        });
      }

      if (path === "/v1/sync/push" && request.method === "POST") {
        const session = await requireAuth(request, env);
        if (!session) return jsonResp({ error: "Chưa đăng nhập" }, 401);
        const body = await readBoundedJson(request);
        const ciphertext = String(body.ciphertext || "");
        const iv = String(body.iv || "");
        const baseRevision = Number(body.baseRevision || 0);
        if (!ciphertext || !iv) return jsonResp({ error: "Dữ liệu mã hóa không hợp lệ" }, 400);

        const cur = await env.DB.prepare(
          "SELECT revision FROM sync_blobs WHERE user_id = ?"
        ).bind(session.user_id).first();
        const curRev = cur ? Number(cur.revision) : 0;
        if (baseRevision > 0 && baseRevision !== curRev) {
          return jsonResp({ error: "Xung đột phiên bản", revision: curRev }, 409);
        }
        const nextRev = curRev + 1;
        const now = Date.now();
        await env.DB.prepare(
          "INSERT INTO sync_blobs (user_id, revision, ciphertext, iv, updated_at_ms) VALUES (?, ?, ?, ?, ?) " +
          "ON CONFLICT(user_id) DO UPDATE SET revision = excluded.revision, ciphertext = excluded.ciphertext, iv = excluded.iv, updated_at_ms = excluded.updated_at_ms"
        ).bind(session.user_id, nextRev, ciphertext, iv, now).run();
        return jsonResp({ ok: true, revision: nextRev, updatedAtMs: now });
      }

      if (path === "/v1/device/start" && request.method === "POST") {
        ctx.waitUntil(cleanupExpired(env));
        const body = await readBoundedJson(request);
        const tvPublicKey = String(body.tvPublicKey || "").trim();
        if (!tvPublicKey || tvPublicKey.length > 512) {
          return jsonResp({ error: "Khóa công khai TV không hợp lệ" }, 400);
        }
        let userCode = "";
        for (let i = 0; i < 6; i++) {
          const candidate = randomUserCode(6);
          const taken = await env.DB.prepare("SELECT user_code FROM device_codes WHERE user_code = ?").bind(candidate).first();
          if (!taken) { userCode = candidate; break; }
        }
        if (!userCode) return jsonResp({ error: "Không tạo được mã ghép nối" }, 503);
        const pollSecret = randomB64(24);
        const pollSecretHash = await sha256Hex(pollSecret);
        const expiresAtMs = Date.now() + DEVICE_CODE_TTL_MS;
        await env.DB.prepare(
          "INSERT INTO device_codes (user_code, poll_secret_hash, tv_public_key, status, expires_at_ms) VALUES (?, ?, ?, 'pending', ?)"
        ).bind(userCode, pollSecretHash, tvPublicKey, expiresAtMs).run();
        return jsonResp({ userCode, pollSecret, expiresAtMs });
      }

      if (path === "/v1/device/info" && request.method === "GET") {
        const userCode = String(url.searchParams.get("code") || "").trim().toUpperCase();
        if (userCode.length !== 6) return jsonResp({ error: "Mã TV phải gồm 6 ký tự" }, 400);
        const row = await env.DB.prepare(
          "SELECT user_code, tv_public_key, status, expires_at_ms FROM device_codes WHERE user_code = ? AND expires_at_ms > ?"
        ).bind(userCode, Date.now()).first();
        if (!row || row.status !== "pending") return jsonResp({ error: "Mã TV không tồn tại hoặc đã hết hạn" }, 404);
        return jsonResp({ userCode: row.user_code, tvPublicKey: row.tv_public_key, expiresAtMs: row.expires_at_ms });
      }

      if (path === "/v1/device/approve" && request.method === "POST") {
        const session = await requireAuth(request, env);
        if (!session) return jsonResp({ error: "Hãy đăng nhập tài khoản đám mây trên điện thoại trước" }, 401);
        const body = await readBoundedJson(request);
        const userCode = String(body.userCode || "").trim().toUpperCase();
        const wrappedKey = String(body.wrappedKey || "").trim();
        const ephemeralPub = String(body.ephemeralPub || "").trim();
        const iv = String(body.iv || "").trim();
        if (userCode.length !== 6 || !wrappedKey || !ephemeralPub || !iv) {
          return jsonResp({ error: "Thiếu dữ liệu xác nhận TV" }, 400);
        }
        const row = await env.DB.prepare(
          "SELECT user_code, status, expires_at_ms FROM device_codes WHERE user_code = ? AND expires_at_ms > ?"
        ).bind(userCode, Date.now()).first();
        if (!row || row.status !== "pending") return jsonResp({ error: "Mã TV không hợp lệ hoặc đã hết hạn" }, 404);
        const tvToken = await issueSession(env, session.user_id);
        await env.DB.prepare(
          "UPDATE device_codes SET status = 'approved', user_id = ?, user_email = ?, issued_token = ?, wrapped_key = ?, ephemeral_pub = ?, iv = ?, " +
          "auth_provider = ?, display_name = ?, e2ee_mode = ? WHERE user_code = ?"
        ).bind(
          session.user_id,
          session.email,
          tvToken,
          wrappedKey,
          ephemeralPub,
          iv,
          session.auth_provider || "password",
          session.display_name || "",
          session.e2ee_mode || "password",
          userCode
        ).run();
        return jsonResp({ ok: true });
      }

      if (path === "/v1/device/poll" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const userCode = String(body.userCode || "").trim().toUpperCase();
        const pollSecret = String(body.pollSecret || "").trim();
        if (userCode.length !== 6 || !pollSecret) return jsonResp({ error: "Thiếu thông tin kiểm tra" }, 400);
        const row = await env.DB.prepare(
          "SELECT * FROM device_codes WHERE user_code = ? AND expires_at_ms > ?"
        ).bind(userCode, Date.now()).first();
        if (!row) return jsonResp({ error: "Mã TV đã hết hạn" }, 404);
        const hash = await sha256Hex(pollSecret);
        if (!timingSafeEqualStr(hash, row.poll_secret_hash)) {
          return jsonResp({ error: "Không có quyền truy cập mã này" }, 403);
        }
        if (row.status !== "approved") return jsonResp({ status: "pending" });
        await env.DB.prepare("DELETE FROM device_codes WHERE user_code = ?").bind(userCode).run();
        return jsonResp({
          status: "approved",
          email: row.user_email,
          authProvider: row.auth_provider || "password",
          displayName: row.display_name || "",
          e2eeMode: row.e2ee_mode || "password",
          token: row.issued_token,
          wrappedKey: row.wrapped_key,
          ephemeralPub: row.ephemeral_pub,
          iv: row.iv
        });
      }

      return jsonResp({ error: "Not found" }, 404);
    } catch (err) {
      if (String(err?.message) === "PAYLOAD_TOO_LARGE") {
        return jsonResp({ error: "Dữ liệu vượt quá giới hạn 512 KB" }, 413);
      }
      return jsonResp({ error: "Lỗi máy chủ nội bộ" }, 500);
    }
  }
};
