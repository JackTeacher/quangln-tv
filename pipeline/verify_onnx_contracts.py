"""Real-model ONNX contract & end-to-end inference verifier for QUANGLN TV (Stage 1).

Mirrors the exact Kotlin pipelines in:
  - SileroVadEngine.kt
  - SenseVoiceOnnxEngine.kt
  - MoonshineOnnxEngine.kt
  - WhisperOnnxEngine.kt
  - StreamingZipformerEngine.kt (v1 ZH-EN and v2 EN)

Usage:
  python pipeline/verify_onnx_contracts.py --urls-only
  python pipeline/verify_onnx_contracts.py --wav path/to/test_en_16k.wav --cache-dir path/to/tmp
"""

from __future__ import annotations

import argparse
import base64
import math
import os
import re
import shutil
import sys
import time
import urllib.request
import wave
from pathlib import Path
from typing import Any

try:
    import numpy as np  # type: ignore[import-not-found]
except ImportError:
    np = None  # type: ignore[assignment]

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")

HF_BASE = "https://huggingface.co/csukuangfj"

PACK_ARTIFACTS: dict[str, list[tuple[str, int, str]]] = {
    "silero_vad": [
        (
            "silero_vad.onnx",
            500_000,
            "https://raw.githubusercontent.com/snakers4/silero-vad/master/src/silero_vad/data/silero_vad.onnx",
        ),
    ],
    "sensevoice_small": [
        ("tokens.txt", 100_000, f"{HF_BASE}/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/tokens.txt"),
        ("model.int8.onnx", 100_000_000, f"{HF_BASE}/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx"),
    ],
    "zipformer_stream_en": [
        ("tokens.txt", 2_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-en-2023-06-26/resolve/main/tokens.txt"),
        ("decoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx", 500_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-en-2023-06-26/resolve/main/decoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx"),
        ("joiner-epoch-99-avg-1-chunk-16-left-128.int8.onnx", 100_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-en-2023-06-26/resolve/main/joiner-epoch-99-avg-1-chunk-16-left-128.int8.onnx"),
        ("encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx", 30_000_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-en-2023-06-26/resolve/main/encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx"),
    ],
    "zipformer_stream_zh_en": [
        ("tokens.txt", 20_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20/resolve/main/tokens.txt"),
        ("decoder-epoch-99-avg-1.int8.onnx", 4_000_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20/resolve/main/decoder-epoch-99-avg-1.int8.onnx"),
        ("joiner-epoch-99-avg-1.int8.onnx", 1_000_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20/resolve/main/joiner-epoch-99-avg-1.int8.onnx"),
        ("encoder-epoch-99-avg-1.int8.onnx", 90_000_000, f"{HF_BASE}/sherpa-onnx-streaming-zipformer-bilingual-zh-en-2023-02-20/resolve/main/encoder-epoch-99-avg-1.int8.onnx"),
    ],
    "moonshine_tiny_en": [
        ("tokens.txt", 100_000, f"{HF_BASE}/sherpa-onnx-moonshine-tiny-en-int8/resolve/main/tokens.txt"),
        ("preprocess.onnx", 2_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-tiny-en-int8/resolve/main/preprocess.onnx"),
        ("encode.int8.onnx", 8_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-tiny-en-int8/resolve/main/encode.int8.onnx"),
        ("uncached_decode.int8.onnx", 20_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-tiny-en-int8/resolve/main/uncached_decode.int8.onnx"),
        ("cached_decode.int8.onnx", 20_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-tiny-en-int8/resolve/main/cached_decode.int8.onnx"),
    ],
    "moonshine_base_en": [
        ("tokens.txt", 100_000, f"{HF_BASE}/sherpa-onnx-moonshine-base-en-int8/resolve/main/tokens.txt"),
        ("preprocess.onnx", 2_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-base-en-int8/resolve/main/preprocess.onnx"),
        ("encode.int8.onnx", 8_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-base-en-int8/resolve/main/encode.int8.onnx"),
        ("uncached_decode.int8.onnx", 20_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-base-en-int8/resolve/main/uncached_decode.int8.onnx"),
        ("cached_decode.int8.onnx", 20_000_000, f"{HF_BASE}/sherpa-onnx-moonshine-base-en-int8/resolve/main/cached_decode.int8.onnx"),
    ],
    "whisper_base": [
        ("base-tokens.txt", 200_000, f"{HF_BASE}/sherpa-onnx-whisper-base/resolve/main/base-tokens.txt"),
        ("base-encoder.int8.onnx", 14_560_000, f"{HF_BASE}/sherpa-onnx-whisper-base/resolve/main/base-encoder.int8.onnx"),
        ("base-decoder.int8.onnx", 65_336_000, f"{HF_BASE}/sherpa-onnx-whisper-base/resolve/main/base-decoder.int8.onnx"),
    ],
    "whisper_small": [
        ("small-tokens.txt", 200_000, f"{HF_BASE}/sherpa-onnx-whisper-small/resolve/main/small-tokens.txt"),
        ("small-encoder.int8.onnx", 56_220_000, f"{HF_BASE}/sherpa-onnx-whisper-small/resolve/main/small-encoder.int8.onnx"),
        ("small-decoder.int8.onnx", 131_110_000, f"{HF_BASE}/sherpa-onnx-whisper-small/resolve/main/small-decoder.int8.onnx"),
    ],
    "speaker_campplus": [
        (
            "3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx",
            15_000_000,
            f"{HF_BASE}/speaker-embedding-models/resolve/main/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx",
        ),
    ],
    "opus_mt_en_vi": [
        ("config.json", 500, "https://huggingface.co/Xenova/opus-mt-en-vi/resolve/main/config.json"),
        ("tokenizer.json", 2_500_000, "https://huggingface.co/Xenova/opus-mt-en-vi/resolve/main/tokenizer.json"),
        ("encoder_model_int8.onnx", 23_000_000, "https://huggingface.co/Xenova/opus-mt-en-vi/resolve/main/onnx/encoder_model_int8.onnx"),
        ("decoder_model_merged_int8.onnx", 27_000_000, "https://huggingface.co/Xenova/opus-mt-en-vi/resolve/main/onnx/decoder_model_merged_int8.onnx"),
    ],
    "opus_mt_mul_en": [
        ("config.json", 500, "https://huggingface.co/Xenova/opus-mt-mul-en/resolve/main/config.json"),
        ("tokenizer.json", 3_000_000, "https://huggingface.co/Xenova/opus-mt-mul-en/resolve/main/tokenizer.json"),
        ("encoder_model_int8.onnx", 26_000_000, "https://huggingface.co/Xenova/opus-mt-mul-en/resolve/main/onnx/encoder_model_int8.onnx"),
        ("decoder_model_merged_int8.onnx", 29_000_000, "https://huggingface.co/Xenova/opus-mt-mul-en/resolve/main/onnx/decoder_model_merged_int8.onnx"),
    ],
    "opus_mt_zh_en": [
        ("config.json", 500, "https://huggingface.co/Xenova/opus-mt-zh-en/resolve/main/config.json"),
        ("tokenizer.json", 3_000_000, "https://huggingface.co/Xenova/opus-mt-zh-en/resolve/main/tokenizer.json"),
        ("encoder_model_int8.onnx", 26_000_000, "https://huggingface.co/Xenova/opus-mt-zh-en/resolve/main/onnx/encoder_model_int8.onnx"),
        ("decoder_model_merged_int8.onnx", 30_000_000, "https://huggingface.co/Xenova/opus-mt-zh-en/resolve/main/onnx/decoder_model_merged_int8.onnx"),
    ],
    "opus_mt_ko_en": [
        ("config.json", 500, "https://huggingface.co/Xenova/opus-mt-ko-en/resolve/main/config.json"),
        ("tokenizer.json", 3_000_000, "https://huggingface.co/Xenova/opus-mt-ko-en/resolve/main/tokenizer.json"),
        ("encoder_model_int8.onnx", 26_000_000, "https://huggingface.co/Xenova/opus-mt-ko-en/resolve/main/onnx/encoder_model_int8.onnx"),
        ("decoder_model_merged_int8.onnx", 30_000_000, "https://huggingface.co/Xenova/opus-mt-ko-en/resolve/main/onnx/decoder_model_merged_int8.onnx"),
    ],
    "opus_mt_jap_en": [
        ("config.json", 500, "https://huggingface.co/Xenova/opus-mt-jap-en/resolve/main/config.json"),
        ("tokenizer.json", 2_500_000, "https://huggingface.co/Xenova/opus-mt-jap-en/resolve/main/tokenizer.json"),
        ("encoder_model_int8.onnx", 21_000_000, "https://huggingface.co/Xenova/opus-mt-jap-en/resolve/main/onnx/encoder_model_int8.onnx"),
        ("decoder_model_merged_int8.onnx", 25_000_000, "https://huggingface.co/Xenova/opus-mt-jap-en/resolve/main/onnx/decoder_model_merged_int8.onnx"),
    ],
}

STAGE2_INFER_PACKS = [
    "speaker_campplus",
    "opus_mt_en_vi",
    "opus_mt_mul_en",
    "opus_mt_zh_en",
]

DEFAULT_INFER_PACKS = [
    "silero_vad",
    "zipformer_stream_en",
    "zipformer_stream_zh_en",
    "moonshine_tiny_en",
    "whisper_base",
    "sensevoice_small",
]


def load_wav_16k_mono(path: Path) -> np.ndarray:
    with wave.open(str(path), "rb") as wf:
        assert wf.getnchannels() == 1, f"Expected mono WAV, got {wf.getnchannels()} ch"
        assert wf.getframerate() == 16000, f"Expected 16kHz WAV, got {wf.getframerate()} Hz"
        assert wf.getsampwidth() == 2, f"Expected 16-bit PCM WAV, got {wf.getsampwidth()} B"
        return np.frombuffer(wf.readframes(wf.getnframes()), dtype=np.int16)


def download_file(url: str, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    req = urllib.request.Request(url, headers={"User-Agent": "QUANGLN-TV/Verify"})
    with urllib.request.urlopen(req, timeout=120) as resp, open(dest, "wb") as out:
        shutil.copyfileobj(resp, out, length=256 * 1024)


def check_all_urls() -> bool:
    total = sum(len(v) for v in PACK_ARTIFACTS.values())
    print(f"=== CHECK 1: HTTP HEAD VERIFICATION ({total} ARTIFACTS) ===")
    all_ok = True
    for pack, items in PACK_ARTIFACTS.items():
        for fname, min_b, url in items:
            last_exc: Exception | None = None
            ok = False
            cl = 0
            for attempt in range(2):
                try:
                    req = urllib.request.Request(url, method="HEAD", headers={"User-Agent": "QUANGLN-TV/Verify"})
                    with urllib.request.urlopen(req, timeout=15) as r:
                        cl = int(r.headers.get("Content-Length") or r.headers.get("X-Linked-Size") or 0)
                        ok = r.status == 200 and cl >= min_b
                        last_exc = None
                        if ok or attempt == 1:
                            break
                except Exception as exc:
                    last_exc = exc
                    if attempt == 0:
                        time.sleep(1.5)
                        continue
            if not ok:
                all_ok = False
            if last_exc is not None:
                print(f"  [FAIL] {pack:22s} {fname:54s} err={last_exc}")
            else:
                print(f"  [{'OK' if ok else 'FAIL'}] {pack:22s} {fname:54s} size={cl:11d} min={min_b:11d}")
    return all_ok


def print_schema(label: str, sess: Any) -> dict[str, str]:
    print(f"  -- {label} --")
    print("     inputs :")
    for inp in sess.get_inputs()[:10]:
        print(f"       {inp.name}: shape={inp.shape} type={inp.type}")
    if len(sess.get_inputs()) > 10:
        print(f"       ... ({len(sess.get_inputs())} total inputs; last: {sess.get_inputs()[-2].name}, {sess.get_inputs()[-1].name})")
    print("     outputs:")
    for out in sess.get_outputs()[:6]:
        print(f"       {out.name}: shape={out.shape} type={out.type}")
    if len(sess.get_outputs()) > 6:
        print(f"       ... ({len(sess.get_outputs())} total outputs)")
    meta = dict(sess.get_modelmeta().custom_metadata_map)
    if meta:
        short = {k: (v[:48] + "..." if len(v) > 48 else v) for k, v in meta.items()}
        print(f"     meta   : {short}")
    return meta


def parse_csv_ints(raw: str | None) -> list[int]:
    if not raw:
        return []
    return [int(x.strip()) for x in raw.split(",") if x.strip()]


def load_plain_tokens(path: Path) -> list[str]:
    entries: list[tuple[int, str]] = []
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line:
            continue
        sep = line.rfind(" ")
        if sep <= 0:
            sep = line.rfind("\t")
        if sep <= 0:
            continue
        tok = line[:sep]
        idx = int(line[sep + 1 :].strip())
        entries.append((idx, tok))
    max_id = max(i for i, _ in entries)
    table = [""] * (max_id + 1)
    for i, t in entries:
        table[i] = t
    return table


def build_kaldi_mel_bank(num_mels: int = 80, fft_size: int = 512, sr: int = 16000, high_freq: float = 8000.0) -> np.ndarray:
    power_len = fft_size // 2 + 1
    mel_low = 1127.0 * math.log(1.0 + 20.0 / 700.0)
    mel_high = 1127.0 * math.log(1.0 + high_freq / 700.0)
    mel_delta = (mel_high - mel_low) / (num_mels + 1)
    bin_w = sr / fft_size
    bank = np.zeros((num_mels, power_len), dtype=np.float32)
    for b in range(num_mels):
        l = mel_low + b * mel_delta
        c = mel_low + (b + 1) * mel_delta
        r = mel_low + (b + 2) * mel_delta
        for k in range(power_len):
            mel = 1127.0 * math.log(1.0 + (k * bin_w) / 700.0)
            bank[b, k] = max(0.0, min((mel - l) / (c - l), (r - mel) / (r - c)))
    return bank


def kaldi_fbank_80(samples: np.ndarray, window_type: str = "hamming", high_freq: float = 8000.0) -> np.ndarray:
    frame_len, frame_shift, fft_size = 400, 160, 512
    bank = build_kaldi_mel_bank(80, fft_size, 16000, high_freq=high_freq)
    if window_type == "povey":
        win = np.power(0.5 - 0.5 * np.cos(2.0 * np.pi * np.arange(frame_len) / (frame_len - 1)), 0.85).astype(np.float32)
    else:
        win = (0.54 - 0.46 * np.cos(2.0 * np.pi * np.arange(frame_len) / (frame_len - 1))).astype(np.float32)
    n_frames = 1 + (len(samples) - frame_len) // frame_shift
    feats = np.zeros((n_frames, 80), dtype=np.float32)
    for f in range(n_frames):
        seg = samples[f * frame_shift : f * frame_shift + frame_len].astype(np.float32)
        seg = seg - seg.mean()
        pre = np.empty_like(seg)
        pre[0] = seg[0] * (1.0 - 0.97)
        pre[1:] = seg[1:] - 0.97 * seg[:-1]
        pre *= win
        spec = np.fft.rfft(pre, n=fft_size)
        power = (spec.real ** 2 + spec.imag ** 2).astype(np.float32)
        e = np.maximum(bank @ power, 1.1920929e-7)
        feats[f] = np.log(e)
    return feats


def verify_silero(pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    sess = ort.InferenceSession(str(pack_dir / "silero_vad.onnx"), providers=["CPUExecutionProvider"])
    print_schema("silero_vad.onnx", sess)
    sr_info = [i for i in sess.get_inputs() if i.name == "sr"][0]
    in_info = [i for i in sess.get_inputs() if i.name == "input"][0]
    sr_is_scalar = len(sr_info.shape) == 0
    expects_ctx64 = not (len(in_info.shape) >= 2 and in_info.shape[1] == 512)
    state = np.zeros((2, 1, 128), dtype=np.float32)
    ctx = np.zeros(64, dtype=np.float32)
    sr_arr = np.array(16000, dtype=np.int64) if sr_is_scalar else np.array([16000], dtype=np.int64)
    probs = []
    for off in range(0, len(pcm) - 512 + 1, 512):
        chunk = pcm[off : off + 512].astype(np.float32) / 32768.0
        if expects_ctx64:
            x = np.concatenate([ctx, chunk])[None, :]
            ctx = chunk[-64:].copy()
        else:
            x = chunk[None, :]
        out, state = sess.run(None, {"input": x, "state": state, "sr": sr_arr})
        probs.append(float(out.reshape(-1)[0]))
    return {
        "ok": max(probs) > 0.5,
        "detail": f"sr_scalar={sr_is_scalar} ctx64={expects_ctx64} min={min(probs):.3f} max={max(probs):.3f} frames>0.5={sum(p > 0.5 for p in probs)}/{len(probs)}",
    }


def resolve_zipformer_shape(
    input_name: str,
    raw_shape: list[Any],
    is_v2: bool,
    enc_dims: list[int],
    num_layers: list[int],
    left_ctx: list[int],
    cnn_k: list[int],
    attn_dims: list[int],
    q_dims: list[int],
    v_dims: list[int],
    n_heads: list[int],
    num_mels: int = 80,
) -> list[int]:
    if raw_shape and all(isinstance(d, int) and d > 0 for d in raw_shape):
        return [int(d) for d in raw_shape]
    low = input_name.lower()
    if low == "embed_states" or low.startswith("embed_states"):
        embed_dim = (((num_mels - 1) // 2) - 1) // 2
        return [1, 128, 3, max(1, embed_dim)]
    if low == "processed_lens" or low.startswith("processed_lens"):
        return [1]
    tail = low.rsplit("_", 1)[-1]
    if tail.isdigit() and enc_dims and len(num_layers) == len(enc_dims):
        flat_idx = int(tail)
        if is_v2:
            rem = flat_idx
            stage_idx = -1
            for s, nl in enumerate(num_layers):
                if rem < nl:
                    stage_idx = s
                    break
                rem -= nl
        else:
            stage_idx = flat_idx if 0 <= flat_idx < len(enc_dims) else -1
        if 0 <= stage_idx < len(enc_dims):
            enc_d = enc_dims[stage_idx]
            layers = num_layers[stage_idx]
            lctx = max(1, left_ctx[stage_idx] if stage_idx < len(left_ctx) else 1)
            ck = cnn_k[stage_idx] if stage_idx < len(cnn_k) else 31
            if is_v2 and len(q_dims) == len(enc_dims):
                key_d = q_dims[stage_idx] * n_heads[stage_idx]
                val_d = v_dims[stage_idx] * n_heads[stage_idx]
                nonlin_d = (3 * enc_d) // 4
                cnn_pad = max(1, ck // 2)
                if low.startswith("cached_key_"):
                    return [lctx, 1, key_d]
                if low.startswith("cached_nonlin_attn_"):
                    return [1, 1, lctx, nonlin_d]
                if low.startswith(("cached_val1_", "cached_val2_", "cached_val_")):
                    return [lctx, 1, val_d]
                if low.startswith(("cached_conv1_", "cached_conv2_")):
                    return [1, enc_d, cnn_pad]
            elif not is_v2 and len(attn_dims) == len(enc_dims):
                ad = attn_dims[stage_idx]
                cp = max(1, ck - 1)
                if low.startswith("cached_len_"):
                    return [layers, 1]
                if low.startswith("cached_avg_"):
                    return [layers, 1, enc_d]
                if low.startswith("cached_key_"):
                    return [layers, lctx, 1, ad]
                if low.startswith(("cached_val_", "cached_val2_")):
                    return [layers, lctx, 1, max(1, ad // 2)]
                if low.startswith(("cached_conv1_", "cached_conv2_")):
                    return [layers, 1, enc_d, cp]
    return [int(d) if isinstance(d, int) and d > 0 else 1 for d in raw_shape]


def verify_zipformer(pack: str, pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    if pack == "zipformer_stream_en":
        enc_f = "encoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx"
        dec_f = "decoder-epoch-99-avg-1-chunk-16-left-128.int8.onnx"
        join_f = "joiner-epoch-99-avg-1-chunk-16-left-128.int8.onnx"
    else:
        enc_f = "encoder-epoch-99-avg-1.int8.onnx"
        dec_f = "decoder-epoch-99-avg-1.int8.onnx"
        join_f = "joiner-epoch-99-avg-1.int8.onnx"
    enc = ort.InferenceSession(str(pack_dir / enc_f), providers=["CPUExecutionProvider"])
    dec = ort.InferenceSession(str(pack_dir / dec_f), providers=["CPUExecutionProvider"])
    join = ort.InferenceSession(str(pack_dir / join_f), providers=["CPUExecutionProvider"])
    emeta = print_schema(f"{pack} encoder", enc)
    dmeta = print_schema(f"{pack} decoder", dec)
    print_schema(f"{pack} joiner", join)

    is_v2 = (emeta.get("model_type") or "").lower() == "zipformer2"
    chunk_t = int(emeta.get("T") or 39)
    shift = int(emeta.get("decode_chunk_len") or 32)
    ctx_size = int(dmeta.get("context_size") or 2)
    tokens = load_plain_tokens(pack_dir / "tokens.txt")

    enc_dims = parse_csv_ints(emeta.get("encoder_dims"))
    num_layers = parse_csv_ints(emeta.get("num_encoder_layers"))
    left_ctx = parse_csv_ints(emeta.get("left_context_len"))
    cnn_k = parse_csv_ints(emeta.get("cnn_module_kernels"))
    attn_dims = parse_csv_ints(emeta.get("attention_dims"))
    q_dims = parse_csv_ints(emeta.get("query_head_dims"))
    v_dims = parse_csv_ints(emeta.get("value_head_dims"))
    n_heads = parse_csv_ints(emeta.get("num_heads"))

    enc_inputs = enc.get_inputs()
    enc_in_names = [i.name for i in enc_inputs]
    states = []
    for inp in enc_inputs[1:]:
        sh = resolve_zipformer_shape(inp.name, inp.shape, is_v2, enc_dims, num_layers, left_ctx, cnn_k, attn_dims, q_dims, v_dims, n_heads)
        dt = np.int64 if "int64" in inp.type else np.float32
        states.append(np.zeros(sh, dtype=dt))

    dec_in = dec.get_inputs()[0]
    dec_dt = np.int32 if "int32" in dec_in.type else np.int64
    print(f"  [Contract] is_v2={is_v2} T={chunk_t} shift={shift} ctx={ctx_size} dec_dtype={dec_dt.__name__} n_states={len(states)} vocab_tok={len(tokens)}")

    padded = np.concatenate([pcm.astype(np.float32) / 32768.0, np.zeros(16000, dtype=np.float32)])
    feats = kaldi_fbank_80(padded, window_type="povey")
    hyp = [0] * ctx_size
    dec_out = dec.run(None, {dec_in.name: np.array([hyp[-ctx_size:]], dtype=dec_dt)})[0]
    j_in = [i.name for i in join.get_inputs()]

    pos = 0
    while pos + chunk_t <= len(feats):
        chunk = feats[pos : pos + chunk_t][None, :, :]
        pos += shift
        feed = {enc_in_names[0]: chunk}
        for name, st in zip(enc_in_names[1:], states):
            feed[name] = st
        outs = enc.run(None, feed)
        enc_out, states = outs[0], outs[1:]
        for t in range(enc_out.shape[1]):
            e_frame = enc_out[:, t, :]
            logits = join.run(None, {j_in[0]: e_frame, j_in[1]: dec_out})[0]
            y = int(np.argmax(logits[0]))
            if y not in (0, 2):
                hyp.append(y)
                dec_out = dec.run(None, {dec_in.name: np.array([hyp[-ctx_size:]], dtype=dec_dt)})[0]

    text = "".join(tokens[i] for i in hyp[ctx_size:] if 2 < i < len(tokens)).replace("\u2581", " ").strip()
    text = re.sub(r"\s+", " ", text)
    return {"ok": len(text) > 5, "text": text, "detail": f"is_v2={is_v2} dec_dtype={dec_dt.__name__} n_states={len(states)}"}


def verify_moonshine(pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    pre = ort.InferenceSession(str(pack_dir / "preprocess.onnx"), providers=["CPUExecutionProvider"])
    enc = ort.InferenceSession(str(pack_dir / "encode.int8.onnx"), providers=["CPUExecutionProvider"])
    unc = ort.InferenceSession(str(pack_dir / "uncached_decode.int8.onnx"), providers=["CPUExecutionProvider"])
    cac = ort.InferenceSession(str(pack_dir / "cached_decode.int8.onnx"), providers=["CPUExecutionProvider"])
    print_schema("moonshine preprocess", pre)
    print_schema("moonshine encode", enc)
    print_schema("moonshine uncached", unc)
    print_schema("moonshine cached", cac)

    tokens = load_plain_tokens(pack_dir / "tokens.txt")
    audio = (pcm.astype(np.float32) / 32768.0)[None, :]
    pre_in = pre.get_inputs()[0].name
    feat = pre.run(None, {pre_in: audio})[0]

    enc_in = enc.get_inputs()
    len_dt = np.int64 if "int64" in enc_in[1].type else np.int32
    enc_out = enc.run(None, {enc_in[0].name: feat, enc_in[1].name: np.array([feat.shape[1]], dtype=len_dt)})[0]

    unc_in = unc.get_inputs()
    cac_in = cac.get_inputs()
    tok_dt = np.int32 if "int32" in unc_in[0].type else np.int64
    seq_dt = np.int64 if "int64" in unc_in[2].type else np.int32
    sos, eos, seq_len = 1, 2, 1

    res = unc.run(
        None,
        {
            unc_in[0].name: np.array([[sos]], dtype=tok_dt),
            unc_in[1].name: enc_out,
            unc_in[2].name: np.array([seq_len], dtype=seq_dt),
        },
    )
    next_id = int(np.argmax(res[0][0, -1, :]))
    states = res[1:]
    ids = []
    for _ in range(64):
        if next_id == eos or next_id <= 0:
            break
        ids.append(next_id)
        seq_len += 1
        feed = {
            cac_in[0].name: np.array([[next_id]], dtype=tok_dt),
            cac_in[1].name: enc_out,
            cac_in[2].name: np.array([seq_len], dtype=seq_dt),
        }
        for i, st in enumerate(states):
            feed[cac_in[3 + i].name] = st
        res = cac.run(None, feed)
        next_id = int(np.argmax(res[0][0, -1, :]))
        states = res[1:]

    raw = bytearray()
    for i in ids:
        if i <= 2 or i >= len(tokens):
            continue
        t = tokens[i]
        m = re.match(r"^<0x([0-9A-Fa-f]{2})>$", t)
        if m:
            raw.append(int(m.group(1), 16))
        else:
            raw.extend(t.replace("\u2581", " ").encode("utf-8"))
    text = re.sub(r"\s+", " ", raw.decode("utf-8", errors="replace")).strip()
    return {"ok": len(text) > 5, "text": text, "detail": f"enc_len_dt={len_dt.__name__} tok_dt={tok_dt.__name__} seq_dt={seq_dt.__name__} states={len(states)}"}


def slaney_mel_80() -> np.ndarray:
    n_fft, n_mels, sr = 400, 80, 16000
    n_freq = n_fft // 2 + 1
    def hz_to_mel(f: float) -> float:
        f_sp = 200.0 / 3.0
        min_log_hz = 1000.0
        min_log_mel = min_log_hz / f_sp
        log_step = math.log(6.4) / 27.0
        return min_log_mel + math.log(f / min_log_hz) / log_step if f >= min_log_hz else f / f_sp
    def mel_to_hz(m: float) -> float:
        f_sp = 200.0 / 3.0
        min_log_hz = 1000.0
        min_log_mel = min_log_hz / f_sp
        log_step = math.log(6.4) / 27.0
        return min_log_hz * math.exp(log_step * (m - min_log_mel)) if m >= min_log_mel else f_sp * m
    pts = [mel_to_hz(hz_to_mel(0.0) + (hz_to_mel(8000.0) - hz_to_mel(0.0)) * i / (n_mels + 1)) for i in range(n_mels + 2)]
    bin_hz = sr / n_fft
    fb = np.zeros((n_mels, n_freq), dtype=np.float32)
    for m in range(n_mels):
        fl, fc, fr = pts[m], pts[m + 1], pts[m + 2]
        enorm = 2.0 / (fr - fl)
        for k in range(n_freq):
            freq = k * bin_hz
            fb[m, k] = max(0.0, min((freq - fl) / (fc - fl), (fr - freq) / (fr - fc))) * enorm
    return fb


def verify_whisper(pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    enc = ort.InferenceSession(str(pack_dir / "base-encoder.int8.onnx"), providers=["CPUExecutionProvider"])
    dec = ort.InferenceSession(str(pack_dir / "base-decoder.int8.onnx"), providers=["CPUExecutionProvider"])
    meta = print_schema("whisper base encoder", enc)
    print_schema("whisper base decoder", dec)

    # Exact Kotlin computeWhisperMel80 mirror (Slaney 80-Mel + silent floor tail pad)
    n_fft, hop, target = 400, 160, 3000
    real_frames = max(1, min(target, len(pcm) // hop))
    pad = n_fft // 2
    x = pcm.astype(np.float32) / 32768.0
    padded = np.pad(x, (pad, pad), mode="reflect")
    hann = (0.5 * (1.0 - np.cos(2.0 * np.pi * np.arange(n_fft) / n_fft))).astype(np.float32)
    fb = slaney_mel_80()
    mel = np.zeros((real_frames, 80), dtype=np.float32)
    for f in range(real_frames):
        w = padded[f * hop : f * hop + n_fft] * hann
        spec = np.fft.rfft(w, n=n_fft)
        power = (spec.real ** 2 + spec.imag ** 2).astype(np.float32)
        mel[f] = np.log10(np.maximum(fb @ power, 1e-10))
    floor_v = float(mel.max()) - 8.0
    pad_norm = (floor_v + 4.0) / 4.0
    mel_t = np.full((1, 80, target), pad_norm, dtype=np.float32)
    mel_t[0, :, :real_frames] = (np.maximum(mel, floor_v).T + 4.0) / 4.0

    enc_out = enc.run(None, {enc.get_inputs()[0].name: mel_t})
    cross_k, cross_v = enc_out[0], enc_out[1]

    n_layer = int(meta["n_text_layer"])
    n_ctx = int(meta["n_text_ctx"])
    n_state = int(meta["n_text_state"])
    sot = int(meta["sot"])
    eot = int(meta["eot"])
    transcribe = int(meta["transcribe"])
    no_ts = int(meta["no_timestamps"])
    ts_begin = no_ts + 1
    lang_ids = parse_csv_ints(meta["all_language_tokens"])
    lang_codes = [c.strip() for c in meta["all_language_codes"].split(",") if c.strip()]
    id2lang = dict(zip(lang_ids, lang_codes))
    d_in = [i.name for i in dec.get_inputs()]

    # 1-step SOT language detection
    sk = np.zeros((n_layer, 1, n_ctx, n_state), dtype=np.float32)
    sv = np.zeros((n_layer, 1, n_ctx, n_state), dtype=np.float32)
    l_logits = dec.run(None, {d_in[0]: np.array([[sot]], dtype=np.int64), d_in[1]: sk, d_in[2]: sv, d_in[3]: cross_k, d_in[4]: cross_v, d_in[5]: np.array([0], dtype=np.int64)})[0]
    best_lang_id = max(lang_ids, key=lambda i: float(l_logits[0, 0, i]))
    det_lang = id2lang[best_lang_id]

    tok_bytes: list[bytes] = []
    entries = []
    for line in (pack_dir / "base-tokens.txt").read_text(encoding="utf-8").splitlines():
        if not line:
            continue
        sp = line.rfind(" ")
        b64, idx = line[:sp], int(line[sp + 1 :])
        entries.append((idx, base64.b64decode(b64)))
    tok_bytes = [b""] * (max(i for i, _ in entries) + 1)
    for i, b in entries:
        tok_bytes[i] = b

    init_toks = np.array([[sot, best_lang_id, transcribe, no_ts]], dtype=np.int64)
    logits, sk, sv = dec.run(None, {d_in[0]: init_toks, d_in[1]: sk, d_in[2]: sv, d_in[3]: cross_k, d_in[4]: cross_v, d_in[5]: np.array([0], dtype=np.int64)})
    nxt = int(np.argmax(logits[0, -1, :]))
    off = init_toks.shape[1]
    out_ids = []
    for _ in range(48):
        if nxt == eot:
            break
        if nxt < ts_begin:
            out_ids.append(nxt)
        logits, sk, sv = dec.run(None, {d_in[0]: np.array([[nxt]], dtype=np.int64), d_in[1]: sk, d_in[2]: sv, d_in[3]: cross_k, d_in[4]: cross_v, d_in[5]: np.array([off], dtype=np.int64)})
        nxt = int(np.argmax(logits[0, -1, :]))
        off += 1
    raw = b"".join(tok_bytes[i] for i in out_ids if i < len(tok_bytes))
    text = re.sub(r"\s+", " ", raw.decode("utf-8", errors="replace")).strip()
    return {"ok": det_lang == "en" and len(text) > 5, "text": text, "detail": f"lang={det_lang} pad_norm={pad_norm:.3f}"}


def verify_sensevoice(pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    sess = ort.InferenceSession(str(pack_dir / "model.int8.onnx"), providers=["CPUExecutionProvider"])
    meta = print_schema("sensevoice model.int8.onnx", sess)
    tokens = load_plain_tokens(pack_dir / "tokens.txt")

    lfr_w = int(meta.get("lfr_window_size") or 7)
    lfr_s = int(meta.get("lfr_window_shift") or 6)
    norm_s = meta.get("normalize_samples") == "1"
    blank_id = int(meta.get("blank_id") or 0)
    with_itn = int(meta.get("with_itn") or 14)
    neg_mean = np.array([float(x) for x in meta["neg_mean"].split(",") if x.strip()], dtype=np.float32)
    inv_std = np.array([float(x) for x in meta["inv_stddev"].split(",") if x.strip()], dtype=np.float32)

    samples = pcm.astype(np.float32) / 32768.0 if norm_s else pcm.astype(np.float32)
    fb = kaldi_fbank_80(samples, window_type="hamming")
    t_orig = len(fb)
    t_lfr = math.ceil(t_orig / lfr_s)
    left_pad = np.repeat(fb[:1], (lfr_w - 1) // 2, axis=0)
    fb_p = np.concatenate([left_pad, fb], axis=0)
    lfr = np.zeros((t_lfr, 80 * lfr_w), dtype=np.float32)
    for i in range(t_lfr):
        start = i * lfr_s
        window = fb_p[start : start + lfr_w]
        if len(window) < lfr_w:
            window = np.concatenate([window, np.repeat(fb_p[-1:], lfr_w - len(window), axis=0)], axis=0)
        lfr[i] = (window.reshape(-1) + neg_mean) * inv_std

    x_len_dt = np.int64 if "int64" in sess.get_inputs()[1].type else np.int32
    lang_id = int(meta.get("lang_auto") or 0)
    out = sess.run(
        None,
        {
            "x": lfr[None, :, :],
            "x_length": np.array([t_lfr], dtype=x_len_dt),
            "language": np.array([lang_id], dtype=x_len_dt),
            "text_norm": np.array([with_itn], dtype=x_len_dt),
        },
    )[0]
    preds = np.argmax(out[0], axis=-1)
    dedup = []
    prev = -1
    for p in preds:
        pi = int(p)
        if pi != prev and pi != blank_id:
            dedup.append(pi)
        prev = pi
    lang_tok = tokens[dedup[0]] if len(dedup) > 0 else ""
    emo_tok = tokens[dedup[1]] if len(dedup) > 1 else ""
    ev_tok = tokens[dedup[2]] if len(dedup) > 2 else ""
    text = "".join(tokens[i] for i in dedup[4:] if i < len(tokens)).replace("\u2581", " ").strip()
    return {"ok": len(text) > 5, "text": text, "detail": f"x_len_dt={x_len_dt.__name__} norm={norm_s} lang={lang_tok} emo={emo_tok} ev={ev_tok}"}


def _campplus_embed(sess: Any, pcm_samples: np.ndarray, high_freq: float = 7600.0) -> np.ndarray:
    # 3D-Speaker / sherpa-onnx expects Kaldi 80-dim Fbank with Povey window + utterance CMN
    feats = kaldi_fbank_80(pcm_samples.astype(np.float32), window_type="povey", high_freq=high_freq)
    feats = feats - feats.mean(axis=0, keepdims=True)
    inp_name = sess.get_inputs()[0].name
    emb = sess.run(None, {inp_name: feats[None, :, :].astype(np.float32)})[0].reshape(-1).astype(np.float32)
    norm = float(np.linalg.norm(emb))
    return emb / max(norm, 1e-8)


def verify_speaker_campplus(pack_dir: Path, pcm: np.ndarray, ort: Any) -> dict[str, Any]:
    model_path = pack_dir / "3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx"
    sess = ort.InferenceSession(str(model_path), providers=["CPUExecutionProvider"])
    print_schema("campplus_zh_en.onnx", sess)
    half = len(pcm) // 2
    emb_a = _campplus_embed(sess, pcm[:half])
    emb_b = _campplus_embed(sess, pcm[half:])
    # Synthetic non-speech/different pitch voice (120Hz + harmonics)
    t = np.arange(32000, dtype=np.float32) / 16000.0
    synth = (8000.0 * (0.6 * np.sin(2 * np.pi * 120 * t) + 0.3 * np.sin(2 * np.pi * 240 * t) + 0.1 * np.sin(2 * np.pi * 360 * t))).astype(np.int16)
    emb_diff = _campplus_embed(sess, synth)
    same_sim = float(np.dot(emb_a, emb_b))
    diff_sim = float(np.dot(emb_a, emb_diff))
    ok = emb_a.shape[0] == 192 and same_sim > diff_sim and same_sim > 0.35
    return {
        "ok": ok,
        "text": f"dim={emb_a.shape[0]} same_sim={same_sim:.3f} diff_sim={diff_sim:.3f}",
        "detail": f"input={sess.get_inputs()[0].name} output={sess.get_outputs()[0].name} L2={np.linalg.norm(emb_a):.3f}",
    }


class SimpleUnigramTokenizer:
    def __init__(self, tok_path: Path, cfg_path: Path):
        import json  # noqa: PLC0415
        tok = json.loads(tok_path.read_text(encoding="utf-8"))
        cfg = json.loads(cfg_path.read_text(encoding="utf-8"))
        vocab = tok["model"]["vocab"]
        self.pieces = [p for p, _ in vocab]
        self.piece_to_id_score: dict[str, tuple[int, float]] = {}
        self.max_len = 1
        for idx, (piece, score) in enumerate(vocab):
            if piece not in self.piece_to_id_score or score > self.piece_to_id_score[piece][1]:
                self.piece_to_id_score[piece] = (idx, float(score))
            if len(piece) > self.max_len:
                self.max_len = len(piece)
        self.unk_id = int(tok["model"].get("unk_id", 2))
        self.eos_id = int(cfg.get("eos_token_id", 0))
        self.pad_id = int(cfg.get("pad_token_id", len(vocab) - 1))
        self.decoder_start_id = int(cfg.get("decoder_start_token_id", self.pad_id))

    def encode(self, text: str) -> np.ndarray:
        norm = re.sub(r"\s+", " ", text.strip())
        if not norm:
            return np.array([self.eos_id], dtype=np.int64)
        s = "\u2581" + norm.replace(" ", "\u2581")
        n = len(s)
        best = [-1e18] * (n + 1)
        prev = [-1] * (n + 1)
        tok_at = [self.unk_id] * (n + 1)
        best[0] = 0.0
        for i in range(n):
            if best[i] < -1e17:
                continue
            lim = min(n, i + self.max_len)
            matched_any = False
            for j in range(i + 1, lim + 1):
                hit = self.piece_to_id_score.get(s[i:j])
                if hit is not None:
                    matched_any = True
                    cand = best[i] + hit[1]
                    if cand > best[j]:
                        best[j] = cand
                        prev[j] = i
                        tok_at[j] = hit[0]
            if not matched_any:
                cand = best[i] - 25.0
                if cand > best[i + 1]:
                    best[i + 1] = cand
                    prev[i + 1] = i
                    tok_at[i + 1] = self.unk_id
        ids = []
        cur = n
        while cur > 0:
            ids.append(tok_at[cur])
            cur = prev[cur]
        ids.reverse()
        ids = ids[:159]
        ids.append(self.eos_id)
        return np.array(ids, dtype=np.int64)

    def decode(self, ids: list[int]) -> str:
        out = []
        for tid in ids:
            if tid in (self.eos_id, self.pad_id, self.unk_id):
                continue
            if 0 <= tid < len(self.pieces):
                p = self.pieces[tid]
                if p.startswith(">>") and p.endswith("<<"):
                    continue
                out.append(p)
        text = "".join(out).replace("\u2581", " ")
        return re.sub(r"\s+", " ", text).strip()


class MarianOnnxRunner:
    def __init__(self, pack_dir: Path, ort: Any, label: str):
        self.tok = SimpleUnigramTokenizer(pack_dir / "tokenizer.json", pack_dir / "config.json")
        self.enc = ort.InferenceSession(str(pack_dir / "encoder_model_int8.onnx"), providers=["CPUExecutionProvider"])
        self.dec = ort.InferenceSession(str(pack_dir / "decoder_model_merged_int8.onnx"), providers=["CPUExecutionProvider"])
        print_schema(f"{label}/encoder_model_int8.onnx", self.enc)
        print_schema(f"{label}/decoder_model_merged_int8.onnx", self.dec)
        self.past_inputs = [i for i in self.dec.get_inputs() if i.name.startswith("past_key_values.")]
        self.present_outputs = [o.name for o in self.dec.get_outputs() if o.name.startswith("present.")]

    def translate(self, text: str) -> str:
        src_ids = self.tok.encode(text)
        enc_in = src_ids[None, :]
        enc_mask = np.ones((1, len(src_ids)), dtype=np.int64)
        enc_hidden = self.enc.run(None, {"input_ids": enc_in, "attention_mask": enc_mask})[0]

        # Build initial empty KV tensors reading exact shape from decoder input schema
        past_map: dict[str, np.ndarray] = {}
        for inp in self.past_inputs:
            # shape: ['batch_size', num_heads, 'past_sequence_length', head_dim]
            n_heads = inp.shape[1] if isinstance(inp.shape[1], int) else 8
            h_dim = inp.shape[3] if isinstance(inp.shape[3], int) else 64
            past_map[inp.name] = np.zeros((1, n_heads, 0, h_dim), dtype=np.float32)

        generated: list[int] = []
        next_tok = self.tok.decoder_start_id
        max_steps = min(96, max(24, len(src_ids) * 2 + 12))
        enc_kv_cache: dict[str, np.ndarray] = {}

        for step in range(max_steps):
            feed: dict[str, Any] = {
                "input_ids": np.array([[next_tok]], dtype=np.int64),
                "encoder_hidden_states": enc_hidden,
                "encoder_attention_mask": enc_mask,
                "use_cache_branch": np.array([step > 0], dtype=bool),
            }
            for inp in self.past_inputs:
                feed[inp.name] = past_map[inp.name]
            outs = self.dec.run(None, feed)
            out_names = [o.name for o in self.dec.get_outputs()]
            out_dict = dict(zip(out_names, outs))
            logits = out_dict["logits"][0, -1].copy()
            logits[self.tok.pad_id] = -1e9
            tid = int(np.argmax(logits))
            if tid == self.tok.eos_id:
                break
            generated.append(tid)
            if len(generated) >= 8 and generated[-4:] == generated[-8:-4]:
                generated = generated[:-4]
                break
            next_tok = tid
            for pname in self.present_outputs:
                kv_name = pname.replace("present.", "past_key_values.")
                if step == 0 and ".encoder." in pname:
                    enc_kv_cache[kv_name] = out_dict[pname]
                    past_map[kv_name] = out_dict[pname]
                elif ".encoder." in pname:
                    past_map[kv_name] = enc_kv_cache[kv_name]
                else:
                    past_map[kv_name] = out_dict[pname]
        return self.tok.decode(generated)


def verify_stage2_multilingual(cache_root: Path, pcm: np.ndarray, ort: Any, keep_cache: bool) -> tuple[bool, list[tuple[str, str, str, str]]]:
    summary: list[tuple[str, str, str, str]] = []
    all_ok = True

    def ensure(pack: str) -> Path:
        pdir = cache_root / pack
        for fname, min_b, url in PACK_ARTIFACTS[pack]:
            dest = pdir / fname
            if not dest.exists() or dest.stat().st_size < min_b:
                print(f"  downloading {pack}/{fname}...")
                download_file(url, dest)
        return pdir

    try:
        # 1) Speaker Diarization CAM++
        print("\n>>> STAGE 2: speaker_campplus")
        t0 = time.time()
        sp_dir = ensure("speaker_campplus")
        sp_res = verify_speaker_campplus(sp_dir, pcm, ort)
        st = "PASS" if sp_res["ok"] else "FAIL"
        if not sp_res["ok"]:
            all_ok = False
        print(f"  [{st}] speaker_campplus ({time.time() - t0:.1f}s) | {sp_res['detail']} | {sp_res['text']}")
        summary.append(("speaker_campplus", st, sp_res["text"], sp_res["detail"]))

        # 2) Multilingual OPUS-MT -> Vietnamese
        print("\n>>> STAGE 2: opus_mt_en_vi + opus_mt_mul_en + opus_mt_zh_en")
        en_vi = MarianOnnxRunner(ensure("opus_mt_en_vi"), ort, "opus_mt_en_vi")
        mul_en = MarianOnnxRunner(ensure("opus_mt_mul_en"), ort, "opus_mt_mul_en")
        zh_en = MarianOnnxRunner(ensure("opus_mt_zh_en"), ort, "opus_mt_zh_en")

        tests = [
            ("en->vi", "We need to leave right now before the storm arrives.", en_vi, None),
            ("en->vi_lock", "Hey __E0__, we need to leave right now!", en_vi, None),
            ("zh->en->vi (zh_en)", "我们必须马上离开这里。", zh_en, en_vi),
            ("zh->en->vi (mul_en)", "我们必须马上离开这里。", mul_en, en_vi),
            ("ja->en->vi (mul_en)", "今すぐここを出なければなりません。", mul_en, en_vi),
            ("ko->en->vi (mul_en)", "지금 당장 여기를 떠나야 해요.", mul_en, en_vi),
            ("fr->en->vi (mul_en)", "Nous devons partir immédiatement.", mul_en, en_vi),
        ]
        for label, src, first, second in tests:
            t0 = time.time()
            mid = first.translate(src)
            out = second.translate(mid) if second is not None else mid
            ok = len(out.strip()) >= 4
            if not ok:
                all_ok = False
            st = "PASS" if ok else "FAIL"
            detail = f"mid=\"{mid}\"" if second is not None else f"src=\"{src}\""
            print(f"  [{st}] {label:22s} ({(time.time() - t0)*1000:.0f}ms) | {detail} => VI: \"{out}\"")
            summary.append((label, st, out, detail))
    finally:
        if not keep_cache:
            for p in STAGE2_INFER_PACKS:
                pdir = cache_root / p
                if pdir.exists():
                    shutil.rmtree(pdir, ignore_errors=True)
    return all_ok, summary


def main() -> None:
    parser = argparse.ArgumentParser(description="QUANGLN TV Real ONNX Contract Verifier")
    parser.add_argument("--urls-only", action="store_true")
    parser.add_argument("--stage2", action="store_true")
    parser.add_argument("--packs", default=",".join(DEFAULT_INFER_PACKS))
    parser.add_argument("--wav", default="")
    parser.add_argument("--cache-dir", default="onnx_verify_cache")
    parser.add_argument("--keep-cache", action="store_true")
    args = parser.parse_args()

    urls_ok = check_all_urls()
    if args.urls_only:
        raise SystemExit(0 if urls_ok else 1)

    if np is None:
        raise SystemExit("numpy is required for ONNX inference verification (pip install numpy onnxruntime)")

    import onnxruntime as ort  # noqa: PLC0415

    wav_path = Path(args.wav)
    if not wav_path.exists():
        raise SystemExit(f"WAV file not found: {wav_path}")
    pcm = load_wav_16k_mono(wav_path)
    cache_root = Path(args.cache_dir)

    if args.stage2:
        print("\n=== CHECK 2: STAGE 2 REAL ONNX VERIFICATION (CAM++ & MULTILINGUAL OPUS-MT) ===")
        s2_ok, s2_summary = verify_stage2_multilingual(cache_root, pcm, ort, args.keep_cache)
        print("\n=== SUMMARY ===")
        for pack, st, txt, det in s2_summary:
            print(f"  {pack:24s} | {st:5s} | {txt or det}")
        raise SystemExit(0 if (urls_ok and s2_ok) else 1)

    packs = [p.strip() for p in args.packs.split(",") if p.strip()]

    print(f"\n=== CHECK 2: REAL ONNX SCHEMA & INFERENCE ({len(packs)} ARCHITECTURES) ===")
    all_ok = urls_ok
    summary = []
    for pack in packs:
        print(f"\n>>> PACK: {pack}")
        pdir = cache_root / pack
        t0 = time.time()
        try:
            for fname, min_b, url in PACK_ARTIFACTS[pack]:
                dest = pdir / fname
                if not dest.exists() or dest.stat().st_size < min_b:
                    print(f"  downloading {fname}...")
                    download_file(url, dest)
            if pack == "silero_vad":
                res = verify_silero(pdir, pcm, ort)
            elif pack.startswith("zipformer_"):
                res = verify_zipformer(pack, pdir, pcm, ort)
            elif pack.startswith("moonshine_"):
                res = verify_moonshine(pdir, pcm, ort)
            elif pack.startswith("whisper_"):
                res = verify_whisper(pdir, pcm, ort)
            elif pack == "sensevoice_small":
                res = verify_sensevoice(pdir, pcm, ort)
            else:
                res = {"ok": False, "detail": "unknown pack"}
            dt = time.time() - t0
            status = "PASS" if res["ok"] else "FAIL"
            if not res["ok"]:
                all_ok = False
            txt = res.get("text", "")
            print(f"  [{status}] {pack} ({dt:.1f}s) | {res.get('detail', '')}")
            if txt:
                print(f"  TRANSCRIPT: \"{txt}\"")
            summary.append((pack, status, txt, res.get("detail", "")))
        except Exception as exc:
            all_ok = False
            print(f"  [ERROR] {pack}: {type(exc).__name__}: {exc}")
            summary.append((pack, "ERROR", "", f"{type(exc).__name__}: {exc}"))
        finally:
            if not args.keep_cache and pdir.exists():
                shutil.rmtree(pdir, ignore_errors=True)

    print("\n=== SUMMARY ===")
    for pack, st, txt, det in summary:
        print(f"  {pack:24s} | {st:5s} | {txt or det}")
    raise SystemExit(0 if all_ok else 1)


if __name__ == "__main__":
    main()
