#!/usr/bin/env python3
"""QUANGLN TV — Async M3U/IPTV Playlist Aggregator & Live Stream Prober."""

from __future__ import annotations

import argparse
import asyncio
import json
import re
import sys
import time
import unicodedata
from datetime import datetime, timezone
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, unquote, urljoin

import aiohttp

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
if hasattr(sys.stderr, "reconfigure"):
    sys.stderr.reconfigure(encoding="utf-8")

ROOT_DIR = Path(__file__).resolve().parent
SOURCES_FILE = ROOT_DIR / "sources.json"
CUSTOM_SOURCES_FILE = ROOT_DIR / "custom_sources.json"
ALIASES_FILE = ROOT_DIR / "aliases.json"
DIST_DIR = ROOT_DIR / "dist"
OUTPUT_FILE = DIST_DIR / "channels.json"

DEFAULT_UA = (
    "Mozilla/5.0 (Linux; Android 14; Android TV) "
    "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
)
CONCURRENCY = 50
REQUEST_TIMEOUT_SEC = 4.0

ATTR_RE = re.compile(r'([\w-]+)\s*=\s*"([^"]*)"')

# Upgrade cropped 180x180 PostImg thumbnails to verified full-size direct URLs
POSTIMG_FULL_LOGO_MAP: dict[str, str] = {
    "https://i.postimg.cc/grHBjV9t/Gialai.png": "https://i.postimg.cc/FFMtPpTv/Gialai.png",
    "https://i.postimg.cc/14vcbJhC/KH1.png": "https://i.postimg.cc/3JTS4cLT/KH1.png",
    "https://i.postimg.cc/34pk2LsV/Logo-natv-2026.png": "https://i.postimg.cc/269nRM2k/Logo-natv-2026.png",
    "https://i.postimg.cc/8jwBQ42q/dnrt1.png": "https://i.postimg.cc/QdZ67n0x/dnrt1.png",
    "https://i.postimg.cc/870Rs5Pm/dnrt2.png": "https://i.postimg.cc/FK9DWdM8/dnrt2.png",
    "https://i.postimg.cc/HJN6GzyV/DN1.png": "https://i.postimg.cc/KzGwMscr/DN1.png",
    "https://i.postimg.cc/Mf75Q8r8/DN2.png": "https://i.postimg.cc/mkq5KLYh/DN2.png",
}

# Verified replacement logos for missing, dead, or broken upstream channel logos
CHANNEL_LOGO_OVERRIDES: dict[str, str] = {
    "bacninh": "https://raw.githubusercontent.com/HaNoiIPTV/HaNoiIPTV.m3u/refs/heads/master/BTV%20-%20Truy%E1%BB%81n%20h%C3%ACnh%20B%E1%BA%AFc%20Ninh.png",
    "khanhhoa": "https://upload.wikimedia.org/wikipedia/commons/3/3e/KTV_-_Kh%C3%A1nh_Ho%C3%A0.png",
    "lamdong1": "https://i.postimg.cc/f35Jkqv6/LD1.png",
    "lamdong2": "https://i.postimg.cc/n99zRFfP/LD2.png",
    "binhthuantv720p": "https://i.imgur.com/rbrLJtd.png",
    "aljazeera": "https://upload.wikimedia.org/wikipedia/en/thumb/f/f2/Aljazeera_eng.svg/500px-Aljazeera_eng.svg.png",
    "chefilacutite576p": "https://static.wikia.nocookie.net/logopedia/images/8/87/Antena_Play_symbol_white_2022.svg/revision/latest/scale-to-width-down/512",
    "deparintiro576p": "https://static.wikia.nocookie.net/logopedia/images/8/87/Antena_Play_symbol_white_2022.svg/revision/latest/scale-to-width-down/512",
    "crtvchile720p": "",
    "4kurd": "",
}


def normalize_logo_url(url: str, channel_id: str = "") -> str:
    if channel_id in CHANNEL_LOGO_OVERRIDES:
        return CHANNEL_LOGO_OVERRIDES[channel_id]
    cleaned = (url or "").strip()
    return POSTIMG_FULL_LOGO_MAP.get(cleaned, cleaned)


def strip_accents(text: str) -> str:
    text = text.replace("đ", "d").replace("Đ", "D")
    nfkd = unicodedata.normalize("NFKD", text)
    return "".join(ch for ch in nfkd if not unicodedata.combining(ch))


def normalize_key(text: str) -> str:
    cleaned = strip_accents(text).lower()
    cleaned = re.sub(r"\[[^\]]*\]|\([^\)]*\)", " ", cleaned)
    cleaned = re.sub(r"[^a-z0-9]+", " ", cleaned).strip()
    return cleaned


def slugify_id(text: str) -> str:
    s = strip_accents(text).lower()
    s = re.sub(r"[^a-z0-9]+", "", s)
    return s[:28] or "channel"


def make_short_label(name: str) -> str:
    tokens = [t for t in re.split(r"\s+", strip_accents(name).upper()) if t and t not in {"HD", "FHD", "SD", "4K", "TV"}]
    if not tokens:
        return strip_accents(name).upper()[:5] or "TV"
    if len(tokens) == 1:
        return tokens[0][:5]
    return (tokens[0][:3] + tokens[1][:2])[:5]


def pick_color(channel_id: str) -> str:
    palette = [
        "#DC2626", "#0891B2", "#2563EB", "#9333EA", "#16A34A",
        "#EA580C", "#DB2777", "#4F46E5", "#0F766E", "#0284C7",
    ]
    idx = sum(ord(c) for c in channel_id) % len(palette)
    return palette[idx]


def load_json(path: Path) -> dict[str, Any]:
    with path.open("r", encoding="utf-8") as f:
        return json.load(f)


class AliasResolver:
    def __init__(self, aliases_cfg: dict[str, Any]) -> None:
        self.meta: dict[str, dict[str, Any]] = aliases_cfg.get("channels", {})
        self.group_map: dict[str, str] = aliases_cfg.get("group_mapping", {})
        self.exact_lookup: dict[str, str] = {}
        self.token_lookup: list[tuple[str, str]] = []

        for cid, info in self.meta.items():
            self.exact_lookup[normalize_key(cid)] = cid
            self.exact_lookup[normalize_key(info.get("name", ""))] = cid
            for alias in info.get("aliases", []):
                norm = normalize_key(alias)
                if norm:
                    self.exact_lookup[norm] = cid
                    self.token_lookup.append((norm, cid))

        self.token_lookup.sort(key=lambda item: len(item[0]), reverse=True)

    def resolve(self, raw_name: str, tvg_id: str = "") -> tuple[str, bool]:
        for candidate in (tvg_id, raw_name):
            norm = normalize_key(candidate)
            if not norm:
                continue
            if norm in self.exact_lookup:
                return self.exact_lookup[norm], True
            stripped_quality = re.sub(r"\b(hd|fhd|sd|4k|1080p|720p|uhd)\b", "", norm).strip()
            if stripped_quality in self.exact_lookup:
                return self.exact_lookup[stripped_quality], True

        norm_name = f" {normalize_key(raw_name)} "
        for alias_norm, cid in self.token_lookup:
            if len(alias_norm) >= 4 and f" {alias_norm} " in norm_name:
                return cid, True

        return slugify_id(raw_name), False

    def map_group(self, raw_group: str) -> str:
        norm = normalize_key(raw_group)
        for key, mapped in self.group_map.items():
            if key in norm:
                return mapped
        return raw_group.strip() or "Tổng hợp"


def parse_inline_pipe_headers(raw_url: str) -> tuple[str, dict[str, str]]:
    if "|" not in raw_url:
        return raw_url.strip(), {}
    base_url, header_part = raw_url.split("|", 1)
    headers: dict[str, str] = {}
    parsed = parse_qs(header_part, keep_blank_values=False)
    for k, vals in parsed.items():
        if not vals:
            continue
        lk = k.strip().lower()
        val = unquote(vals[0].strip())
        if lk in ("referer", "referrer", "http-referrer"):
            headers["Referer"] = val
        elif lk in ("user-agent", "http-user-agent"):
            headers["User-Agent"] = val
        elif lk == "origin":
            headers["Origin"] = val
    return base_url.strip(), headers


def parse_m3u(content: str, source_name: str, resolver: AliasResolver, filter_to_aliases: bool) -> list[dict[str, Any]]:
    entries: list[dict[str, Any]] = []
    cur_attrs: dict[str, str] = {}
    cur_name = ""
    cur_headers: dict[str, str] = {}

    for raw_line in content.splitlines():
        line = raw_line.strip()
        if not line:
            continue
        if line.startswith("#EXTINF:"):
            cur_attrs = {k.lower(): v for k, v in ATTR_RE.findall(line)}
            if "," in line:
                cur_name = line.split(",", 1)[1].strip()
            else:
                cur_name = cur_attrs.get("tvg-name", "Unknown")
            cur_headers = {}
        elif line.startswith("#EXTVLCOPT:"):
            opt = line[len("#EXTVLCOPT:"):].strip()
            if "=" in opt:
                k, v = opt.split("=", 1)
                lk = k.strip().lower()
                if lk in ("http-referrer", "http-referer"):
                    cur_headers["Referer"] = v.strip()
                elif lk == "http-user-agent":
                    cur_headers["User-Agent"] = v.strip()
                elif lk == "http-origin":
                    cur_headers["Origin"] = v.strip()
        elif line.startswith("#"):
            continue
        else:
            if not cur_name:
                continue
            clean_url, pipe_headers = parse_inline_pipe_headers(line)
            if not clean_url.startswith(("http://", "https://")):
                cur_name = ""
                cur_headers = {}
                continue

            merged_headers = dict(cur_headers)
            merged_headers.update(pipe_headers)

            tvg_id = cur_attrs.get("tvg-id", "")
            tvg_name = cur_attrs.get("tvg-name", "") or cur_name
            cid, is_aliased = resolver.resolve(tvg_name, tvg_id)

            if filter_to_aliases and not is_aliased:
                cur_name = ""
                cur_headers = {}
                continue

            raw_group = cur_attrs.get("group-title", "").split(";")[0]
            entries.append(
                {
                    "channel_id": cid,
                    "raw_name": cur_name,
                    "group": resolver.map_group(raw_group),
                    "logo": cur_attrs.get("tvg-logo", ""),
                    "epg_id": tvg_id,
                    "source_name": source_name,
                    "url": clean_url,
                    "headers": merged_headers,
                }
            )
            cur_name = ""
            cur_attrs = {}
            cur_headers = {}

    return entries


async def fetch_text(session: aiohttp.ClientSession, url: str) -> str | None:
    try:
        async with session.get(url, headers={"User-Agent": DEFAULT_UA}, allow_redirects=True) as resp:
            if resp.status == 200:
                return await resp.text(errors="replace")
    except Exception:
        return None
    return None


def parse_hls_variant_metrics(manifest: str) -> tuple[int, float, int]:
    """Return peak (height, fps, bitrate_kbps) parsed from #EXT-X-STREAM-INF lines."""
    best_score = -1.0
    best_h = 0
    best_fps = 0.0
    best_kbps = 0
    for ln in manifest.splitlines():
        line = ln.strip()
        if not line.startswith("#EXT-X-STREAM-INF"):
            continue
        res_m = re.search(r"RESOLUTION\s*=\s*\d+x(\d+)", line)
        fps_m = re.search(r"FRAME-RATE\s*=\s*([0-9]+(?:\.[0-9]+)?)", line)
        bw_m = re.search(r"(?:^|[,:])BANDWIDTH\s*=\s*(\d+)", line)
        h = int(res_m.group(1)) if res_m else 0
        fps = float(fps_m.group(1)) if fps_m else 0.0
        kbps = int(int(bw_m.group(1)) / 1000) if bw_m else 0
        score = (1000.0 if fps >= 48.0 else 0.0) + h + (kbps / 20.0)
        if score > best_score:
            best_score = score
            best_h = h
            best_fps = fps
            best_kbps = kbps
    return best_h, round(best_fps, 2), best_kbps


def quality_first_score(stream: dict[str, Any]) -> float:
    fps = float(stream.get("fps") or 0.0)
    height = int(stream.get("height") or 0)
    kbps = int(stream.get("bitrate_kbps") or 0)
    latency = int(stream.get("latency_ms") or 500)
    return (1000.0 if fps >= 48.0 else 0.0) + height + (kbps / 20.0) - (min(latency, 2000) / 5.0)


def extract_first_uri(playlist_text: str, base_url: str, want_variant: bool) -> str | None:
    lines = [ln.strip() for ln in playlist_text.splitlines() if ln.strip()]
    if want_variant:
        expect_next = False
        for ln in lines:
            if ln.startswith("#EXT-X-STREAM-INF"):
                expect_next = True
            elif expect_next and not ln.startswith("#"):
                return urljoin(base_url, ln)
    for ln in lines:
        if not ln.startswith("#"):
            return urljoin(base_url, ln)
    return None


async def probe_hls_stream(
    session: aiohttp.ClientSession,
    semaphore: asyncio.Semaphore,
    candidate: dict[str, Any],
) -> dict[str, Any] | None:
    url = candidate["url"]
    req_headers = {"User-Agent": DEFAULT_UA}
    req_headers.update(candidate.get("headers") or {})

    async with semaphore:
        start = time.perf_counter()
        try:
            async with session.get(url, headers=req_headers, allow_redirects=True) as resp:
                if resp.status != 200:
                    return None
                manifest = await resp.text(errors="replace")
                if "#EXTM3U" not in manifest:
                    return None
                final_url = str(resp.url)

            peak_height, peak_fps, peak_kbps = parse_hls_variant_metrics(manifest)
            media_playlist = manifest
            media_base = final_url
            if "#EXT-X-STREAM-INF" in manifest:
                variant_url = extract_first_uri(manifest, final_url, want_variant=True)
                if not variant_url:
                    return None
                async with session.get(variant_url, headers=req_headers, allow_redirects=True) as vresp:
                    if vresp.status != 200:
                        return None
                    media_playlist = await vresp.text(errors="replace")
                    if "#EXTM3U" not in media_playlist:
                        return None
                    media_base = str(vresp.url)

            seg_url = extract_first_uri(media_playlist, media_base, want_variant=False)
            if seg_url:
                seg_headers = dict(req_headers)
                seg_headers["Range"] = "bytes=0-4095"
                async with session.get(seg_url, headers=seg_headers, allow_redirects=True) as sresp:
                    if sresp.status not in (200, 206):
                        return None
                    chunk = await sresp.content.read(1024)
                    if not chunk:
                        return None

            latency_ms = max(1, int((time.perf_counter() - start) * 1000))
            return {
                "type": "hls",
                "label": candidate.get("label") or candidate.get("source_name") or "HLS Stream",
                "url": url,
                "headers": candidate.get("headers") or {},
                "latency_ms": latency_ms,
                "fps": peak_fps,
                "height": peak_height,
                "bitrate_kbps": peak_kbps,
                "isp_tags": candidate.get("isp_tags") or [],
            }
        except Exception:
            return None


async def resolve_youtube_live_id(session: aiohttp.ClientSession, url: str) -> tuple[str | None, int]:
    start = time.perf_counter()
    try:
        async with session.get(url, headers={"User-Agent": DEFAULT_UA}, allow_redirects=True) as resp:
            latency = max(1, int((time.perf_counter() - start) * 1000))
            if resp.status == 200:
                html = await resp.text(errors="replace")
                m = re.search(r'"videoId"\s*:\s*"([a-zA-Z0-9_-]{11})"', html)
                if m:
                    return m.group(1), latency
            return None, latency
    except Exception:
        return None, 120


async def build_playlist(limit_probes: int | None = None) -> dict[str, Any]:
    sources_cfg = load_json(SOURCES_FILE)
    custom_cfg = load_json(CUSTOM_SOURCES_FILE)
    aliases_cfg = load_json(ALIASES_FILE)
    resolver = AliasResolver(aliases_cfg)

    timeout = aiohttp.ClientTimeout(total=REQUEST_TIMEOUT_SEC)
    connector = aiohttp.TCPConnector(limit=CONCURRENCY, ssl=False)
    semaphore = asyncio.Semaphore(CONCURRENCY)

    candidates_by_url: dict[str, dict[str, Any]] = {}
    channel_info: dict[str, dict[str, Any]] = {}

    # Seed metadata from aliases.json
    for cid, meta in aliases_cfg.get("channels", {}).items():
        channel_info[cid] = {
            "id": cid,
            "name": meta["name"],
            "short": meta.get("short") or make_short_label(meta["name"]),
            "group": meta.get("group", "Quốc gia"),
            "quality": meta.get("quality", "1080p"),
            "epg_id": meta.get("epg_id", ""),
            "color": meta.get("color") or pick_color(cid),
            "priority": meta.get("priority", 50),
            "logo": meta.get("logo", ""),
        }

    async with aiohttp.ClientSession(connector=connector, timeout=timeout) as session:
        # 1. Fetch remote M3U sources
        for src in sources_cfg.get("sources", []):
            if not src.get("enabled", True):
                continue
            urls_to_try = [src["url"], *src.get("fallback_urls", [])]
            content = None
            used_url = ""
            for u in urls_to_try:
                content = await fetch_text(session, u)
                if content and "#EXTM3U" in content:
                    used_url = u
                    break
            if not content:
                print(f"[WARN] Không tải được nguồn: {src['name']}")
                continue

            parsed = parse_m3u(
                content,
                source_name=src["name"],
                resolver=resolver,
                filter_to_aliases=bool(src.get("filter_to_aliases", False)),
            )

            max_candidates = src.get("max_candidates")
            if max_candidates is not None and int(max_candidates) > 0:
                filtered_parsed: list[dict[str, Any]] = []
                seen_cids: set[str] = set()
                for item in parsed:
                    rname = item["raw_name"]
                    if "[Geo-blocked]" in rname or "[Not 24/7]" in rname:
                        continue
                    cid_item = item["channel_id"]
                    if cid_item in seen_cids:
                        continue
                    seen_cids.add(cid_item)
                    filtered_parsed.append(item)

                def _logo_score(entry: dict[str, Any]) -> int:
                    logo_val = (entry.get("logo") or "").strip()
                    if logo_val and "i.postimg.cc" not in logo_val:
                        return 0
                    return 1

                filtered_parsed.sort(key=_logo_score)
                parsed = filtered_parsed[: int(max_candidates)]

            print(f"[OK] {src['name']} ({used_url}): chọn {len(parsed)} luồng")

            src_default_group = src.get("default_group")
            src_priority = int(src.get("channel_priority", 100))
            src_id = src.get("id", src["name"])

            for item in parsed:
                cid = item["channel_id"]
                if cid not in channel_info:
                    channel_info[cid] = {
                        "id": cid,
                        "name": item["raw_name"],
                        "short": make_short_label(item["raw_name"]),
                        "group": src_default_group or item["group"],
                        "quality": "1080p" if "1080" in item["raw_name"] or "HD" in item["raw_name"].upper() else "720p",
                        "epg_id": item["epg_id"],
                        "color": pick_color(cid),
                        "priority": src_priority,
                        "logo": normalize_logo_url(item["logo"]),
                        "source_id": src_id,
                    }
                else:
                    existing_logo = normalize_logo_url(channel_info[cid].get("logo") or "")
                    incoming_logo = normalize_logo_url(item.get("logo") or "")
                    if incoming_logo and (not existing_logo or ("i.postimg.cc" in existing_logo and "i.postimg.cc" not in incoming_logo)):
                        channel_info[cid]["logo"] = incoming_logo
                    elif existing_logo != (channel_info[cid].get("logo") or ""):
                        channel_info[cid]["logo"] = existing_logo

                u = item["url"]
                if u not in candidates_by_url:
                    candidates_by_url[u] = {
                        "channel_id": cid,
                        "url": u,
                        "headers": item["headers"],
                        "label": item["source_name"],
                        "source_name": item["source_name"],
                    }

        # 2. Add curated HLS and optional ISP local templates
        for item in custom_cfg.get("curated_hls", []):
            cid = item["channel_id"]
            u = item["url"]
            candidates_by_url[u] = {
                "channel_id": cid,
                "url": u,
                "headers": item.get("headers") or {},
                "label": item.get("label", "Curated HLS"),
                "source_name": item.get("label", "Curated HLS"),
            }

        for item in custom_cfg.get("isp_local_templates", []):
            if item.get("enabled", False):
                cid = item["channel_id"]
                u = item["url"]
                candidates_by_url[u] = {
                    "channel_id": cid,
                    "url": u,
                    "headers": item.get("headers") or {},
                    "label": item.get("label", "ISP Local"),
                    "source_name": item.get("label", "ISP Local"),
                }

        probe_list = list(candidates_by_url.values())
        if limit_probes is not None and limit_probes > 0:
            # Prioritize aliased channels first when limiting
            probe_list.sort(key=lambda x: channel_info.get(x["channel_id"], {}).get("priority", 999))
            probe_list = probe_list[:limit_probes]

        print(f"[PROBE] Bắt đầu kiểm tra sống {len(probe_list)} luồng (concurrency={CONCURRENCY}, timeout={REQUEST_TIMEOUT_SEC}s)...")
        tasks = [probe_hls_stream(session, semaphore, cand) for cand in probe_list]
        results = await asyncio.gather(*tasks)

        live_streams_by_channel: dict[str, list[dict[str, Any]]] = {}
        live_count = 0
        for cand, res in zip(probe_list, results):
            if res is not None:
                live_count += 1
                live_streams_by_channel.setdefault(cand["channel_id"], []).append(res)

        print(f"[PROBE] Hoàn tất: {live_count}/{len(probe_list)} luồng HLS sống thực tế.")

        # 3. Sort HLS streams ascending by latency_ms, then append YouTube Live fallbacks at the end
        yt_items = custom_cfg.get("youtube_fallbacks", [])
        yt_tasks = [resolve_youtube_live_id(session, item["url"]) for item in yt_items]
        yt_results = await asyncio.gather(*yt_tasks)

        for item, (video_id, latency_ms) in zip(yt_items, yt_results):
            cid = item["channel_id"]
            if cid not in channel_info:
                continue
            yt_entry: dict[str, Any] = {
                "type": "youtube",
                "label": item.get("label", "YouTube Live"),
                "url": item["url"],
                "headers": item.get("headers") or {},
                "latency_ms": latency_ms,
            }
            if video_id:
                yt_entry["video_id"] = video_id
            live_streams_by_channel.setdefault(cid, []).append(yt_entry)

    # Apply per-source max_live_channels cap keeping the fastest streams
    source_caps: dict[str, int] = {
        s.get("id", s["name"]): int(s["max_live_channels"])
        for s in sources_cfg.get("sources", [])
        if s.get("max_live_channels")
    }
    capped_allowed_cids: set[str] | None = None
    if source_caps:
        grouped_live: dict[str, list[tuple[int, str]]] = {}
        for cid, meta in channel_info.items():
            sid = meta.get("source_id")
            if sid and sid in source_caps and live_streams_by_channel.get(cid):
                best_ms = min(st["latency_ms"] for st in live_streams_by_channel[cid])
                grouped_live.setdefault(sid, []).append((best_ms, cid))
        kept_by_cap: set[str] = set()
        excluded_by_cap: set[str] = set()
        for sid, pairs in grouped_live.items():
            pairs.sort(key=lambda x: x[0])
            cap = source_caps[sid]
            for idx, (_, cid) in enumerate(pairs):
                if idx < cap:
                    kept_by_cap.add(cid)
                else:
                    excluded_by_cap.add(cid)
        capped_allowed_cids = excluded_by_cap

    # Assemble final channels list (only channels with at least 1 working/fallback stream)
    final_channels: list[dict[str, Any]] = []
    for cid, meta in channel_info.items():
        if capped_allowed_cids and cid in capped_allowed_cids:
            continue
        streams = live_streams_by_channel.get(cid, [])
        if not streams:
            continue
        hls_streams = sorted(
            [s for s in streams if s["type"] != "youtube"],
            key=quality_first_score,
            reverse=True,
        )
        yt_streams = [s for s in streams if s["type"] == "youtube"]
        ordered_streams = hls_streams + yt_streams

        top = ordered_streams[0] if ordered_streams else {}
        top_h = int(top.get("height") or 0)
        top_fps = float(top.get("fps") or 0.0)
        computed_quality = meta["quality"]
        if top_h > 0:
            computed_quality = f"{top_h}p50" if top_fps >= 48.0 else f"{top_h}p"

        final_channels.append(
            {
                "id": cid,
                "name": meta["name"],
                "short": meta["short"],
                "group": meta["group"],
                "quality": computed_quality,
                "epg_id": meta["epg_id"],
                "color": meta["color"],
                "logo": normalize_logo_url(meta.get("logo", ""), cid),
                "priority": meta.get("priority", 100),
                "streams": ordered_streams,
            }
        )

    final_channels.sort(key=lambda c: (c["priority"], c["name"]))
    for ch in final_channels:
        ch.pop("priority", None)

    return {
        "updated_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "schema_version": "3.0",
        "pipeline": "github-actions-aiohttp-validator",
        "channel_count": len(final_channels),
        "channels": final_channels,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Build verified QUANGLN TV channels.json")
    parser.add_argument("--limit", type=int, default=None, help="Limit number of HLS probes for quick testing")
    parser.add_argument("--out", type=Path, default=OUTPUT_FILE, help="Output JSON file path")
    args = parser.parse_args()

    payload = asyncio.run(build_playlist(limit_probes=args.limit))
    args.out.parent.mkdir(parents=True, exist_ok=True)
    with args.out.open("w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)

    print(f"[DONE] Đã xuất {payload['channel_count']} kênh vào {args.out}")


if __name__ == "__main__":
    main()
