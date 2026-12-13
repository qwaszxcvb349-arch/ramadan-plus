# Adhkar data: where every word comes from

This directory is the morning and evening adhkar the app ships. There is no network call behind
it: the text is bundled, and it is bundled with its source attached rather than as anonymous
strings.

| File | What it is |
| --- | --- |
| `adhkar.tsv` | The 24 adhkar of the section, one per line, with the repeat count, when each is said, and the hadith reference the book prints for it. |
| `takhrij_source_pages.txt` | The book's own footnote paragraph for every source page, verbatim as retrieved. The evidence behind each `reference` column. |
| `PROVENANCE.md` | This file. |

## The book

- **حصن المسلم من أذكار الكتاب والسنة** — د. سعيد بن علي بن وهف القحطاني.
- **Section ٢٧: أذكار الصباح والمساء** — 24 items in the printed edition, items ٧٥ to ٩٨ in the
  numbering of the digital copy used below.

## The digital copy the text was taken from

- المكتبة الشاملة (al-Maktaba al-Shamila), `https://shamela.ws`, book id **31307**, shamela page
  numbers **53-67** (`https://shamela.ws/book/31307/{page}`), which are printed pages **54-68**:
  shamela's page in the URL runs one below the number it prints on the page, checked against the
  site on 2026-12-13 (`/book/31307/53` opens a page headed «ص54», `/book/31307/67` one headed
  «ص68»). The `sourcePage` column and the `## page N` headers use shamela's numbers so the page
  check in `AdhkarCatalogTest` keys on one numbering.
- Retrieved **2026-12-10, 23:38-23:40 EET**. Each page was fetched once and the fetched text was
  kept; the adhkar wording in `adhkar.tsv` was extracted from those pages by script, not retyped.

## How the text was taken

1. The fetched page text has the site's furniture in it: running heads, the page navigator, the
   table of contents, the book's author line, and the printed page number. All of it is stripped.
2. The book prints the repeat instruction inside the item, in parentheses — `(ثلاثَ مرَّاتٍ)`,
   `(مائةَ مرَّةٍ إذا أصبحَ)`. That is editorial instruction, not recited wording, so it moves to
   the `printedRepeat` column and the `text` column keeps only the dhikr.
3. Inline footnote markers (`(١)`, `(٢)` …) are removed. They are pointers to the book's
   footnotes, which are the `takhrij_source_pages.txt` blocks.
4. Nothing else is touched. No word of a dhikr is added, dropped, re-ordered or re-vocalised, and
   the extraction is deterministic: re-running it over the same fetched pages produces the same
   bytes (checksum below).

## Second copy, and what the comparison found

The same section was fetched from **رسالة الحرمين** at `risala.prh.gov.sa/ar/content/51` (a
`gov.sa` publication platform carrying the book in a fully vocalised modern edition; fetched
2026-12-10, same session). After folding diacritics, punctuation and the honorific ﷺ, **22 of the
24 items matched that edition word for word**.

The two that did not match are the two Quranic items (آية الكرسي, and الإخلاص/الفلق/الناس). They
differ only in Quranic orthography: that edition prints them in the Uthmani script (the same
script as the Tanzil text the app already bundles in `core/quran`), while the copy used here
prints them in ordinary Arabic spelling. No wording differs. The app ships the copy from the
source named above so that one file has one provenance, rather than splicing two editions.

## The hadith reference on each item

Each item carries the book's own تخريج — the collection and number the compiler cites, plus any
grading note he adds (`صححه الألباني`, `حسّنه ابن باز`, and so on). The `reference` column is a
shortened form of that footnote; the whole footnote paragraph is in
`takhrij_source_pages.txt` under the page number in the item's `sourcePage` column.

This is machine-checked. `AdhkarCatalogTest` pulls every number out of an item's `reference` and
fails if that number does not appear in the verbatim footnote block for its `sourcePage`. A
mistyped or invented hadith number cannot pass the unit tests.

## The evening forms

The book gives the evening wording for six items (٣، ٤، ٦، ٧، ١٥، ١٦) as a variant phrase in its
footnote rather than by reprinting the item: «وإذا أمسى قال: أمسينا وأمسى الملك لله», and so on.
For those six, `eveningText` is the morning text with exactly the phrase the footnote names
swapped in, and `eveningQuote` keeps the footnote sentence verbatim so the substitution can be
checked against the source. Every other item uses the same wording morning and evening, and
`eveningText` is empty.

Items ١٩، ٢٠، ٢١ are morning only and item ٢٣ is evening only, because that is what the book says
about them («إذا أصبحَ», «إذا أمسى»). The `times` column records it.

## Rights

What the source's own terms say, read on 2026-12-10 (`https://shamela.ws/page/terms`, last updated
19 September 2026): the service is a public read-only research service; use is allowed "for lawful
research, reading, and citation", and "Rights in books, editions, and other materials remain with
their respective holders as applicable. These terms do not grant rights to reuse content beyond
permission from the rights holder or applicable law."

So the source grants no licence. The book itself carries no licence statement that I could find,
and it is in print with several publishers; the compiled selection and this vocalised edition
belong to its rights holders. The hadith texts the compiler quotes are classical and long out of
copyright; what a rights holder could claim is the compilation and the edition.

What the app does about it, in the app itself:

- The adhkar screen names the book, its author, the section, the digital source and the retrieval
  date, in `AdhkarCredits`, on screen and not only in a repository file.
- Every item shows its hadith reference under the text, so a reader can check the attribution of
  the words in front of them.
- Nothing from the book is downloaded, uploaded, resold or redistributed as data; the text is used
  inside the app only.

**Open, and the product owner's to decide:** whether shipping the compiled text is acceptable
under his reading of the rights position, and — the same question `docs/CREDITS.md` already asks
about the everyayah recitations — what happens to it if RAMADAN+ ever becomes commercial. This
file records provenance, not permission. Reading the compilation's status as "a free-distribution
religious text, credited in place" is my reading, not a licence, and it is flagged rather than
assumed.

## Checksum

```
sha256(adhkar.tsv) = 2e1716895e08366ef94afa04cc9d33c3187e0d1d6d7ddde7688eefb7715e9516
```

`AdhkarCatalogTest` parses the shipped file itself, so a hand edit that breaks a line or drops a
reference fails CI rather than reaching a reader.
