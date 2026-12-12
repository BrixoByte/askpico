import asyncio
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import pytest

from app.expression import ChunkBuffer, clean_rewrite, limit_tags, rewrite_chunk, validate
from app.intent import CHAT, TASK, classify, is_affirmative
from app.pipeline.normalize import normalize_text
from app.safety import SAFE_LINE, screen

TASK_EXAMPLES = [
    "create a pdf of my notes",
    "make a pdf from this",
    "convert this document to pdf",
    "generate an image of a mountain",
    "send an email to Ali saying I am late",
    "export the report to excel",
    "write code for a todo app",
    "make a spreadsheet of my expenses",
    "can you create a presentation about solar energy",
    "please make a document for my resume",
    "build a website for my shop",
    "draft an email to my manager",
    "prepare a slide deck for tomorrow",
    "compress this file into a zip",
    "save this image as a pdf",
    "send a whatsapp message to my mom",
    "design a logo image",
    "create a chart from this data",
    "pico, make a video summary",
    "would you generate a pdf report",
    "download the invoice pdf",
    "produce an audio file of this text",
]

CHAT_EXAMPLES = [
    "what is a pdf",
    "how do I make a pdf",
    "explain how to create a document",
    "make it short",
    "make it shorter please",
    "make me laugh",
    "send my regards",
    "tell me about image compression",
    "what time is it",
    "hello how are you",
    "write a poem about the sea",
    "send me a joke",
    "is this file safe",
    "the document says the meeting is at five",
    "I like the picture",
    "open the file",
    "what is the weather today",
    "why is my code slow",
    "make a decision for me",
    "create a plan for my week",
    "send it",
    "convert 10 kilograms to pounds",
    "make a choice",
    "write it down",
    "make a note",
]


@pytest.mark.parametrize("text", TASK_EXAMPLES)
def test_task_examples_classify_as_task(text):
    assert classify(text) == TASK


@pytest.mark.parametrize("text", CHAT_EXAMPLES)
def test_chat_examples_classify_as_chat(text):
    assert classify(text) == CHAT


def test_empty_transcript_is_chat():
    assert classify("") == CHAT
    assert classify("   ") == CHAT


@pytest.mark.parametrize("text", ["yes", "Yes.", "yeah sure", "go ahead", "do it", "okay"])
def test_affirmative_replies(text):
    assert is_affirmative(text)


@pytest.mark.parametrize("text", ["no", "yes but change the title", "not now", "maybe later"])
def test_non_affirmative_replies(text):
    assert not is_affirmative(text)


def test_safety_blocks_sexual_content_and_returns_fixed_line():
    result = screen("Here is some explicit sex content.")
    assert result.blocked is True
    assert result.text == SAFE_LINE


def test_safety_blocks_claim_of_being_human():
    assert screen("I am a real human, not a bot.").blocked is True


def test_safety_passes_clean_sentence_unchanged():
    sentence = "Pico is an AI assistant, and the capital of Pakistan is Islamabad."
    result = screen(sentence)
    assert result.blocked is False
    assert result.text == sentence


def test_clean_rewrite_strips_markdown_and_list_markers():
    out = clean_rewrite("**Bold** point\n- first item\n2. second item\n# Heading")
    for marker in ("*", "#", "- ", "2."):
        assert marker not in out
    assert "Bold point" in out


def test_limit_tags_keeps_at_most_two_opening_tags():
    text = "[excited]Great[/excited] and [sad]sorry[/sad] and [breath] okay [laugh] fine"
    out = limit_tags(text)
    opening = [t for t in ("[excited]", "[sad]", "[breath]", "[laugh]") if t in out]
    assert len(opening) == 2
    assert "[/excited]" in out


def test_limit_tags_drops_unknown_tags():
    assert limit_tags("[bogus]hello") == "hello"


def test_validate_rejects_dropped_numbers():
    assert validate("We have 240 million people.", "We have many people.") is None


def test_validate_keeps_numbers_and_returns_clean_text():
    assert validate("It costs 5 rupees.", "**It costs 5 rupees.**") == "It costs 5 rupees."


def test_chunk_buffer_releases_on_two_sentences():
    buf = ChunkBuffer()
    assert buf.add("First sentence here.") is None
    assert buf.add("Second sentence here.") == "First sentence here. Second sentence here."


def test_chunk_buffer_releases_on_character_cap():
    buf = ChunkBuffer(max_sentences=10, max_chars=40)
    assert buf.add("x" * 45 + ".") is not None


def test_chunk_buffer_flush_returns_remainder_once():
    buf = ChunkBuffer()
    buf.add("Only one.")
    assert buf.flush() == "Only one."
    assert buf.flush() is None


def test_rewrite_ok_with_mock_model_has_no_markdown_or_lists():
    async def model(prompt):
        return "**Sure.** - Islamabad is the capital. [excited]Great[/excited] [sad]oops[/sad] [breath] yes"

    result = asyncio.run(rewrite_chunk("Sure. Islamabad is the capital.", model, "PROMPT", 800))
    assert result.status == "ok"
    assert "*" not in result.text and "- " not in result.text
    assert sum(1 for t in ("[excited]", "[sad]", "[breath]") if t in result.text) == 2


def test_rewrite_timeout_falls_back_to_raw_chunk():
    async def slow(prompt):
        await asyncio.sleep(1.0)
        return "never"

    result = asyncio.run(rewrite_chunk("Raw chunk.", slow, "PROMPT", 50))
    assert result.status == "timeout"
    assert result.text == "Raw chunk."


def test_rewrite_error_falls_back_to_raw_chunk():
    async def broken(prompt):
        raise RuntimeError("upstream down")

    result = asyncio.run(rewrite_chunk("Raw chunk.", broken, "PROMPT", 800))
    assert result.status == "error"
    assert result.text == "Raw chunk."


def test_rewrite_that_drops_a_number_is_rejected():
    async def lossy(prompt):
        return "A big number of people live there."

    result = asyncio.run(rewrite_chunk("Population is 240 million.", lossy, "PROMPT", 800))
    assert result.status == "rejected"
    assert result.text == "Population is 240 million."


@pytest.mark.parametrize(
    "raw,expected",
    [
        ("e.g. Redis", "for example Redis"),
        ("It costs $5.", "It costs five dollars."),
        ("10% of users", "ten percent of users"),
        ("**Bold** word", "Bold word"),
    ],
)
def test_english_spoken_form(raw, expected):
    assert normalize_text(raw, "en") == expected
