import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.pipeline.markup import SegKind, parse_markup


def unknowns():
    seen = []
    return seen, lambda tag: seen.append(tag)


def test_plain_text_single_segment():
    segs = parse_markup("Hello there.")
    assert len(segs) == 1
    assert segs[0].kind == SegKind.TEXT
    assert segs[0].text == "Hello there."
    assert segs[0].style == "normal"


def test_paired_tag_styles_span():
    segs = parse_markup("hi [whisper]this is secret[/whisper] back to normal")
    styles = [(s.text.strip(), s.style) for s in segs if s.kind == SegKind.TEXT]
    assert ("this is secret", "whisper") in styles
    assert styles[-1][1] == "normal"


def test_new_paired_tag_autocloses_previous():
    segs = parse_markup("[whisper]one [excited]two[/excited] three")
    styles = [(s.text.strip(), s.style) for s in segs if s.kind == SegKind.TEXT]
    assert ("one", "whisper") in styles
    assert ("two", "excited") in styles


def test_unclosed_tag_autocloses_at_end():
    segs = parse_markup("[sad]the whole rest is sad")
    assert all(s.style == "sad" for s in segs if s.kind == SegKind.TEXT)


def test_point_tags_become_clips():
    segs = parse_markup("hello [breath] world [laugh] end [sigh]")
    clips = [s.clip for s in segs if s.kind == SegKind.CLIP]
    assert clips == ["breath", "laugh", "sigh"]


def test_urdu_aliases_map_to_canonical():
    segs = parse_markup("بہت اچھا [hansi] ٹھیک ہے [sans] done")
    clips = [s.clip for s in segs if s.kind == SegKind.CLIP]
    assert clips == ["laugh", "breath"]


def test_pause_tag_value():
    segs = parse_markup("wait [pause:600] done")
    pauses = [s.pause_ms for s in segs if s.kind == SegKind.PAUSE]
    assert pauses == [600]


def test_pause_capped_at_3000():
    segs = parse_markup("[pause:9999]")
    assert segs[0].pause_ms == 3000


def test_unknown_tag_stripped_and_logged_not_spoken():
    seen, cb = unknowns()
    segs = parse_markup("hello [foobar]world[/foobar] end", on_unknown=cb)
    full = " ".join(s.text for s in segs if s.kind == SegKind.TEXT)
    assert "foobar" not in full
    assert "world" in full
    assert "foobar" in seen


def test_malformed_tag_never_in_output():
    segs = parse_markup("text [ broken ] more [123] end")
    full = " ".join(s.text for s in segs if s.kind == SegKind.TEXT)
    assert "[" not in full and "]" not in full


def test_nested_input_does_not_nest():
    segs = parse_markup("[whisper]a [sad]b[/sad] c[/whisper] d")
    # No crash, and no literal tag text survives.
    full = " ".join(s.text for s in segs if s.kind == SegKind.TEXT)
    assert "[" not in full


def test_empty_and_whitespace():
    assert parse_markup("") == []
    assert parse_markup("   ") == []


def test_tag_only_input_produces_no_text_segments():
    segs = parse_markup("[breath][laugh]")
    assert all(s.kind == SegKind.CLIP for s in segs)
