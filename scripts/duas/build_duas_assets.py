#!/usr/bin/env python3
"""Rebuild the Ramadan duaa assets from the pages they were taken from.

The claim "this wording is حصن المسلم, these chapters, and these are the hadith references the
book prints for it" has to be checkable by someone who is not the person who made it. Running this
script rewrites the three files the app ships out of the page text in `source_pages/`, and prints
the sha256 of duas.tsv, which is the checksum recorded in `app/src/main/assets/duas/PROVENANCE.md`.

    python3 scripts/duas/build_duas_assets.py

Nothing here is typed by hand except the editorial columns in META below: the title, the occasions
the duaa belongs to, and the book's footnote shortened to collection and number. Every character of
the duaa wording comes out of `source_pages/`, which are the pages fetched from

    https://shamela.ws/book/31307/{106..111}            (المكتبة الشاملة, book 31307)
    https://sunnah.com/riyadussalihin:1195              (رياض الصالحين, hadith 1195)
    https://www.islamweb.net/ar/library/content/2/3435/ (سنن الترمذي, كتاب الدعوات)

on 2026-12-11 between 14:21 and 14:22 EET, saved as the text the fetcher returned. The script does
not use the network, so a run cannot quietly pick up a different edition.
"""
import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PAGES = Path(__file__).resolve().parent / "source_pages"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "duas"

HISN_PAGES = range(106, 112)
AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"
DIGIT_MAP = {c: str(i) for i, c in enumerate(AR_DIGITS)}

# An item in the book: the number, an optional inline footnote mark, then the duaa in ((...)).
ITEM = re.compile(r"([٠-٩]{3})\s*-\s*(?:\([٠-٩]+\)\s*)?\(\((.*?)\)\)", re.S)
INLINE_MARK = re.compile(r"\(\s*[٠-٩]+\s*\)")
WHITESPACE = re.compile(r"\s+")

# The one item that is not in حصن المسلم: the duaa of Laylat al-Qadr, as رياض الصالحين prints it.
QADR_ID = "qadr_afw"
QADR_PAGE = "sunnah_riyadussalihin_1195.txt"
QADR_QUOTE = re.compile(r"قولي‏?‏?\s*:?\s*[\"«]?\s*(اللهم.*?)\s*[\"»]?\s*\(‏?")


def arabic_to_int(s: str) -> int:
    return int("".join(DIGIT_MAP.get(c, c) for c in s))


def tidy(text: str) -> str:
    """Line wrapping and the book's inline footnote marks are page furniture, not wording."""
    text = INLINE_MARK.sub("", text)
    text = WHITESPACE.sub(" ", text)
    text = re.sub(r"\s+([،.:؛])", r"\1", text)
    return text.strip()


def load(name: str) -> str:
    path = PAGES / name
    if not path.exists():
        sys.exit(f"missing source page: {path}")
    return path.read_text(encoding="utf-8")


# The site's furniture around the text of a page: the table of contents, the page navigator, the
# running head, the search box. None of it is the book, so none of it may end up in a duaa.
FURNITURE = (
    "^- -", "^\\[\\d+\\]", "^https?://", "^#", "^####", "^\[العربية\]", "^!", "^<< <", "^ص:", "^\*\*",
    "^فهرس الكتاب", "^مسار الصفحة", "^تحميل الصفحة", "^بحــث", "^رقم الحديث",
    "^محتوى الكتاب", "^المكتبة الشاملة", "^تأليف", "^فصول الكتاب", "^\+ - التشكيل",
    "^---", "^ص[٠-٩\\d]", "^اذهب",
)
FURNITURE_RE = re.compile("|".join(FURNITURE))
FOOTNOTE_LINE = re.compile(r"^\s*\(\s*[٠-٩]+\s*\)")


def page_body(name: str) -> str:
    """One page with the site's furniture and the book's footnote lines removed.

    The footnotes are the book's takhrij, and they are shipped verbatim in
    `takhrij_source_pages.txt`; they are dropped here only so that a duaa that runs across a page
    break is not glued to the footnote of the page before it.
    """
    kept = []
    for line in load(name).splitlines():
        stripped = line.strip()
        if not stripped or FURNITURE_RE.match(stripped) or FOOTNOTE_LINE.match(stripped):
            continue
        kept.append(stripped)
    return "\n".join(kept)


def hisn_items() -> dict:
    """Every numbered item on the fetched pages, keyed by its printed number."""
    blob = "\n".join(page_body(f"shamela_31307_{p}.txt") for p in HISN_PAGES)
    items = {}
    for match in ITEM.finditer(blob):
        number = arabic_to_int(match.group(1))
        if number in items:
            sys.exit(f"item {number} appears twice in the fetched pages")
        items[number] = tidy(match.group(2))
    return items


def qadr_text() -> str:
    page = page_body(QADR_PAGE)
    for line in page.splitlines():
        if "اللهم" in line and "العفو" in line:
            quote = re.search(r"اللهم[^\"»]*?فاعف[ُ]? عني", line)
            if quote:
                return tidy(quote.group(0))
    sys.exit("the Laylat al-Qadr duaa was not found in its page")


# order, id, occasions, title, book item number, shamela page (the number in the URL), reference, note
META = [
    (1, "hilal", "hilal", "دعاء رؤية الهلال", 175, 106,
     "الترمذي ٣٤٥١، والدارمي بلفظه، وانظر صحيح الترمذي ٣/١٥٧", ""),
    (2, "iftar_dhahaba_az_zama", "iftar", "دعاء الإفطار: ذهب الظمأ", 176, 107,
     "أبو داود ٢٣٥٩، وانظر صحيح الجامع ٤/٢٠٩", ""),
    (3, "iftar_rahma", "iftar", "دعاء الإفطار: اللهم إني أسألك برحمتك", 177, 107,
     "ابن ماجه ١٧٥٣، وحسّنه الحافظ في تخريج الأذكار", ""),
    (4, "before_food_bismillah", "suhoor,iftar,food", "قبل الطعام: بسم الله", 178, 107,
     "أبو داود ٣٧٦٧، والترمذي ١٨٥٨، وابن ماجه ٣٢٨٥", ""),
    (5, "after_food_hamd", "suhoor,iftar,food", "بعد الطعام: الحمد لله الذي أطعمني", 180, 108,
     "أبو داود ٤٠٢٥، والترمذي ٣٤٥٨، وابن ماجه ٣٢٨٥، وانظر صحيح الترمذي ٣/١٥٩", ""),
    (6, "host_blessing", "guest", "دعاء الضيف لصاحب الطعام", 182, 108,
     "مسلم ٢٠٤٢", ""),
    (7, "iftar_at_host", "iftar,guest", "الدعاء إذا أفطر عند أهل بيت", 184, 109,
     "أبو داود ٣٨٥٦، وابن ماجه ١٧٤٧، والنسائي في عمل اليوم والليلة ٢٩٦-٢٩٨، وصححه الألباني في صحيح أبي داود",
     ""),
    (8, "food_served_while_fasting", "iftar", "دعاء الصائم إذا حضر الطعام ولم يفطر", 185, 110,
     "مسلم ١١٥٠", "معناه: فليدع، كما في الصحيح"),
    (9, QADR_ID, "qadr", "دعاء ليلة القدر: اللهم إنك عفو", None, 1195,
     "الترمذي ٣٥١٣ وقال: حديث حسن صحيح؛ رياض الصالحين ١١٩٥",
     "وقع في سنن الترمذي بعد «عفو» زيادة «كريم»، ولا أصل لها كما قال الألباني، فليست هنا"),
]

COLUMNS = ["order", "id", "occasions", "title", "text", "reference", "note", "sourcePage"]


def main() -> None:
    items = hisn_items()
    rows = []
    for order, item_id, occasions, title, number, page, reference, note in META:
        text = qadr_text() if number is None else items.get(number)
        if not text:
            sys.exit(f"{item_id}: item {number} was not found in the fetched pages")
        rows.append([str(order), item_id, occasions, title, text, reference, note, str(page)])

    for row in rows:
        for cell in row:
            if "\t" in cell or "\n" in cell:
                sys.exit(f"{row[1]}: a cell contains a tab or a newline")

    header = [
        "# RAMADAN+ Ramadan duas. Tab-separated, one duaa per line, '#' starts a comment.",
        "# Source: حصن المسلم, chapters 67-75 (see PROVENANCE.md beside this file);",
        "# the Laylat al-Qadr duaa from رياض الصالحين 1195.",
        "# Column order is declared in DuaCatalog.COLUMNS and checked by DuaCatalogTest.",
        "# fields: " + ", ".join(COLUMNS),
    ]
    body = "\n".join("\t".join(row) for row in rows) + "\n"
    tsv = "\n".join(header) + "\n" + body

    ASSETS.mkdir(parents=True, exist_ok=True)
    (ASSETS / "duas.tsv").write_text(tsv, encoding="utf-8")

    takhrij = []
    for page in HISN_PAGES:
        takhrij.append(f"## page {page}")
        takhrij.append(load(f"shamela_31307_{page}.txt").strip())
        takhrij.append("")
    takhrij.append("## page 1195 (رياض الصالحين)")
    takhrij.append(load(QADR_PAGE).strip())
    takhrij.append("")
    (ASSETS / "takhrij_source_pages.txt").write_text("\n".join(takhrij), encoding="utf-8")

    # The same pages with the site's furniture and the book's footnote lines removed: the text the
    # wording was actually cut from, so a test can check every duaa against it word for word. The
    # footnotes themselves are in takhrij_source_pages.txt above.
    stripped = []
    for page in HISN_PAGES:
        stripped.append(f"## page {page}")
        stripped.append(page_body(f"shamela_31307_{page}.txt"))
        stripped.append("")
    stripped.append("## page 1195")
    stripped.append(page_body(QADR_PAGE))
    stripped.append("")
    (ASSETS / "source_pages.txt").write_text("\n".join(stripped), encoding="utf-8")

    digest = hashlib.sha256(tsv.encode("utf-8")).hexdigest()
    print(f"{len(rows)} duas written to {ASSETS / 'duas.tsv'}")
    print(f"sha256 {digest}")


if __name__ == "__main__":
    main()
