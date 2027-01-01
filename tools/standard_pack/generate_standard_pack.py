#!/usr/bin/env python3
"""
Resilient wrapper for generating hanon-standard-pack-v1.zip using the exact same
track/concat/manifest pipeline as tools/accent_pack/generate_accent_pack.py,
without modifying tools/accent_pack/** (keeping accent-pack-v1 untouched).

Adds gentle request pacing, jittered exponential backoff, and up to 8 retries
to handle transient edge-tts WebSocket disconnects (close code 1006 / throttling).
"""
from __future__ import annotations

import argparse
import asyncio
import random
import sys
from pathlib import Path

import edge_tts

ACCENT_PACK_DIR = Path(__file__).resolve().parents[1] / "accent_pack"
sys.path.insert(0, str(ACCENT_PACK_DIR))

import generate_accent_pack as base_gen  # noqa: E402


async def resilient_synthesize_with_retry(
    text: str,
    voice: str,
    out_path: Path,
    retries: int = 8,
) -> None:
    last_err: Exception | None = None
    await asyncio.sleep(0.25)
    for attempt in range(1, retries + 1):
        try:
            communicate = edge_tts.Communicate(text=text, voice=voice)
            await communicate.save(str(out_path))
            if out_path.exists() and out_path.stat().st_size > 200:
                return
            raise RuntimeError(f"Empty audio generated for: {text[:40]}")
        except Exception as err:  # noqa: BLE001
            last_err = err
            if attempt >= retries:
                break
            backoff = min(45.0, 2.0 * (1.7 ** (attempt - 1))) + random.uniform(0.3, 1.5)
            print(
                f"[retry {attempt}/{retries}] {voice} failed ({err}); sleeping {backoff:.1f}s...",
                flush=True,
            )
            await asyncio.sleep(backoff)
    raise RuntimeError(f"Failed TTS after {retries} attempts ({voice}): {last_err}")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Generate standard core UK/AU 4-speaker drill pack with resilient retries"
    )
    parser.add_argument(
        "--data",
        type=Path,
        default=Path(__file__).with_name("standard_drills.json"),
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=Path("dist/hanon-standard-pack-v1.zip"),
    )
    parser.add_argument("--concurrency", type=int, default=2)
    args = parser.parse_args()

    base_gen.synthesize_with_retry = resilient_synthesize_with_retry
    asyncio.run(base_gen.run_generation(args.data, args.output, args.concurrency))


if __name__ == "__main__":
    main()
