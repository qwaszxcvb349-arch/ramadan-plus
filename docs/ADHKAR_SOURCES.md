# The seven adhkar sets: where the text would come from

Written 13 December 2026, before a line is transcribed. The rule this file exists to enforce: no
dhikr is written from memory and no set is drawn until its text carries a page and a reference that
someone else can check.

## The source

**حصن المسلم من أذكار الكتاب والسنة** — د. سعيد بن علي بن وهف القحطاني, the same book section 27 of
`assets/adhkar/adhkar.tsv` was transcribed from, so the whole screen keeps one provenance instead of
stitching editions together.

Digital copy: المكتبة الشاملة, book **31307** (`https://shamela.ws/book/31307/{page}`).

**Numbering.** Shamela's page in the URL runs one below the number it prints on the page: `/53` opens
a page headed «ص54». The `sourcePage` column and the `## page N` headers in
`assets/adhkar/takhrij_source_pages.txt` use shamela's numbers, and these notes do too.

## Page map, checked against the site on 13 December 2026

| Set in the design | Chapter in the book | Shamela pages | Printed pages |
| --- | --- | --- | --- |
| أذكار الاستيقاظ | ١ — أذكار الاستيقاظ من النوم | 11–14 | 12–15 |
| أذكار المسجد | ١٢–١٤ — الذهاب إلى المسجد، دخوله، الخروج منه | 20–23 | 21–24 |
| أذكار النوم | ٢٨ — أذكار النوم | 68–75 | 69–76 |
| السفر | ٩٦ — دعاء السفر (with ١٠٢ التكبير في سير السفر and ١٠٥ ذكر الرجوع من السفر) | 119–121, 125–127 | 120–122, 126–128 |

The pages fetched for these chapters are saved beside the build script in
`scripts/adhkar/source_pages/`, exactly as retrieved, the way section 27's pages were.

## Three of the seven sets have no chapter in this book

This is the finding that matters for sign-off, and it is not a gap I can fill by transcribing harder:

- **الرقية** — the book has no chapter by that name. It has «ما يعوذ به الأولاد» (page 92) and the
  morning/evening set contains the three Quls and آية الكرسي, but a ruqyah set as the design draws it
  is a selection somebody has to make and defend, not a chapter to copy.
- **أدعية مأثورة** — the book's supplications are situational chapters (الهم والحزن، الكرب، قضاء الدين،
  and so on), one per situation. A single "authentic supplications" card is a selection across many
  chapters.
- **أدعية قرآنية** — the Quranic supplications are verses of the Quran. They are not in this book as a
  set, and their source is the Quran text the app already ships, with the verse reference as the
  citation.

So the plan is: transcribe the four chapters that exist, and put the three selections in front of him
as a choice - which supplications, from which chapters, in what order - before any of them is drawn.
A set made by choosing on his behalf is exactly the thing that should not ship without him seeing it.

## How the text is taken

`scripts/adhkar/build_adhkar_assets.py` does the work, and it does not touch the network: it reads the
saved pages, strips the site's furniture and the book's own footnote markers, moves the printed repeat
instruction into its own column, and writes the table. Its output is checksummed into
`PROVENANCE.md`, so anyone can re-run it and get the same bytes.

The editorial columns - a short title, when the set is said, how many times, and the footnote
shortened to collection and number - are the only hand-written part, and every one of them points at a
page.

## What "dark" means

The rows go into the table and the tests, and no card is drawn for them. `AdhkarCatalogTest` fails a
row with no reference or no page, and pins each set's count, so a half-copied set cannot pass as a
short one. A card appears the day he signs that set off, and not before.
