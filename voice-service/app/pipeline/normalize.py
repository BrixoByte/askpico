"""Clean and normalize TEXT segments into speakable form. Pure functions.

Language-neutral cleanup (markdown, emoji, links) runs first; number, date,
currency and symbol expansion is language-specific and applied after routing.
Markup tags are already gone at this point — normalization never sees them.
"""

from __future__ import annotations

import re

# ---------------------------------------------------------------------------
# Language-neutral cleanup
# ---------------------------------------------------------------------------

CODE_BLOCK_RE = re.compile(r"```.*?```", re.DOTALL)
INLINE_CODE_RE = re.compile(r"`([^`]*)`")
URL_RE = re.compile(r"https?://\S+|www\.\S+", re.IGNORECASE)
EMAIL_RE = re.compile(r"\b[\w.+-]+@[\w-]+\.[\w.]+\b")
HEADING_RE = re.compile(r"^#{1,6}\s*", re.MULTILINE)
BULLET_RE = re.compile(r"^\s*[-*•]\s+", re.MULTILINE)
NUMBERING_RE = re.compile(r"^\s*\d+[.)]\s+", re.MULTILINE)
TABLE_PIPE_RE = re.compile(r"^\s*\|.*\|\s*$", re.MULTILINE)
EMPHASIS_RE = re.compile(r"(\*\*|__|\*|_)")


def _strip_emoji(text: str) -> str:
    return "".join(
        ch
        for ch in text
        if not (
            0x1F000 <= ord(ch) <= 0x1FAFF
            or 0x2600 <= ord(ch) <= 0x27BF
            or ord(ch) in (0xFE0F, 0x200D)
        )
    )


def cleanup(text: str, lang: str) -> str:
    """Markdown/emoji/link cleanup. Replacement phrases are language-specific."""
    out = CODE_BLOCK_RE.sub(" ", text)
    out = INLINE_CODE_RE.sub(r"\1", out)
    link_word = "link di gayi hai" if lang == "ur" else "there is a link"
    email_word = "email address diya gaya hai" if lang == "ur" else "there is an email address"
    out = URL_RE.sub(f" {link_word} ", out)
    out = EMAIL_RE.sub(f" {email_word} ", out)
    out = TABLE_PIPE_RE.sub(" ", out)
    out = HEADING_RE.sub("", out)
    out = BULLET_RE.sub("", out)
    out = NUMBERING_RE.sub("", out)
    out = EMPHASIS_RE.sub("", out)
    out = _strip_emoji(out)
    out = re.sub(r"[ \t]+", " ", out)
    return out.strip()


# ---------------------------------------------------------------------------
# English numbers
# ---------------------------------------------------------------------------

_EN_ONES = [
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
    "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
    "seventeen", "eighteen", "nineteen",
]
_EN_TENS = ["", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"]


def en_number(n: int) -> str:
    if n < 0:
        return "minus " + en_number(-n)
    if n < 20:
        return _EN_ONES[n]
    if n < 100:
        tens, rem = divmod(n, 10)
        return _EN_TENS[tens] + (" " + _EN_ONES[rem] if rem else "")
    if n < 1000:
        hundreds, rem = divmod(n, 100)
        return _EN_ONES[hundreds] + " hundred" + (" " + en_number(rem) if rem else "")
    if n < 1_000_000:
        thousands, rem = divmod(n, 1000)
        return en_number(thousands) + " thousand" + (" " + en_number(rem) if rem else "")
    millions, rem = divmod(n, 1_000_000)
    return en_number(millions) + " million" + (" " + en_number(rem) if rem else "")


# ---------------------------------------------------------------------------
# Urdu numbers (Arabic-script output — the TTS model reads Arabic script)
# ---------------------------------------------------------------------------

_UR_ONES = [
    "صفر", "ایک", "دو", "تین", "چار", "پانچ", "چھے", "سات", "آٹھ", "نو",
    "دس", "گیارہ", "بارہ", "تیرہ", "چودہ", "پندرہ", "سولہ", "سترہ", "اٹھارہ", "انیس",
    "بیس", "اکیس", "بائیس", "تئیس", "چوبیس", "پچیس", "چھبیس", "ستائیس", "اٹھائیس", "انتیس",
    "تیس", "اکتیس", "بتیس", "تینتیس", "چونتیس", "پینتیس", "چھتیس", "سینتیس", "اٹھتیس", "انتالیس",
    "چالیس", "اکتالیس", "بےالیس", "تینتالیس", "چوالیس", "پنتالیس", "چھیالیس", "سینتالیس", "اٹھتالیس", "انچاس",
    "پچاس", "اکاؤن", "باون", "ترپن", "چون", "پچپن", "چھپن", "ستاون", "اٹھاون", "انسٹھ",
    "ساٹھ", "اکسٹھ", "باسٹھ", "تریسٹھ", "چوسٹھ", "پینسٹھ", "چھیاسٹھ", "سٹسٹھ", "اٹھسٹھ", "انہتر",
    "ستر", "اکہتر", "بہتر", "تہتر", "چوہتر", "پچہتر", "چھہتر", "ستتر", "اٹھتر", "اناسی",
    "اسی", "اکیاسی", "بیاسی", "تراسی", "چوراسی", "پچاسی", "چھیاسی", "ستاسی", "اٹھاسی", "نواسی",
    "نوے", "اکانوے", "بانوے", "ترانوے", "چورانوے", "پچانوے", "چھيانوے", "ستانوے", "اٹھانوے", "ننانوے",
]


def ur_number(n: int) -> str:
    if n < 0:
        return "منفی " + ur_number(-n)
    if n < 100:
        return _UR_ONES[n]
    if n < 1000:
        hundreds, rem = divmod(n, 100)
        base = ("ایک" if hundreds == 1 else _UR_ONES[hundreds]) + " سو"
        return base + (" " + ur_number(rem) if rem else "")
    if n < 100_000:
        thousands, rem = divmod(n, 1000)
        return ur_number(thousands) + " ہزار" + (" " + ur_number(rem) if rem else "")
    if n < 10_000_000:
        lakhs, rem = divmod(n, 100_000)
        return ur_number(lakhs) + " لاکھ" + (" " + ur_number(rem) if rem else "")
    crores, rem = divmod(n, 10_000_000)
    return ur_number(crores) + " کروڑ" + (" " + ur_number(rem) if rem else "")


# ---------------------------------------------------------------------------
# Expansion: numbers, currency, percent, dates, times, symbols, acronyms
# ---------------------------------------------------------------------------

CURRENCY_RE = re.compile(r"(?:Rs\.?|PKR|₨|روپیے?)\s*(\d[\d,]*)")
PERCENT_RE = re.compile(r"(\d+(?:\.\d+)?)\s*%")
NUMBER_RE = re.compile(r"\b(\d{1,3}(?:,\d{3})+|\d+(?:\.\d+)?)\b")
ISO_DATE_RE = re.compile(r"\b(\d{4})-(\d{2})-(\d{2})\b")
TIME_RE = re.compile(r"\b(\d{1,2}):(\d{2})\s*([AaPp][Mm])\b")

_EN_MONTHS = [
    "", "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
]
_UR_MONTHS = [
    "", "جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون",
    "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر",
]

SYMBOLS_EN = {"&": " and ", "+": " plus ", "=": " equals "}
SYMBOLS_UR = {"&": " اور ", "+": " جمع ", "=": " برابر "}

ACRONYMS_EN = {
    "API": "A P I", "URL": "U R L", "NASA": "nasa", "SMS": "S M S",
    "PDF": "P D F", "USB": "U S B", "WiFi": "wifi", "AI": "A I",
    "OTP": "O T P", "QR": "Q R",
}
ACRONYMS_UR = {
    "API": "اے پی آئی", "URL": "یو آر ایل", "SMS": "ایس ایم ایس",
    "PDF": "پی ڈی ایف", "USB": "یو ایس بی", "AI": "اے آئی",
    "OTP": "او ٹی پی", "QR": "کیو آر",
}


def _words(num_str: str, lang: str) -> str:
    cleaned = num_str.replace(",", "")
    if "." in cleaned:
        whole, frac = cleaned.split(".", 1)
        if lang == "ur":
            # Urdu decimals read digit by digit after the point.
            frac_words = " ".join(_UR_ONES[int(d)] for d in frac)
            return ur_number(int(whole)) + " اعشاریہ " + frac_words
        frac_words = " ".join(_EN_ONES[int(d)] for d in frac)
        return en_number(int(whole)) + " point " + frac_words
    n = int(cleaned)
    return ur_number(n) if lang == "ur" else en_number(n)


def expand(text: str, lang: str) -> str:
    """Number/currency/date/time/symbol expansion for one language."""
    out = text

    def currency_sub(m: re.Match) -> str:
        amount = _words(m.group(1), lang)
        return (amount + " روپے") if lang == "ur" else (amount + " rupees")

    def percent_sub(m: re.Match) -> str:
        value = _words(m.group(1), lang)
        return (value + " فیصد") if lang == "ur" else (value + " percent")

    def date_sub(m: re.Match) -> str:
        year, month, day = int(m.group(1)), int(m.group(2)), int(m.group(3))
        if lang == "ur":
            return f"{ur_number(day)} {_UR_MONTHS[month]} {ur_number(year)}"
        return f"{_EN_MONTHS[month]} {en_number(day)}, {en_number(year)}"

    def time_sub(m: re.Match) -> str:
        hour, minute, meridiem = int(m.group(1)), int(m.group(2)), m.group(3).lower()
        if lang == "ur":
            part = "صبح" if meridiem == "am" else "شام"
            if minute == 0:
                return f"{part} {ur_number(hour)} بجے"
            return f"{part} {ur_number(hour)} بج کر {ur_number(minute)} منٹ"
        if minute == 0:
            return f"{en_number(hour)} {meridiem}"
        return f"{en_number(hour)} {en_number(minute)} {meridiem}"

    out = CURRENCY_RE.sub(currency_sub, out)
    out = ISO_DATE_RE.sub(date_sub, out)
    out = TIME_RE.sub(time_sub, out)
    out = PERCENT_RE.sub(percent_sub, out)
    out = NUMBER_RE.sub(lambda m: _words(m.group(1), lang), out)

    symbols = SYMBOLS_UR if lang == "ur" else SYMBOLS_EN
    for sym, word in symbols.items():
        out = out.replace(sym, word)

    acronyms = ACRONYMS_UR if lang == "ur" else ACRONYMS_EN
    for short, spoken in acronyms.items():
        out = re.sub(rf"\b{re.escape(short)}\b", spoken, out)

    out = re.sub(r"\s+", " ", out)
    return out.strip()


def normalize_text(text: str, lang: str) -> str:
    """Full normalization for one TEXT segment in one language."""
    return expand(cleanup(text, lang), lang)
