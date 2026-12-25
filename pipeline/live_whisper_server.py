"""Local LAN Whisper + Optional Ollama Cinema Translator server for QUANGLN TV (0 API key).

Requirements (install once on your PC/NAS):
    pip install faster-whisper

Optional zero-API local cinema LLM translation (via Ollama running on the same PC/NAS):
    ollama pull qwen2.5:3b
    python pipeline/live_whisper_server.py --port 8790 --model small --ollama-model qwen2.5:3b

Usage (ASR only):
    python pipeline/live_whisper_server.py --port 8790 --model small
"""

import argparse
import io
import json
import re
import threading
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

try:
    from faster_whisper import WhisperModel
except ImportError as exc:  # pragma: no cover
    raise SystemExit(
        "Chua cai faster-whisper. Hay chay: pip install faster-whisper"
    ) from exc


def parse_multipart_audio(content_type: str, body: bytes) -> tuple[bytes, str | None]:
    match = re.search(r"boundary=([^\s;]+)", content_type)
    if not match:
        return body, None
    boundary = match.group(1).strip('"').encode("utf-8")
    parts = body.split(b"--" + boundary)
    wav_bytes = b""
    language = None
    for part in parts:
        if b"\r\n\r\n" not in part:
            continue
        header_raw, payload = part.split(b"\r\n\r\n", 1)
        payload = payload.rstrip(b"\r\n--")
        header = header_raw.decode("utf-8", errors="ignore")
        if 'name="file"' in header or "chunk.wav" in header:
            wav_bytes = payload
        elif 'name="language"' in header:
            val = payload.decode("utf-8", errors="ignore").strip()
            if val and val.lower() != "auto":
                language = val
    return wav_bytes, language


def parse_numbered_lines(raw_text: str, expected_count: int) -> list[str] | None:
    if expected_count <= 0 or not raw_text.strip():
        return None
    text = raw_text.strip()
    for prefix_fmt in (lambda i: f"[#{i}]", lambda i: f"[{i}]", lambda i: f"{i})"):
        out = []
        ok = True
        for i in range(expected_count):
            marker = prefix_fmt(i)
            start = text.find(marker)
            if start < 0:
                ok = False
                break
            c_start = start + len(marker)
            end = text.find(prefix_fmt(i + 1), c_start) if i < expected_count - 1 else len(text)
            if end < c_start:
                ok = False
                break
            val = text[c_start:end].strip()
            if not val:
                ok = False
                break
            out.append(val)
        if ok and len(out) == expected_count:
            return out
    if expected_count == 1:
        single = re.sub(r"^(?:\[#?0\]|0[.):]|-\s*)", "", text).strip()
        if single:
            return [single]
    return None


def translate_via_ollama(
    ollama_url: str,
    ollama_model: str,
    lines: list[str],
    context: list[str],
    genre: str,
    emotions: list[str],
    movie: str,
) -> list[str] | None:
    genre_map = {
        "ANCIENT_WUXIA": "cổ trang/kiếm hiệp (ta/ngươi/huynh/đệ/tại hạ/các hạ)",
        "ANIME_SCHOOL": "anime/hoạt hình (tự nhiên, trẻ trung)",
        "ACTION_CRIME": "hành động/hình sự (dứt khoát, căng thẳng)",
        "DOCUMENTARY": "tài liệu/tin tức (chuẩn xác, trung lập)",
        "MODERN_DRAMA": "phim hiện đại (tự nhiên, giàu cảm xúc)",
    }
    g_desc = genre_map.get(genre, genre_map["MODERN_DRAMA"])
    parts = [f"Bạn là biên dịch viên phụ đề điện ảnh chuyên nghiệp (thể loại: {g_desc})."]
    if movie:
        parts.append(f"Phim/Kênh: {movie[:60]}")
    if context:
        parts.append("Mạch thoại trước:\n" + "\n".join(f"- {c[:120]}" for c in context[-3:]))
    parts.append(
        "CHỈ trả về đúng định dạng [#i] <câu tiếng Việt tự nhiên, sát nghĩa, đúng xưng hô>, không giải thích:"
    )
    for idx, line in enumerate(lines):
        emo = emotions[idx] if idx < len(emotions) else ""
        tag = f"({emo}) " if emo else ""
        parts.append(f"[#{idx}] {tag}{line}")
    prompt = "\n".join(parts)

    endpoint = ollama_url.rstrip("/") + "/api/chat"
    payload = json.dumps(
        {
            "model": ollama_model,
            "stream": False,
            "options": {"temperature": 0.2},
            "messages": [{"role": "user", "content": prompt}],
        },
        ensure_ascii=False,
    ).encode("utf-8")
    req = urllib.request.Request(
        endpoint,
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            content = data.get("message", {}).get("content", "")
            return parse_numbered_lines(content, len(lines))
    except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
        return None


def main() -> None:
    parser = argparse.ArgumentParser(description="QUANGLN TV LAN Whisper + Ollama Server")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8790)
    parser.add_argument("--model", default="small")
    parser.add_argument("--device", default="auto")
    parser.add_argument("--ollama-url", default="http://127.0.0.1:11434")
    parser.add_argument("--ollama-model", default="")
    args = parser.parse_args()

    print(f"Loading faster-whisper '{args.model}' on device='{args.device}'...")
    model = WhisperModel(args.model, device=args.device, compute_type="int8")
    model_lock = threading.Lock()
    max_body_bytes = 16 * 1024 * 1024
    ollama_model = args.ollama_model.strip()
    if ollama_model:
        print(f"Ollama local cinema translator enabled: '{ollama_model}' @ {args.ollama_url}")

    class Handler(BaseHTTPRequestHandler):
        def _send_json(self, code: int, obj: dict) -> None:
            resp = json.dumps(obj, ensure_ascii=False).encode("utf-8")
            self.send_response(code)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Content-Length", str(len(resp)))
            self.end_headers()
            self.wfile.write(resp)

        def do_OPTIONS(self) -> None:
            self.send_response(204)
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Access-Control-Allow-Headers", "Content-Type")
            self.end_headers()

        def do_GET(self) -> None:
            if self.path.startswith("/health"):
                self._send_json(
                    200,
                    {
                        "ok": True,
                        "asrModel": args.model,
                        "ollamaModel": ollama_model,
                        "translateReady": bool(ollama_model),
                    },
                )
            else:
                self._send_json(404, {"error": "not_found"})

        def do_POST(self) -> None:
            raw_len = self.headers.get("Content-Length", "0")
            try:
                length = int(raw_len)
            except ValueError:
                self._send_json(400, {"error": "invalid_content_length"})
                return
            if length < 0:
                self._send_json(400, {"error": "invalid_content_length"})
                return
            if length > max_body_bytes:
                self._send_json(413, {"error": "payload_too_large"})
                return
            raw_body = self.rfile.read(length)

            if self.path.startswith("/v1/translate"):
                if not ollama_model:
                    self._send_json(503, {"error": "ollama_not_configured"})
                    return
                try:
                    data = json.loads(raw_body.decode("utf-8"))
                except json.JSONDecodeError:
                    self._send_json(400, {"error": "invalid_json"})
                    return
                lines = [str(x).strip() for x in data.get("lines", []) if str(x).strip()]
                if not lines:
                    self._send_json(200, {"translations": []})
                    return
                translated = translate_via_ollama(
                    ollama_url=args.ollama_url,
                    ollama_model=ollama_model,
                    lines=lines,
                    context=[str(c) for c in data.get("context", [])],
                    genre=str(data.get("genre", "MODERN_DRAMA")),
                    emotions=[str(e) for e in data.get("emotions", [])],
                    movie=str(data.get("movie", "")),
                )
                if not translated:
                    self._send_json(502, {"error": "ollama_translate_failed"})
                    return
                self._send_json(200, {"translations": translated})
                return

            wav_bytes, lang = parse_multipart_audio(
                self.headers.get("Content-Type", ""), raw_body
            )
            if not wav_bytes:
                self._send_json(400, {"error": "missing audio"})
                return

            with model_lock:
                segments, _ = model.transcribe(
                    io.BytesIO(wav_bytes),
                    language=lang,
                    beam_size=1,
                    vad_filter=True,
                )
                seg_list = list(segments)
            text = " ".join(seg.text.strip() for seg in seg_list).strip()
            payload_segments = [
                {
                    "start": round(float(seg.start), 2),
                    "end": round(float(seg.end), 2),
                    "text": seg.text.strip(),
                }
                for seg in seg_list
                if seg.text.strip()
            ]
            self._send_json(200, {"text": text, "segments": payload_segments})

        def log_message(self, format: str, *args) -> None:  # noqa: A002
            print(f"[WhisperLAN] {format % args}")

    server = ThreadingHTTPServer((args.host, args.port), Handler)
    print(f"Listening at http://0.0.0.0:{args.port}")
    print("  • ASR:       POST /v1/audio/transcriptions")
    print("  • Translate: POST /v1/translate" + (f" (Ollama: {ollama_model})" if ollama_model else " (tắt, thêm --ollama-model để bật)"))
    server.serve_forever()


if __name__ == "__main__":
    main()
