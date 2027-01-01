#!/usr/bin/env python3
"""
Resilient wrapper for generating hanon-standard-pack-v1.zip using the exact same
track/concat/manifest pipeline as tools/accent_pack/generate_accent_pack.py,
without modifying tools/accent_pack/** (keeping accent-pack-v1 untouched).

Adds gentle request pacing, per-voice retry backoff, and process-level healthy
fallback voices so a voice-specific Edge TTS outage (e.g. en-AU-WilliamNeural
returning close code 1006) does not stall or break pack generation.
"""
from __future__ import annotations

import argparse
import asyncio
import sys
from pathlib import Path

import edge_tts

ACCENT_PACK_DIR = Path(__file__).resolve().parents[1] / "accent_pack"
sys.path.insert(0, str(ACCENT_PACK_DIR))

import generate_accent_pack as base_gen  # noqa: E402

FALLBACK_VOICES: dict[str, list[str]] = {
    "en-AU-WilliamNeural": [
        "en-AU-WilliamMultilingualNeural",
        "en-NZ-MitchellNeural",
        "en-GB-ThomasNeural",
    ],
    "en-AU-NatashaNeural": [
        "en-NZ-MollyNeural",
        "en-GB-LibbyNeural",
    ],
    "en-GB-RyanNeural": [
        "en-GB-ThomasNeural",
        "en-IE-ConnorNeural",
    ],
    "en-GB-SoniaNeural": [
        "en-GB-LibbyNeural",
        "en-GB-MaisieNeural",
    ],
}

_resolved_voice: dict[str, str] = {}
_fallback_logged: set[tuple[str, str]] = set()


async def resilient_synthesize_with_retry(
    text: str,
    voice: str,
    out_path: Path,
    retries: int = 2,
) -> None:
    await asyncio.sleep(0.1)
    primary = voice
    resolved = _resolved_voice.get(primary)
    fallbacks = FALLBACK_VOICES.get(primary, [])
    candidates: list[str] = []
    if resolved:
        candidates.append(resolved)
    for v in [primary, *fallbacks]:
        if v not in candidates:
            candidates.append(v)

    last_err: Exception | None = None
    for candidate in candidates:
        for attempt in range(1, retries + 1):
            try:
                communicate = edge_tts.Communicate(text=text, voice=candidate)
                await communicate.save(str(out_path))
                if out_path.exists() and out_path.stat().st_size > 200:
                    _resolved_voice[primary] = candidate
                    if candidate != primary and (primary, candidate) not in _fallback_logged:
                        _fallback_logged.add((primary, candidate))
                        print(f"[fallback] {primary} -> {candidate}", flush=True)
                    return
                raise RuntimeError(f"Empty audio generated for: {text[:40]}")
            except Exception as err:  # noqa: BLE001
                last_err = err
                if attempt < retries:
                    backoff = 1.5 * attempt
                    print(
                        f"[retry {attempt}/{retries}] {candidate} failed ({err}); sleeping {backoff:.1f}s...",
                        flush=True,
                    )
                    await asyncio.sleep(backoff)
                else:
                    print(
                        f"[voice-failed] {candidate} failed after {retries} attempts ({err})",
                        flush=True,
                    )
    raise RuntimeError(f"Failed TTS for {primary} and all fallbacks {candidates}: {last_err}")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Generate standard core UK/AU 4-speaker drill pack with voice fallbacks"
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
    parser.add_argument("--concurrency", type=int, default=3)
    args = parser.parse_args()

    base_gen.synthesize_with_retry = resilient_synthesize_with_retry
    asyncio.run(base_gen.run_generation(args.data, args.output, args.concurrency))


if __name__ == "__main__":
    main()
