"""Benchmark harness: per model — load time, RTF, peak RAM, plus license
record. Runs the fixed 10-sentence sets; writes benchmark_result.json and
listening-test clips for the Urdu set.

Usage: python -m app.bench.benchmark [--clips]
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import threading

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..")))

import numpy as np
import soundfile as sf

from app.bench.sentences import EN_SENTENCES, UR_SENTENCES

LICENSES = {
    "kokoro-82m-fp16": {
        "license": "Apache-2.0",
        "espeak_required": False,
        "commercial_use": True,
        "notes": "phonemization via misaki (Apache-2.0), no espeak anywhere",
    },
    "mms-tts-urd-script_arabic": {
        "license": "CC-BY-NC-4.0",
        "espeak_required": False,
        "commercial_use": False,
        "notes": "TEMPORARY testing stand-in only; production use blocked until owner's trained Pico voice",
    },
}


def ram_bytes() -> int:
    try:
        import psutil

        return psutil.Process().memory_info().rss
    except Exception:
        return 0


def bench_engine(name: str, engine, sentences: list[str], out_dir: str, write_clips: bool) -> dict:
    ram_before = ram_bytes()
    t0 = time.monotonic()
    engine.load()
    load_ms = (time.monotonic() - t0) * 1000

    result = {
        "model": name,
        "status": engine.status().value,
        "load_ms": round(load_ms, 1),
        "ram_delta_mb": round((ram_bytes() - ram_before) / 1e6, 1),
        "license": LICENSES.get(name, {}),
        "runs": [],
    }
    if engine.status().value != "available":
        return result

    # Warm-up run is excluded from the median.
    engine.synthesize(sentences[0])
    for i, sentence in enumerate(sentences):
        t0 = time.monotonic()
        audio = engine.synthesize(sentence)
        wall_ms = (time.monotonic() - t0) * 1000
        rtf = wall_ms / audio.duration_ms if audio.duration_ms else float("inf")
        result["runs"].append(
            {
                "i": i,
                "chars": len(sentence),
                "audio_ms": audio.duration_ms,
                "wall_ms": round(wall_ms, 1),
                "rtf": round(rtf, 3),
            }
        )
        if write_clips:
            samples = np.frombuffer(audio.pcm16, dtype=np.int16).astype(np.float32) / 32768.0
            os.makedirs(out_dir, exist_ok=True)
            sf.write(os.path.join(out_dir, f"{name}_{i:02d}.wav"), samples, audio.sample_rate)

    rtfs = sorted(r["rtf"] for r in result["runs"])
    result["rtf_median"] = round(rtfs[len(rtfs) // 2], 3)
    result["rtf_p90"] = round(rtfs[int(len(rtfs) * 0.9)], 3)
    total_audio = sum(r["audio_ms"] for r in result["runs"])
    total_wall = sum(r["wall_ms"] for r in result["runs"])
    result["cpu_seconds_per_audio_minute"] = round(total_wall / 1000 / (total_audio / 60000), 1) if total_audio else 0
    return result


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--clips", action="store_true", help="write listening test wav clips")
    parser.add_argument("--threads", type=int, default=int(os.environ.get("MODEL_THREADS", "1")))
    parser.add_argument("--out", default="benchmark_result.json")
    args = parser.parse_args()

    from app.config import load_config
    from app.tts.kokoro_en import KokoroEnglishEngine
    from app.tts.mms_ur import MmsUrduEngine

    config = load_config()
    results = {
        "machine": {
            "threads": args.threads,
            "python": sys.version.split()[0],
        },
        "models": [],
    }

    en = KokoroEnglishEngine(
        config.english_model_path,
        config.english_voices_path,
        config.english_vocab_path,
        voice=config.english_voice,
        threads=args.threads,
    )
    results["models"].append(
        bench_engine("kokoro-82m-fp16", en, EN_SENTENCES, "listening_clips/en", args.clips)
    )
    del en

    ur = MmsUrduEngine(config.urdu_model_path, config.urdu_vocab_path, threads=args.threads)
    results["models"].append(
        bench_engine("mms-tts-urd-script_arabic", ur, UR_SENTENCES, "listening_clips/ur", args.clips)
    )

    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump(results, fh, indent=2, ensure_ascii=False)
    print(json.dumps({m["model"]: {"rtf_median": m.get("rtf_median"), "load_ms": m["load_ms"], "status": m["status"]} for m in results["models"]}, indent=2))


if __name__ == "__main__":
    main()
