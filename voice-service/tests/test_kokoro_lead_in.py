import numpy as np

from app.tts.kokoro_en import LEAD_PAD_SAMPLES, LEAD_IN, trim_lead_in


def test_trims_silent_lead_in_but_keeps_pad_before_first_voiced_sample():
    audio = np.zeros(24000, dtype=np.float32)
    audio[12000:] = 0.5
    trimmed = trim_lead_in(audio)
    assert len(trimmed) == 24000 - 12000 + LEAD_PAD_SAMPLES
    assert trimmed[LEAD_PAD_SAMPLES] == 0.5


def test_all_silent_audio_is_returned_unchanged():
    audio = np.zeros(1000, dtype=np.float32)
    assert len(trim_lead_in(audio)) == 1000


def test_lead_in_is_ellipsis_prefix():
    assert LEAD_IN.strip() == "..."
