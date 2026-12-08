import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.pipeline.normalize import cleanup, expand, normalize_text, ur_number, en_number


def test_markdown_stripped():
    out = normalize_text("**bold** and *italic* with `code`", "en")
    assert "*" not in out and "`" not in out
    assert "bold" in out and "code" in out


def test_heading_and_bullets_removed():
    out = normalize_text("## Title\n- first\n- second", "en")
    assert "#" not in out and "-" not in out.split("\n")[0]


def test_url_replaced_english():
    out = normalize_text("visit https://example.com now", "en")
    assert "https" not in out
    assert "link" in out


def test_url_replaced_urdu():
    out = normalize_text("یہ دیکھیں https://example.com ابھی", "ur")
    assert "https" not in out
    assert "link di gayi hai" in out


def test_emoji_removed():
    out = normalize_text("hello 😀 world 🎉", "en")
    assert "😀" not in out and "🎉" not in out


def test_number_expansion_english():
    assert "twenty five" in normalize_text("I am 25 years old", "en")


def test_number_expansion_urdu_arabic_script():
    out = normalize_text("میری عمر 25 سال ہے", "ur")
    assert "پچیس" in out
    assert "25" not in out


def test_currency_urdu():
    out = normalize_text("قیمت Rs 299 ہے", "ur")
    assert "روپے" in out
    assert "Rs" not in out


def test_currency_english():
    out = normalize_text("it costs Rs 299 today", "en")
    assert "rupees" in out
    assert "two hundred ninety nine" in out


def test_percent_both_languages():
    assert "ten percent" in normalize_text("10% off", "en")
    assert "فیصد" in normalize_text("10% رعایت", "ur")


def test_iso_date_english():
    out = normalize_text("on 2026-12-06 we met", "en")
    assert "December" in out and "2026" not in out


def test_iso_date_urdu():
    out = normalize_text("2026-12-06 کو ملا", "ur")
    assert "دسمبر" in out


def test_decimal_digit_by_digit():
    out = normalize_text("value is 2.5 exactly", "en")
    assert "two point five" in out


def test_ur_number_units():
    assert ur_number(5) == "پانچ"
    assert ur_number(25) == "پچیس"
    assert "سو" in ur_number(100)
    assert "ہزار" in ur_number(5000)
    assert "لاکھ" in ur_number(200000)


def test_en_number_units():
    assert en_number(5) == "five"
    assert en_number(42) == "forty two"
    assert "hundred" in en_number(100)
    assert "thousand" in en_number(2500)


def test_acronym_expansion():
    assert "A P I" in normalize_text("the API is ready", "en")


def test_empty_input():
    assert normalize_text("", "en") == ""
    assert normalize_text("   ", "ur") == ""
