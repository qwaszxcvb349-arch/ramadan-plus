#!/usr/bin/env python3
"""Rebuild the adhkar assets from the pages they were taken from.

Why this file is in the repository: the claim "this wording is Hisn al-Muslim, section 27, and
these are the book's own hadith references" has to be checkable by someone who is not the person
who made it. Running this script rewrites the three files the app ships, out of the page text in
`source_pages/`, and prints the sha256 of adhkar.tsv, which is the checksum recorded in
`app/src/main/assets/adhkar/PROVENANCE.md`.

    python3 scripts/adhkar/build_adhkar_assets.py

Nothing here is typed by hand except the editorial columns in META below: a short title for each
item, when it is said, how many times, and the book's footnote shortened to collection and number.
Every character of the dhikr wording comes out of `source_pages/`, which are the pages fetched from

    https://shamela.ws/book/31307/{53..67}      (المكتبة الشاملة, book 31307)

on 2026-12-10 between 23:38 and 23:40 EET, saved exactly as fetched. The script does not use the
network, so a run cannot quietly pick up a different edition.
"""
import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PAGES = Path(__file__).resolve().parent / "source_pages"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "adhkar"

PAGE_RANGE = range(53, 68)

AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"
DIGIT_MAP = {c: str(i) for i, c in enumerate(AR_DIGITS)}

FOOTNOTE_LINE = re.compile(r"^\(\s*[٠-٩]+\s*\)")
ITEM_HEADER = re.compile(r"(\d{2,3})\s*-\s*\(([٠-٩]+)\)")
INLINE_MARK = re.compile(r"\(\s*[٠-٩]+\s*\)")
NAV_NOISE = ("<< <", "اذهب", "فهرس الكتاب", "[1]")
PAGE_FOOTER = re.compile(r"^ص\s*[٠-٩\d]+\s*-")

JUNK = [
    "# حصن المسلم من أذكار الكتاب والسنة",
    "## فصول الكتاب",
    "#### فصول الكتاب",
    "تأليف: سعيد بن وهف القحطاني",
]

SECTION_START = "أَذْكَارُ الصَّبَاحِ وَالْمَسَاءِ"
SECTION_END = "أَذْكَارُ النَّوْمِ"


def arabic_to_int(s: str) -> int:
    return int("".join(DIGIT_MAP.get(c, c) for c in s))


def load_page(page: int):
    path = PAGES / f"shamela_31307_{page}.txt"
    if not path.exists():
        sys.exit(f"missing source page: {path}")
    return path.read_text(encoding="utf-8").splitlines()


def body_lines(page: int):
    """The page's dhikr text with the site's furniture and the footnotes removed."""
    out = []
    for raw in load_page(page):
        line = raw.strip()
        if not line:
            continue
        if line.startswith("- -"):
            continue
        if any(line.startswith(n) for n in NAV_NOISE):
            continue
        if FOOTNOTE_LINE.match(line):
            # A footnote definition for the item above it. Kept out of the dhikr body;
            # it lives on in takhrij_source_pages.txt.
            continue
        if line.startswith("http") or PAGE_FOOTER.match(line) or "المكتبة الشاملة" in line:
            # The page's own address and footer.
            continue
        out.append(line)
    return out


def book_items():
    """Section 27 split at the book's own item numbers: [(bookItem, raw text), ...]."""
    text = "\n".join(line for page in PAGE_RANGE for line in body_lines(page))

    start = text.find(SECTION_START)
    if start < 0:
        sys.exit("section 27 heading not found in the saved pages")
    text = text[start:]
    end = text.find(SECTION_END)
    if end < 0:
        sys.exit("section 28 heading not found, so section 27 has no end")
    text = text[:end]

    matches = list(ITEM_HEADER.finditer(text))
    items = []
    for index, match in enumerate(matches):
        stop = matches[index + 1].start() if index + 1 < len(matches) else len(text)
        raw = text[match.end():stop]
        raw = raw.replace("\n", " ")
        raw = INLINE_MARK.sub("", raw)
        raw = raw.replace("((", "").replace("))", "")
        raw = re.sub(r"\s+", " ", raw).strip()
        raw = raw.strip("«»").strip()
        items.append((arabic_to_int(match.group(2)), raw))
    return items


def clean(text: str) -> str:
    for junk in JUNK:
        text = text.replace(junk, " ")
    text = re.sub(r"#+", " ", text)
    text = re.sub(r"\s+", " ", text).strip()
    text = re.sub(r"\s*٢٨\s*-\s*$", "", text).strip()
    return text


def must_replace(text: str, old: str, new: str) -> str:
    count = text.count(old)
    if count != 1:
        sys.exit(f"expected exactly one occurrence of {old!r}, found {count}")
    return text.replace(old, new)


# bookItem -> editorial metadata. `reference` is the book's own footnote shortened to collection
# and number; `sourcePage` is the shamela page that footnote sits on. `evening` is the pair the
# book substitutes for the morning wording in the evening, quoted in its own footnote.
META = {
    1: dict(
        id="ayat_al_kursi",
        title="آية الكرسي",
        repeat=1,
        times="both",
        reference="البقرة ٢٥٥ — أخرجه الحاكم ١/٥٦٢، وصححه الألباني في صحيح الترغيب والترهيب ١/٢٧٣",
        note="من قالها حين يصبح أُجير من الجن حتى يمسي، ومن قالها حين يمسي أُجير منهم حتى يصبح",
        sourcePage=54,
    ),
    2: dict(
        id="muawwidhat",
        title="سورة الإخلاص والفلق والناس",
        repeat=3,
        times="both",
        reference="أخرجه أبو داود ٥٠٨٢، والترمذي ٣٥٧٥",
        note="من قالها ثلاث مرات حين يصبح وحين يمسي كفته من كل شيء",
        sourcePage=55,
    ),
    3: dict(
        id="asbahna_wa_asbahal_mulk",
        title="أصبحنا وأصبح الملك لله",
        repeat=1,
        times="both",
        reference="أخرجه مسلم ٢٧٢٣",
        sourcePage=57,
        evening=("أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ", "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ"),
        evening_extra=[
            ("خَيْرَ مَا فِي هَذَا الْيَوْمِ وَخَيرَ مَا بَعْدَهُ", "خَيْرَ مَا فِي هَذِهِ اللَّيْلَةِ وَخَيْرَ مَا بَعْدَهَا"),
            ("مِنْ شَرِّ مَا فِي هَذَا الْيَوْمِ وَشَرِّ مَا بَعْدَهُ", "مِنْ شَرِّ مَا فِي هَذِهِ اللَّيْلَةِ وَشَرِّ مَا بَعْدَهَا"),
        ],
        evening_quote="(١) وإذا أمسى قال: أمسينا وأمسى الملك للَّه. (٢) وإذا أمسى قال: رب أسألك خير ما في هذه الليلة، وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة، وشر ما بعدها.",
    ),
    4: dict(
        id="bika_asbahna",
        title="اللهم بك أصبحنا",
        repeat=1,
        times="both",
        reference="أخرجه الترمذي ٣٣٩١",
        sourcePage=57,
        evening=("بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا", "بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا"),
        evening_extra=[("وَإِلَيْكَ النُّشُورُ", "وَإِلَيْكَ الْمَصِيرُ")],
        evening_quote="(٢) وإذا أمسى قال: اللَّهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير.",
    ),
    5: dict(
        id="sayyid_al_istighfar",
        title="سيد الاستغفار",
        repeat=1,
        times="both",
        reference="أخرجه البخاري ٦٣٠٦",
        note="من قالها موقناً بها حين يمسي فمات من ليلته دخل الجنة، وكذلك إذا أصبح",
        sourcePage=58,
    ),
    6: dict(
        id="ashhaduka",
        title="اللهم إني أصبحت أشهدك",
        repeat=4,
        times="both",
        reference="أخرجه أبو داود ٥٠٧١، والنسائي في عمل اليوم والليلة ٩، وابن السني ٧٠",
        note="من قالها حين يصبح أو يمسي أربع مرات أعتقه الله من النار",
        sourcePage=58,
        evening=("إِنِّي أَصْبَحْتُ", "إِنِّي أَمْسَيْتُ"),
        evening_quote="(٢) وإذا أمسى قال: اللَّهم إني أمسيت.",
    ),
    7: dict(
        id="ma_asbaha_bi",
        title="اللهم ما أصبح بي من نعمة",
        repeat=1,
        times="both",
        reference="أخرجه أبو داود ٥٠٧٥، والنسائي في عمل اليوم والليلة ٧، وابن حبان ٢٣٦١",
        note="من قالها حين يصبح فقد أدّى شكر يومه، ومن قالها حين يمسي فقد أدّى شكر ليلته",
        sourcePage=59,
        evening=("مَا أَصْبَحَ بِي", "مَا أَمْسَى بِي"),
        evening_quote="(١) وإذا أمسى قال: اللَّهم ما أمسى بي ...",
    ),
    8: dict(
        id="afini_fi_badani",
        title="اللهم عافني في بدني",
        repeat=3,
        times="both",
        reference="أخرجه أبو داود ٥٠٩٢، وأحمد ٢٠٤٣٠، والنسائي في عمل اليوم والليلة ٢٢",
        sourcePage=60,
    ),
    9: dict(
        id="hasbiyallah",
        title="حسبي الله لا إله إلا هو",
        repeat=7,
        times="both",
        reference="أخرجه ابن السني ٧١ مرفوعاً، وأبو داود ٥٠٨١ موقوفاً، وصحّح إسناده شعيب وعبد القادر الأرناؤوط",
        note="من قالها حين يصبح وحين يمسي سبع مرات كفاه الله ما أهمّه من أمر الدنيا والآخرة",
        sourcePage=60,
    ),
    10: dict(
        id="al_afw_wal_afiyah",
        title="اللهم إني أسألك العفو والعافية",
        repeat=1,
        times="both",
        reference="أخرجه أبو داود ٥٠٧٤، وابن ماجه ٣٨٧١",
        sourcePage=61,
    ),
    11: dict(
        id="alim_al_ghayb",
        title="اللهم عالم الغيب والشهادة",
        repeat=1,
        times="both",
        reference="أخرجه الترمذي ٣٣٩٢، وأبو داود ٥٠٦٧",
        sourcePage=62,
    ),
    12: dict(
        id="bismillah_alladhi",
        title="بسم الله الذي لا يضر مع اسمه شيء",
        repeat=3,
        times="both",
        reference="أخرجه أبو داود ٥٠٨٨، والترمذي ٣٣٨٨، وابن ماجه ٣٨٦٩، وأحمد ٤٤٦",
        note="من قالها ثلاثاً إذا أصبح وثلاثاً إذا أمسى لم يضره شيء",
        sourcePage=62,
    ),
    13: dict(
        id="raditu_billah",
        title="رضيت بالله رباً",
        repeat=3,
        times="both",
        reference="أخرجه أحمد ١٨٩٦٧، والنسائي في عمل اليوم والليلة ٤، وأبو داود ١٥٣١، والترمذي ٣٣٨٩",
        note="من قالها ثلاثاً حين يصبح وثلاثاً حين يمسي كان حقاً على الله أن يرضيه يوم القيامة",
        sourcePage=62,
    ),
    14: dict(
        id="ya_hayyu_ya_qayyum",
        title="يا حي يا قيوم برحمتك أستغيث",
        repeat=1,
        times="both",
        reference="أخرجه الحاكم ١/٥٤٥ وصححه ووافقه الذهبي",
        sourcePage=63,
    ),
    15: dict(
        id="asbahna_rabb_al_alamin",
        title="أصبحنا وأصبح الملك لله رب العالمين",
        repeat=1,
        times="both",
        reference="أخرجه أبو داود ٥٠٨٤، وحسّن إسناده شعيب وعبد القادر الأرناؤوط",
        sourcePage=64,
        evening=("أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ رَبِّ الْعَالَمِينَ", "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ رَبِّ الْعَالَمِينَ"),
        evening_extra=[
            (
                "خَيْرَ هَذَا الْيَوْمِ: فَتْحَهُ، وَنَصْرَهُ، وَنورَهُ، وَبَرَكَتَهُ، وَهُدَاهُ، وَأَعُوذُ بِكَ مِنْ شَرِّ مَا فِيهِ وَشَرِّ مَا بَعْدَهُ",
                "خَيْرَ هَذِهِ اللَّيْلَةِ: فَتْحَهَا، وَنَصْرَهَا، وَنورَهَا، وَبَرَكَتَهَا، وَهُدَاهَا، وَأَعُوذُ بِكَ مِنْ شَرِّ مَا فِيهَا وَشَرِّ مَا بَعْدَهَا",
            )
        ],
        evening_quote="(٢) وإذا أمسى قال: أمسينا وأمسى الملك للَّه ربّ العالمين. (٣) وإذا أمسى قال: اللَّهم إني أسألك خير هذه الليلة: فتحها، ونصرها، ونورها، وبركتها، وهداها، وأعوذ بك من شر ما فيها، وشر ما بعدها.",
    ),
    16: dict(
        id="fitrat_al_islam",
        title="أصبحنا على فطرة الإسلام",
        repeat=1,
        times="both",
        reference="أخرجه أحمد ١٥٣٦٠ و١٥٥٦٣، وابن السني في عمل اليوم والليلة ٣٤",
        sourcePage=64,
        evening=("أَصْبَحْنا", "أَمْسَيْنَا"),
        evening_quote="(٢) وإذا أمسى قال: أمسينا على فطرة الإسلام.",
    ),
    17: dict(
        id="subhanallah_wa_bihamdih",
        title="سبحان الله وبحمده",
        repeat=100,
        times="both",
        reference="أخرجه مسلم ٢٦٩٢",
        note="من قالها مائة مرة حين يصبح وحين يمسي لم يأت أحد يوم القيامة بأفضل مما جاء به",
        sourcePage=64,
    ),
    18: dict(
        id="tahlil_ashr",
        title="لا إله إلا الله وحده لا شريك له (عشراً)",
        repeat=10,
        times="both",
        reference="أخرجه النسائي في عمل اليوم والليلة ٢٤؛ وعند الكسل مرة واحدة: أبو داود ٥٠٧٧، وابن ماجه ٣٧٩٨، وأحمد ٨٧١٩",
        note="عشر مرات، أو مرة واحدة عند الكسل",
        sourcePage=65,
    ),
    19: dict(
        id="tahlil_mia",
        title="لا إله إلا الله وحده لا شريك له (مائة إذا أصبح)",
        repeat=100,
        times="morning",
        reference="أخرجه البخاري ٣٢٩٣، ومسلم ٢٦٩١",
        note="من قالها مائة مرة في يوم كانت له عدل عشر رقاب، وكانت له حرزاً من الشيطان يومه ذلك",
        sourcePage=65,
    ),
    20: dict(
        id="subhanallah_adad_khalqih",
        title="سبحان الله وبحمده عدد خلقه",
        repeat=3,
        times="morning",
        reference="أخرجه مسلم ٢٧٢٦",
        sourcePage=66,
    ),
    21: dict(
        id="ilm_nafi",
        title="اللهم إني أسألك علماً نافعاً",
        repeat=1,
        times="morning",
        reference="أخرجه ابن السني في عمل اليوم والليلة ٥٤، وابن ماجه ٩٢٥",
        sourcePage=66,
    ),
    22: dict(
        id="istighfar_mia",
        title="أستغفر الله وأتوب إليه",
        repeat=100,
        times="both",
        reference="أخرجه البخاري ٦٣٠٧، ومسلم ٢٧٠٢",
        sourcePage=66,
    ),
    23: dict(
        id="kalimat_allah_tammat",
        title="أعوذ بكلمات الله التامات",
        repeat=3,
        times="evening",
        reference="أخرجه أحمد ٧٨٩٨، والنسائي في عمل اليوم والليلة ٥٩٠، وابن السني ٦٨",
        note="من قالها حين يمسي ثلاث مرات لم تضرّه حُمَة تلك الليلة",
        sourcePage=67,
    ),
    24: dict(
        id="salli_ala_nabiyyina",
        title="اللهم صل وسلم على نبينا محمد",
        repeat=10,
        times="both",
        reference="أخرجه الطبراني بإسنادين أحدهما جيد، انظر مجمع الزوائد ١٠/١٢٠",
        note="من صلّى عليّ حين يصبح عشراً وحين يمسي عشراً أدركته شفاعتي يوم القيامة",
        sourcePage=67,
    ),
}

TAKHRIJ_HEADER = """# Verbatim takhrij from the source pages, exactly as retrieved. Nothing here is edited.
#
# Book: حصن المسلم من أذكار الكتاب والسنة — د. سعيد بن علي بن وهف القحطاني
# Section: ٢٧ — أذكار الصباح والمساء
# Digital copy: المكتبة الشاملة (shamela.ws), book 31307, printed pages 53-67
# Retrieved: 2026-12-10, 23:38-23:40 EET
#
# These are the book's own footnotes: for each dhikr it prints the hadith
# collection, the number and, where the compiler added one, a grading note.
# The `reference` column of adhkar.tsv is a shortened form of the block for that
# item's `sourcePage`, and AdhkarCatalogTest fails if a number in a reference
# does not appear in its page block.
"""

TSV_HEADER = [
    "# RAMADAN+ adhkar data. Tab-separated, one item per line, '#' starts a comment.",
    "# Source: Hisn al-Muslim, section 27 (see PROVENANCE.md beside this file).",
    "# Column order is declared in AdhkarCatalog.COLUMNS and checked by AdhkarCatalogTest.",
    "# fields: order, id, times, repeat, title, reference, note, printedRepeat, sourcePage, text, eveningText, eveningQuote",
]


def adhkar_rows():
    items = book_items()
    if len(items) != 24:
        sys.exit(f"expected 24 items in the section, found {len(items)}")

    rows = []
    for order, raw in items:
        meta = META[order]
        text = clean(raw)

        # The book prints the repeat instruction inside the item, in parentheses. It is
        # editorial, not part of what is recited, so it moves to `printedRepeat` and the
        # recited wording keeps only the dhikr itself.
        groups = re.findall(r"\([^()]*\)", text)
        kept = []
        for group in groups:
            inner = group.strip("() ")
            bare = re.sub(r"[\u064B-\u0652\u0670\u0640]", "", inner)
            if ("مر" in bare and ("ة" in bare or "ات" in bare)) or "إذا أصبح" in bare or "إذا أمسى" in bare:
                kept.append(group)
                text = text.replace(group, " ")
        phrase = " ".join(kept)
        # A trailing full stop left behind by the removed parenthetical would hide the
        # book's closing "أو ..." alternative, so drop it before the strip below.
        text = text.strip().rstrip(".، ").strip()
        text = re.sub(r"[،,]?\s*أَوْ\s*$", "", text.strip())
        text = re.sub(r"\s+", " ", text).strip()
        text = re.sub(r"\s*([،.:])\s*", r"\1 ", text).strip()
        text = re.sub(r"\s+", " ", text).strip().rstrip(".،").strip()

        evening = ""
        if meta.get("evening"):
            old, new = meta["evening"]
            evening = must_replace(text, old, new)
            for old2, new2 in meta.get("evening_extra", []):
                evening = must_replace(evening, old2, new2)

        rows.append(dict(
            order=order,
            id=meta["id"],
            times=meta["times"],
            repeat=meta["repeat"],
            title=meta["title"],
            reference=meta["reference"],
            note=meta.get("note") or "",
            printedRepeat=phrase,
            sourcePage=meta["sourcePage"],
            text=text,
            eveningText=evening,
            eveningQuote=meta.get("evening_quote", ""),
        ))
    return rows


def write_tsv(rows) -> str:
    lines = list(TSV_HEADER)
    for row in rows:
        fields = [
            str(row["order"]),
            row["id"],
            row["times"],
            str(row["repeat"]),
            row["title"],
            row["reference"],
            row["note"],
            row["printedRepeat"],
            str(row["sourcePage"]),
            row["text"],
            row["eveningText"],
            row["eveningQuote"],
        ]
        for field in fields:
            if "\t" in field or "\n" in field:
                sys.exit(f"field for {row['id']} contains a tab or newline")
        lines.append("\t".join(fields))
    data = "\n".join(lines) + "\n"
    (ASSETS / "adhkar.tsv").write_text(data, encoding="utf-8")
    return data


def write_takhrij() -> None:
    blocks = [TAKHRIJ_HEADER]
    for page in PAGE_RANGE:
        footnotes = [line.strip() for line in load_page(page) if FOOTNOTE_LINE.match(line.strip())]
        blocks.append(f"\n## page {page}\n")
        blocks.append(f"https://shamela.ws/book/31307/{page}\n")
        if not footnotes:
            blocks.append("(no footnote on this page)\n")
            continue
        for line in footnotes:
            blocks.append(line + "\n")
    (ASSETS / "takhrij_source_pages.txt").write_text("".join(blocks), encoding="utf-8")


def main() -> None:
    if not ASSETS.is_dir():
        sys.exit(f"asset directory not found: {ASSETS}")
    rows = adhkar_rows()
    data = write_tsv(rows)
    write_takhrij()

    digest = hashlib.sha256(data.encode("utf-8")).hexdigest()
    print(f"adhkar.tsv: {len(rows)} items, sha256 {digest}")
    provenance = (ASSETS / "PROVENANCE.md").read_text(encoding="utf-8")
    if digest in provenance:
        print("PROVENANCE.md records this checksum")
    else:
        print("PROVENANCE.md does NOT record this checksum; update it", file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
