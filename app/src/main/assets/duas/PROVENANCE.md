# Ramadan duas: where every word comes from

This directory is the Ramadan duaa set the app ships. There is no network call behind it: the text
is bundled, and it is bundled with its source attached rather than as anonymous strings. The same
corpus is what the assistant's duaa answers come from, so a question about the iftar duaa still gets
the real text on a phone with no connection.

| File | What it is |
| --- | --- |
| `duas.tsv` | The 9 duas, one per line, with the occasions each belongs to and the hadith reference the book prints for it. |
| `takhrij_source_pages.txt` | The fetched pages verbatim, including the book's own footnote paragraph for every item. The evidence behind each `reference` column. |
| `source_pages.txt` | The same pages with the site's furniture and the book's footnote lines removed: the text the wording was cut from. `DuaCatalogTest` checks every duaa against it word for word. |
| `PROVENANCE.md` | This file. |

## The book

- **حصن المسلم من أذكار الكتاب والسنة** — د. سعيد بن علي بن وهف القحطاني.
- Chapters **٦٦-٧٥**: رؤية الهلال، الإفطار، الطعام، الضيافة، الصائم إذا حضر الطعام ولم يفطر.
- One duaa is not from this book: **دعاء ليلة القدر**, from رياض الصالحين (hadith 1195), because the
  digital copy of حصن المسلم used here has no chapter for it.

## The pages the text was taken from

- المكتبة الشاملة, `https://shamela.ws/book/31307/{106..111}` — printed pages ١٠٧-١١٢, fetched
  **2026-12-11, 14:21-14:22 EET**, each page saved as the fetcher returned it.
- رياض الصالحين, `https://sunnah.com/riyadussalihin:1195`, fetched the same day.
- سنن الترمذي، كتاب الدعوات `https://www.islamweb.net/ar/library/content/2/3435/`, kept as the
  second copy that shows the same hadith (٣٥١٣) with الترمذي's own words «حديث حسن صحيح».

## How the text was taken

1. `scripts/duas/build_duas_assets.py` reads the saved pages, not the network.
2. The site's furniture (running heads, page navigator, table of contents, search box) and the
   book's footnote lines are removed before an item is cut, so a duaa that runs across a page break
   is joined to its own continuation and not to the footnote of the page before it.
3. Each item is taken from between its `((` and `))`, with the book's inline footnote marks removed.
   Nothing else is touched: no word added, dropped, re-ordered or re-vocalised.
4. `sha256(duas.tsv)` = `7a742259c9e4d1ba70e2b00ad25b90c4d4b28ac0b3fc1c3c1e09327025733529`.
   Re-running the script over the same pages produces the same bytes.

## The one editorial decision

The Laylat al-Qadr duaa is shipped as رياض الصالحين prints it, **without** the word «كريم» that
appears in some copies of سنن الترمذي: الألباني said in الصحيحة (٧/١٠١١-١٠١٢) that the addition has no
basis in any of the earlier sources, and the row carries that note so the person reading it can see
why the wording is shorter than the one they may have heard.
