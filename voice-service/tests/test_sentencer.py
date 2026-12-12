import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.pipeline.sentencer import Sentencer


def collect(feeds, cls=Sentencer):
    s = cls()
    out = []
    for d in feeds:
        out.extend(s.feed(d))
    out.extend(s.flush())
    return out


def test_single_delta_complete_sentence():
    assert collect(["Hello world."]) == ["Hello world."]


def test_streaming_split_across_deltas():
    out = collect(["Hello wor", "ld. How ar", "e you?"])
    assert out == ["Hello world.", "How are you?"]


def test_terminal_at_buffer_end_waits_for_more():
    s = Sentencer()
    assert s.feed("Hello.") == []  # nothing yet — could be end or more
    out = s.feed(" Next.")
    assert out == ["Hello."]



def test_decimal_not_split():
    out = collect(["The price is 3.5 dollars today."])
    assert out == ["The price is 3.5 dollars today."]


def test_flush_emits_incomplete_tail():
    assert collect(["incomplete sentence without end"]) == ["incomplete sentence without end"]


def test_newline_is_boundary():
    out = collect(["first line\nsecond line."])
    assert out[0] == "first line"
    assert "second line." in out


def test_long_sentence_splits_at_natural_pause():
    long_text = ("word " * 60).strip() + ", " + ("more " * 40)
    out = collect([long_text + "."])
    assert len(out) >= 2
    assert all(len(o) > 0 for o in out)


def test_pathological_no_punctuation_hard_split():
    text = " ".join(["abc"] * 300)
    out = collect([text])
    assert len(out) >= 2


def test_empty_feed_flush():
    s = Sentencer()
    assert s.feed("") == []
    assert s.flush() == []


def test_exclamation_and_question_split():
    s = Sentencer()
    assert s.feed("Great news! Is it true? Yes. ") == ["Great news!", "Is it true?", "Yes."]


def test_cap_splits_long_comma_run_at_pause_once_over_limit():
    s = Sentencer()
    long_part = "word " * 40  # 200 chars, no terminal
    out = s.feed(long_part.strip() + ", " + "more words " * 15 + ", end.")
    assert out and all(len(sentence) <= 440 for sentence in out)
