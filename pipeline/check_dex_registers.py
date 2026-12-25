#!/usr/bin/env python3
"""Check compiled Android APK DEX method register budgets using dexdump.

Usage:
    python pipeline/check_dex_registers.py --max-regs 235 app-mobile-debug.apk app-tv-debug.apk
"""

from __future__ import annotations

import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path
from typing import Iterable, List, Optional, Tuple


CLASS_RE = re.compile(r"Class descriptor\s*:\s*'([^']+)'")
DIRECT_OR_VIRTUAL_RE = re.compile(r"^\s*(Direct|Virtual) methods\s*-")
NAME_RE = re.compile(r"^\s*name\s*:\s*'([^']+)'")
TYPE_RE = re.compile(r"^\s*type\s*:\s*'([^']+)'")
REGISTERS_RE = re.compile(r"^\s*registers\s*:\s*(\d+)")


def find_dexdump() -> str:
    env_dirs: List[str] = []
    for var in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        val = os.environ.get(var)
        if val:
            env_dirs.append(val)

    which_hit = shutil.which("dexdump") or shutil.which("dexdump.exe")
    if which_hit:
        return which_hit

    exe_name = "dexdump.exe" if os.name == "nt" else "dexdump"
    candidates: List[str] = []
    for root in env_dirs:
        candidates.extend(glob.glob(os.path.join(root, "build-tools", "*", exe_name)))

    # Common local SDK locations (Windows / Linux / macOS)
    candidates.extend(glob.glob(os.path.join(r"C:\Android", "build-tools", "*", exe_name)))
    candidates.extend(
        glob.glob(
            os.path.join(
                os.environ.get("LOCALAPPDATA", ""),
                "Android",
                "Sdk",
                "build-tools",
                "*",
                exe_name,
            )
        )
    )
    candidates.extend(
        glob.glob(os.path.expanduser(f"~/Android/Sdk/build-tools/*/{exe_name}"))
    )

    valid = sorted(set(p for p in candidates if os.path.isfile(p)), reverse=True)
    if valid:
        return valid[0]

    raise FileNotFoundError(
        "Could not locate dexdump. Set ANDROID_HOME/ANDROID_SDK_ROOT or add build-tools to PATH."
    )


def scan_dex_file(
    dexdump: str,
    dex_path: str,
    package_prefix: str,
) -> Tuple[int, List[Tuple[int, str, str]]]:
    proc = subprocess.run(
        [dexdump, "-d", dex_path],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if proc.returncode != 0:
        raise RuntimeError(
            f"dexdump failed on {dex_path} (exit {proc.returncode}): {proc.stderr.strip()[:400]}"
        )

    current_class = ""
    current_method = ""
    current_type = ""
    in_methods = False
    method_count = 0
    results: List[Tuple[int, str, str]] = []

    for line in proc.stdout.splitlines():
        m_class = CLASS_RE.search(line)
        if m_class:
            current_class = m_class.group(1)
            in_methods = False
            current_method = ""
            current_type = ""
            continue

        if DIRECT_OR_VIRTUAL_RE.match(line):
            in_methods = True
            current_method = ""
            current_type = ""
            continue

        if not in_methods or not current_class.startswith(package_prefix):
            continue

        m_name = NAME_RE.match(line)
        if m_name:
            current_method = m_name.group(1)
            continue

        m_type = TYPE_RE.match(line)
        if m_type:
            current_type = m_type.group(1)
            continue

        m_reg = REGISTERS_RE.match(line)
        if m_reg and current_method:
            regs = int(m_reg.group(1))
            method_count += 1
            results.append((regs, f"{current_class}.{current_method}", current_type))
            current_method = ""
            current_type = ""

    return method_count, results


def scan_apk(
    dexdump: str,
    apk_path: Path,
    package_prefix: str,
    max_regs: int,
    top_n: int,
) -> Tuple[bool, int, int, int]:
    if not apk_path.is_file():
        print(f"[ERROR] APK not found: {apk_path}", file=sys.stderr)
        return False, 0, 0, 0

    total_methods = 0
    all_entries: List[Tuple[int, str, str]] = []

    with tempfile.TemporaryDirectory(prefix="dex_check_") as tmpdir:
        with zipfile.ZipFile(apk_path, "r") as zf:
            dex_names = sorted(
                n for n in zf.namelist() if re.fullmatch(r"classes\d*\.dex", n)
            )
            if not dex_names:
                print(f"[ERROR] No classes*.dex found in {apk_path}", file=sys.stderr)
                return False, 0, 0, 0
            for dex_name in dex_names:
                extracted = zf.extract(dex_name, tmpdir)
                count, entries = scan_dex_file(dexdump, extracted, package_prefix)
                total_methods += count
                all_entries.extend(entries)

    all_entries.sort(key=lambda x: x[0], reverse=True)
    peak = all_entries[0][0] if all_entries else 0
    violations = [e for e in all_entries if e[0] >= max_regs]

    status = "FAIL" if violations else "PASS"
    print(
        f"[{status}] {apk_path.name}: {total_methods} methods in {package_prefix}*, "
        f"max={peak} regs, threshold<{max_regs}, violations={len(violations)}"
    )
    for regs, sig, desc in all_entries[:top_n]:
        marker = "  !!" if regs >= max_regs else "    "
        print(f"{marker} {regs:4d}  {sig}")

    return len(violations) == 0, total_methods, peak, len(violations)


def parse_args(argv: Optional[Iterable[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Verify APK DEX method register counts stay under a safe threshold."
    )
    parser.add_argument(
        "--max-regs",
        type=int,
        default=235,
        help="Fail if any matching method has registers >= this value (default: 235).",
    )
    parser.add_argument(
        "--package",
        default="Lcom/quangln/tv/",
        help="DEX class descriptor prefix to inspect (default: Lcom/quangln/tv/).",
    )
    parser.add_argument(
        "--top",
        type=int,
        default=8,
        help="Number of top methods to print per APK (default: 8).",
    )
    parser.add_argument(
        "apks",
        nargs="+",
        help="One or more APK file paths (supports globs).",
    )
    return parser.parse_args(argv)


def main(argv: Optional[Iterable[str]] = None) -> int:
    args = parse_args(argv)
    dexdump = find_dexdump()
    print(f"Using dexdump: {dexdump}")

    apk_paths: List[Path] = []
    for item in args.apks:
        matched = sorted(glob.glob(item))
        if matched:
            apk_paths.extend(Path(m) for m in matched)
        else:
            apk_paths.append(Path(item))

    all_ok = True
    for apk_path in apk_paths:
        ok, _, _, _ = scan_apk(dexdump, apk_path, args.package, args.max_regs, args.top)
        if not ok:
            all_ok = False

    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
