"""Local LAN Whisper server for QUANGLN TV Hybrid Live TV Auto-Vietsub (Tier 2).

Requirements (install once on your PC/NAS):
    pip install faster-whisper

Usage:
    python pipeline/live_whisper_server.py --port 8790 --model small
"""

import argparse
import io
import json
import re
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


def main() -> None:
    parser = argparse.ArgumentParser(description="QUANGLN TV LAN Whisper Server")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8790)
    parser.add_argument("--model", default="small")
    parser.add_argument("--device", default="auto")
    args = parser.parse_args()

    print(f"Loading faster-whisper '{args.model}' on device='{args.device}'...")
    model = WhisperModel(args.model, device=args.device, compute_type="int8")

    class Handler(BaseHTTPRequestHandler):
        def do_POST(self) -> None:
            length = int(self.headers.get("Content-Length", "0"))
            raw_body = self.rfile.read(length)
            wav_bytes, lang = parse_multipart_audio(
                self.headers.get("Content-Type", ""), raw_body
            )
            if not wav_bytes:
                self.send_response(400)
                self.end_headers()
                self.wfile.write(b'{"error":"missing audio"}')
                return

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
            resp = json.dumps(
                {"text": text, "segments": payload_segments},
                ensure_ascii=False,
            ).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(resp)))
            self.end_headers()
            self.wfile.write(resp)

        def log_message(self, format: str, *args) -> None:  # noqa: A002
            print(f"[WhisperLAN] {format % args}")

    server = ThreadingHTTPServer((args.host, args.port), Handler)
    print(f"Listening at http://0.0.0.0:{args.port}/v1/audio/transcriptions")
    server.serve_forever()


if __name__ == "__main__":
    main()
