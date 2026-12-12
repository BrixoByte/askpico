"""Manual check, not part of the test suite: synthesizes 20 sample answers with the real Kokoro
engine for each prosody style and prints the Kokoro speed, measured duration and the pause that
follows each sentence. Run from the voice-service folder with a Python that has misaki/onnxruntime."""

import sys
import warnings
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
warnings.filterwarnings("ignore")

from app.config import STYLE_SPEEDS, style_speed
from app.pipeline.pauses import pause_after
from app.tts.kokoro_en import KokoroEnglishEngine

SAMPLES = [
    "Hello there! How can I help you today?",
    "Sure, the capital of Pakistan is Islamabad.",
    "That's a great question, let me think about it.",
    "I'm sorry to hear that. Do you want to talk about it?",
    "Wow, that's really good news!",
    "Okay, here's the short version.",
    "It costs about five dollars.",
    "Don't worry, we can fix this together.",
    "The meeting moved to three thirty PM.",
    "Yes, I can hear you loud and clear.",
    "Honestly, I'd try the simpler option first.",
    "That sounds tough, I really hope it gets better.",
    "Got it. Anything else?",
    "The file is ready, you can download it now.",
    "Be careful with that step, it's easy to miss.",
    "Thanks for telling me that.",
    "Quick note: the deadline is Friday.",
    "Good morning! What would you like to do?",
    "I think you're right about that.",
    "Let's take it one step at a time.",
]

engine = KokoroEnglishEngine(
    "models/kokoro/kokoro-v1.0.fp16.onnx", "models/kokoro/voices-v1.0.bin", "models/kokoro/tokenizer.json"
)
engine.load()

print("style, kokoro_speed, mean_duration_ms, pauses_after_sentences(ms)")
for style in ["normal", "whisper", "excited", "sad", "soft", "serious"]:
    speed = style_speed(style)
    durations, pauses = [], []
    for text in SAMPLES:
        result = engine.synthesize(text, speed)
        durations.append(result.duration_ms)
        pauses.append(pause_after(text, 300, 380))
    mean = sum(durations) // len(durations)
    print(f"{style}, {speed if speed is not None else 1.0}, {mean}, {sorted(set(pauses))}")
print("table:", STYLE_SPEEDS)
