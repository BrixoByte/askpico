import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.pipeline.langroute import ENGLISH, URDU, route_language


def test_arabic_script_urdu_is_urdu():
    assert route_language("آپ کیسے ہیں") == URDU


def test_plain_english_is_english():
    assert route_language("Hello how are you") == ENGLISH


def test_mixed_urdu_with_english_words_stays_urdu():
    assert route_language("آپ کا WiFi password یہ ہے") == URDU


def test_empty_is_english_default():
    assert route_language("") == ENGLISH


def test_punctuation_only_is_english_default():
    assert route_language("...!?") == ENGLISH


def test_digits_only_are_english_default():
    # Numbers are language-neutral; routing falls to English and the
    # normalizer expands in that language. Mixed digit+Urdu text routes Urdu.
    assert route_language("12345") == ENGLISH
    assert route_language("اپنی عمر 25 سال") == URDU


def test_urdu_question_mark_routes_urdu():
    assert route_language("کیا حال ہے؟") == URDU


def test_roman_urdu_is_not_special_cased():
    # Roman Urdu is out of scope entirely — Latin script routes to English.
    assert route_language("aap kaise hain") == ENGLISH
