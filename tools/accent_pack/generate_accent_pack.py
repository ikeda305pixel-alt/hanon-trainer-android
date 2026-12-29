#!/usr/bin/env python3
"""
Generate the copyright-clean UK/AU 4-speaker original drill audio pack using edge-tts + ffmpeg.
Produces a compact ZIP (32kbps / 24kHz / mono MP3) containing manifest.json and audio/*.mp3.
"""
from __future__ import annotations

import argparse
import asyncio
import datetime as dt
import json
import subprocess
import tempfile
import zipfile
from pathlib import Path

import edge_tts


async def synthesize_with_retry(text: str, voice: str, out_path: Path, retries: int = 3) -> None:
    last_err: Exception | None = None
    for attempt in range(1, retries + 1):
        try:
            communicate = edge_tts.Communicate(text=text, voice=voice)
            await communicate.save(str(out_path))
            if out_path.exists() and out_path.stat().st_size > 200:
                return
            raise RuntimeError(f"Empty audio generated for: {text[:40]}")
        except Exception as err:  # noqa: BLE001
            last_err = err
            await asyncio.sleep(1.5 * attempt)
    raise RuntimeError(f"Failed TTS after {retries} attempts ({voice}): {last_err}")


def create_silence(duration_sec: float, out_path: Path) -> None:
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-f",
            "lavfi",
            "-i",
            "anullsrc=r=24000:cl=mono",
            "-t",
            f"{duration_sec:.2f}",
            "-ar",
            "24000",
            "-ac",
            "1",
            "-b:a",
            "32k",
            str(out_path),
        ],
        check=True,
    )


def concat_mp3(segments: list[Path], output_mp3: Path, temp_dir: Path) -> None:
    list_file = temp_dir / f"{output_mp3.stem}_list.txt"
    with list_file.open("w", encoding="utf-8") as fh:
        for seg in segments:
            fh.write(f"file '{seg.as_posix()}'\n")
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-f",
            "concat",
            "-safe",
            "0",
            "-i",
            str(list_file),
            "-ar",
            "24000",
            "-ac",
            "1",
            "-b:a",
            "32k",
            str(output_mp3),
        ],
        check=True,
    )


async def build_track(
    drill: dict,
    speaker: dict,
    pause_short: Path,
    pause_answer: Path,
    output_dir: Path,
    work_dir: Path,
    semaphore: asyncio.Semaphore,
) -> dict:
    track_id = f"{drill['id']}_{speaker['id']}"
    file_name = f"audio/{track_id}.mp3"
    out_mp3 = output_dir / file_name
    out_mp3.parent.mkdir(parents=True, exist_ok=True)
    voice = speaker["voice"]

    track_work = work_dir / track_id
    track_work.mkdir(parents=True, exist_ok=True)

    spoken_parts: list[tuple[str, Path]] = [
        (f"Unit {drill['unit_number']}. {drill['title']}.", pause_short),
        (f"Model. {drill['model']}", pause_short),
    ]
    for idx, item in enumerate(drill["items"], start=1):
        spoken_parts.append((f"{idx}. {item['cue']}", pause_answer))
        spoken_parts.append((item["answer"], pause_short))

    async with semaphore:
        segments: list[Path] = []
        for idx, (text, trailing_pause) in enumerate(spoken_parts):
            seg_path = track_work / f"seg_{idx:02d}.mp3"
            await synthesize_with_retry(text, voice, seg_path)
            segments.append(seg_path)
            segments.append(trailing_pause)

        await asyncio.to_thread(concat_mp3, segments, out_mp3, track_work)

    return {
        "id": track_id,
        "unitNumber": drill["unit_number"],
        "patternIndex": drill["pattern_index"],
        "speakerId": speaker["id"],
        "accent": speaker["accent"],
        "title": drill["title"],
        "grammarFocus": drill["grammar_focus"],
        "fileName": file_name,
        "modelSentence": drill["model"],
    }


async def run_generation(data_path: Path, output_zip: Path, concurrency: int) -> None:
    spec = json.loads(data_path.read_text(encoding="utf-8"))
    speakers = spec["speakers"]
    drills = spec["drills"]
    answer_pause_sec = float(spec.get("pause_seconds", 2.5))

    output_zip.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="hanon_accent_") as tmp:
        tmp_path = Path(tmp)
        pack_root = tmp_path / "pack"
        work_root = tmp_path / "work"
        pack_root.mkdir(parents=True, exist_ok=True)
        work_root.mkdir(parents=True, exist_ok=True)

        pause_short = work_root / "pause_short.mp3"
        pause_answer = work_root / "pause_answer.mp3"
        create_silence(0.9, pause_short)
        create_silence(answer_pause_sec, pause_answer)

        semaphore = asyncio.Semaphore(concurrency)
        tasks = [
            build_track(drill, speaker, pause_short, pause_answer, pack_root, work_root, semaphore)
            for drill in drills
            for speaker in speakers
        ]
        print(f"Generating {len(tasks)} tracks ({len(drills)} drills x {len(speakers)} speakers)...")
        tracks = await asyncio.gather(*tasks)

        manifest = {
            "version": spec.get("version", "1"),
            "generatedAt": dt.datetime.now(dt.timezone.utc).isoformat(),
            "speakers": speakers,
            "tracks": sorted(
                tracks,
                key=lambda t: (t["unitNumber"], t["patternIndex"], t["speakerId"]),
            ),
        }
        (pack_root / "manifest.json").write_text(
            json.dumps(manifest, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )

        with zipfile.ZipFile(output_zip, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for item in sorted(pack_root.rglob("*")):
                if item.is_file():
                    zf.write(item, arcname=item.relative_to(pack_root).as_posix())

        size_mb = output_zip.stat().st_size / (1024 * 1024)
        print(f"Done: {output_zip} ({size_mb:.2f} MB, {len(tracks)} tracks)")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate UK/AU multi-speaker original Hanon drill pack")
    parser.add_argument(
        "--data",
        type=Path,
        default=Path(__file__).with_name("original_drills.json"),
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=Path("dist/hanon-uk-au-pack-v1.zip"),
    )
    parser.add_argument("--concurrency", type=int, default=4)
    args = parser.parse_args()
    asyncio.run(run_generation(args.data, args.output, args.concurrency))


if __name__ == "__main__":
    main()
