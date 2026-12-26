const MAX_BODY_BYTES = 512 * 1024;
const SESSION_TTL_MS = 90 * 24 * 60 * 60 * 1000;
const DEVICE_CODE_TTL_MS = 5 * 60 * 1000;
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
    "SELECT s.user_id, u.email, s.token_hash FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.expires_at_ms > ?"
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

function normEmail(raw) {
  const e = String(raw || "").trim().toLowerCase();
  if (!e || e.length > 160 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e)) return "";
  return e;
}

async function cleanupExpired(env) {
  const now = Date.now();
  await env.DB.batch([
    env.DB.prepare("DELETE FROM device_codes WHERE expires_at_ms <= ?").bind(now),
    env.DB.prepare("DELETE FROM sessions WHERE expires_at_ms <= ?").bind(now)
  ]);
}

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") return jsonResp({ ok: true });
    const url = new URL(request.url);
    const path = url.pathname;

    try {
      if (path === "/health" && request.method === "GET") {
        return jsonResp({ ok: true, service: "quangln-tv-sync", version: "1.0.0" });
      }

      if (path === "/v1/auth/salt" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const email = normEmail(body.email);
        if (!email) return jsonResp({ error: "Email không hợp lệ" }, 400);
        const user = await env.DB.prepare("SELECT kdf_salt FROM users WHERE email = ?").bind(email).first();
        if (!user) return jsonResp({ error: "Tài khoản chưa tồn tại" }, 404);
        return jsonResp({ kdfSalt: user.kdf_salt });
      }

      if (path === "/v1/auth/register" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const email = normEmail(body.email);
        const kdfSalt = String(body.kdfSalt || "").trim();
        const authVerifier = String(body.authVerifier || "").trim();
        if (!email || !kdfSalt || !authVerifier) {
          return jsonResp({ error: "Thiếu thông tin đăng ký" }, 400);
        }
        const exists = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
        if (exists) return jsonResp({ error: "Email này đã được đăng ký" }, 409);

        const userId = crypto.randomUUID();
        const authSaltBuf = new Uint8Array(16);
        crypto.getRandomValues(authSaltBuf);
        const authSalt = bytesToB64(authSaltBuf);
        const authHash = await hashAuthVerifier(authVerifier, authSalt);
        await env.DB.prepare(
          "INSERT INTO users (id, email, kdf_salt, auth_salt, auth_hash, created_at_ms) VALUES (?, ?, ?, ?, ?, ?)"
        ).bind(userId, email, kdfSalt, authSalt, authHash, Date.now()).run();

        const token = await issueSession(env, userId);
        return jsonResp({ ok: true, email, token }, 201);
      }

      if (path === "/v1/auth/login" && request.method === "POST") {
        const body = await readBoundedJson(request);
        const email = normEmail(body.email);
        const authVerifier = String(body.authVerifier || "").trim();
        if (!email || !authVerifier) return jsonResp({ error: "Thiếu email hoặc mật khẩu" }, 400);
        const user = await env.DB.prepare(
          "SELECT id, email, auth_salt, auth_hash FROM users WHERE email = ?"
        ).bind(email).first();
        if (!user) return jsonResp({ error: "Sai email hoặc mật khẩu" }, 401);
        const candidateHash = await hashAuthVerifier(authVerifier, user.auth_salt);
        if (!timingSafeEqualStr(candidateHash, user.auth_hash)) {
          return jsonResp({ error: "Sai email hoặc mật khẩu" }, 401);
        }
        const token = await issueSession(env, user.id);
        return jsonResp({ ok: true, email: user.email, token });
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
          "UPDATE device_codes SET status = 'approved', user_id = ?, user_email = ?, issued_token = ?, wrapped_key = ?, ephemeral_pub = ?, iv = ? WHERE user_code = ?"
        ).bind(session.user_id, session.email, tvToken, wrappedKey, ephemeralPub, iv, userCode).run();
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
