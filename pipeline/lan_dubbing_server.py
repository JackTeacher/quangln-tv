#!/usr/bin/env python3
"""QUANGLN TV — Standalone LAN Dubbing Station (VieNeu-TTS / Piper ONNX -> audio/wav).

Allows low-RAM Android TV Boxes or Mobile devices to offload emotional Vietnamese dubbing
(and optional 3–8s reference voice cloning via VieNeu-TTS) over home Wi-Fi LAN.

Usage:
  pip install piper-tts              # Fast CPU Vietnamese ONNX voices (recommended baseline)
  # OR install VieNeu-TTS for [cười]/[thở dài] tags & reference voice cloning
  python pipeline/lan_dubbing_server.py --port 8800 --model path/to/model.onnx --config path/to/config.json
"""

from __future__ import annotations

import argparse
import io
import json
import sys
import threading
import wave
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlparse

MAX_BODY_BYTES = 1 * 1024 * 1024
MAX_TEXT_CHARS = 1000

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


class DubbingBackend:
    def __init__(self, model_path: str = "", config_path: str = "", ref_audio: str = "", ref_text: str = "") -> None:
        self.engine_name = "none"
        self.piper_voice: Any = None
        self.vieneu_tts: Any = None
        self.ref_audio = ref_audio
        self.ref_text = ref_text
        self._lock = threading.Lock()

        # Try VieNeu-TTS first if installed
        try:
            from vieneu import Vieneu  # type: ignore

            self.vieneu_tts = Vieneu()
            self.engine_name = "vieneu-tts"
            print("[LAN Dubbing] Loaded VieNeu-TTS backend (studio quality + cloning)")
            return
        except Exception:
            pass

        # Fallback to Piper ONNX
        if model_path and Path(model_path).exists():
            from piper import PiperVoice  # type: ignore

            cfg = config_path if config_path and Path(config_path).exists() else None
            self.piper_voice = PiperVoice.load(model_path, config_path=cfg)
            self.engine_name = f"piper-onnx ({Path(model_path).name})"
            print(f"[LAN Dubbing] Loaded {self.engine_name}")
        else:
            print("[LAN Dubbing] WARNING: No VieNeu-TTS or Piper --model loaded yet.")

    def compute_scales(self, emotion: str, genre: str, rate: float) -> tuple[float, float, float]:
        ns, ls, nw = 0.68, 1.0 / max(0.8, min(1.35, rate)), 0.80
        emo = (emotion or "").upper()
        gen = (genre or "").upper()
        if "WUXIA" in gen:
            ns, ls, nw = 0.62, ls * 1.08, 0.72
        elif "ANIME" in gen:
            ns, ls, nw = 0.84, ls * 0.92, 0.92
        elif "ACTION" in gen:
            ns, ls, nw = 0.76, ls * 0.90, 0.88
        if "ANGRY" in emo:
            ns, ls, nw = 0.85, ls * 0.88, 0.95
        elif "SAD" in emo or "FEAR" in emo:
            ns, ls, nw = 0.55, ls * 1.12, 0.65
        elif "HAPPY" in emo or "SURPRISED" in emo:
            ns, ls, nw = 0.86, ls * 0.93, 0.93
        return ns, max(0.80, min(1.22, ls)), nw

    def synthesize_wav(self, text: str, emotion: str = "", genre: str = "", rate: float = 1.0) -> bytes:
        text = (text or "").strip()[:MAX_TEXT_CHARS]
        if not text:
            raise ValueError("Empty text")

        with self._lock:
            if self.vieneu_tts is not None:
                kwargs: dict[str, Any] = {"text": text}
                if self.ref_audio and Path(self.ref_audio).exists():
                    kwargs["ref_audio"] = self.ref_audio
                    if self.ref_text:
                        kwargs["ref_text"] = self.ref_text
                audio = self.vieneu_tts.infer(**kwargs)
                buf = io.BytesIO()
                self.vieneu_tts.save(audio, buf)
                return buf.getvalue()

            if self.piper_voice is not None:
                from piper import SynthesisConfig  # type: ignore

                ns, ls, nw = self.compute_scales(emotion, genre, rate)
                syn = SynthesisConfig(noise_scale=ns, length_scale=ls, noise_w_scale=nw)
                chunks = list(self.piper_voice.synthesize(text, syn_config=syn))
                sr = chunks[0].sample_rate if chunks else 22050
                pcm = b"".join(c.audio_int16_bytes for c in chunks)
                buf = io.BytesIO()
                with wave.open(buf, "wb") as wf:
                    wf.setnchannels(1)
                    wf.setsampwidth(2)
                    wf.setframerate(sr)
                    wf.writeframes(pcm)
                return buf.getvalue()

        raise RuntimeError("No TTS backend loaded. Pass --model <piper.onnx> or install vieneu.")


def strip_authorized_path(
    path: str, auth_header: str, token_header: str, expected_token: str
) -> str | None:
    if not expected_token:
        return path
    prefix = f"/t/{expected_token}"
    if path.startswith(prefix + "/"):
        return path[len(prefix) :]
    if path == prefix:
        return "/"
    if (auth_header or "").strip().lower() == f"bearer {expected_token}".lower():
        return path
    if (token_header or "").strip() == expected_token:
        return path
    return None


def make_handler(backend: DubbingBackend, token: str = ""):
    class Handler(BaseHTTPRequestHandler):
        def _send(self, code: int, content_type: str, body: bytes) -> None:
            self.send_response(code)
            self.send_header("Content-Type", content_type)
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Quangln-Token")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            if body:
                self.wfile.write(body)

        def do_OPTIONS(self) -> None:
            self._send(204, "text/plain", b"")

        def do_GET(self) -> None:
            parsed = urlparse(self.path)
            auth_path = strip_authorized_path(
                parsed.path,
                self.headers.get("Authorization", ""),
                self.headers.get("X-Quangln-Token", ""),
                token,
            )
            if auth_path is None:
                self._send(401, "application/json; charset=utf-8", b'{"error":"unauthorized"}')
                return
            if auth_path.startswith("/health"):
                payload = json.dumps({
                    "ok": backend.engine_name != "none",
                    "engine": backend.engine_name,
                }, ensure_ascii=False).encode("utf-8")
                self._send(200, "application/json; charset=utf-8", payload)
                return
            if auth_path.startswith(("/tts", "/v1/audio/speech")):
                qs = parse_qs(parsed.query)
                text = (qs.get("text") or [""])[0]
                try:
                    wav = backend.synthesize_wav(text)
                    self._send(200, "audio/wav", wav)
                except Exception as exc:
                    self._send(500, "application/json; charset=utf-8", json.dumps({"error": str(exc)}).encode("utf-8"))
                return
            self._send(404, "application/json; charset=utf-8", b'{"error":"not_found"}')

        def do_POST(self) -> None:
            parsed = urlparse(self.path)
            auth_path = strip_authorized_path(
                parsed.path,
                self.headers.get("Authorization", ""),
                self.headers.get("X-Quangln-Token", ""),
                token,
            )
            if auth_path is None:
                self._send(401, "application/json; charset=utf-8", b'{"error":"unauthorized"}')
                return
            if not auth_path.startswith(("/tts", "/v1/audio/speech")):
                self._send(404, "application/json; charset=utf-8", b'{"error":"not_found"}')
                return
            raw_len = self.headers.get("Content-Length", "0") or "0"
            try:
                length = int(raw_len)
            except ValueError:
                self._send(400, "application/json; charset=utf-8", b'{"error":"invalid_content_length"}')
                return
            if length < 0:
                self._send(400, "application/json; charset=utf-8", b'{"error":"invalid_content_length"}')
                return
            if length > MAX_BODY_BYTES:
                self._send(413, "application/json; charset=utf-8", b'{"error":"payload_too_large"}')
                return
            raw = self.rfile.read(length) if length > 0 else b"{}"
            try:
                data = json.loads(raw.decode("utf-8"))
                text = data.get("text") or data.get("input") or ""
                emotion = data.get("emotionTag") or data.get("emotion") or ""
                genre = data.get("genre") or ""
                rate = float(data.get("rate") or 1.0)
                wav = backend.synthesize_wav(text, emotion=emotion, genre=genre, rate=rate)
                self._send(200, "audio/wav", wav)
            except Exception as exc:
                self._send(500, "application/json; charset=utf-8", json.dumps({"error": str(exc)}).encode("utf-8"))

        def log_message(self, format: str, *args: Any) -> None:
            pass

    return Handler


def main() -> None:
    parser = argparse.ArgumentParser(description="QUANGLN TV LAN Dubbing Server")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8800)
    parser.add_argument("--model", default="", help="Path to Piper .onnx voice model")
    parser.add_argument("--config", default="", help="Path to Piper .onnx.json config")
    parser.add_argument("--ref-audio", default="", help="Optional 3-8s reference WAV for VieNeu-TTS cloning")
    parser.add_argument("--ref-text", default="", help="Optional transcript of reference WAV")
    parser.add_argument("--token", default="", help="Optional LAN session token for auth")
    args = parser.parse_args()

    backend = DubbingBackend(args.model, args.config, args.ref_audio, args.ref_text)
    tok = args.token.strip()
    server = ThreadingHTTPServer((args.host, args.port), make_handler(backend, token=tok))
    print(f"[LAN Dubbing] Listening on http://{args.host}:{args.port} (POST /v1/audio/speech or /tts)")
    if tok:
        print(f"[LAN Dubbing] Token auth enabled: /t/{tok}/v1/audio/speech")
    server.serve_forever()


if __name__ == "__main__":
    main()
