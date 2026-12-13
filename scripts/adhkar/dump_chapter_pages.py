#!/usr/bin/env python3
"""Print the saved pages of a chapter, cleaned, one page at a time.

This is the reading step before the editorial step: `build_adhkar_assets.py` needs a title, a time,
a repeat and a shortened footnote for every item, and those are read off the book's own pages. This
script does not decide anything - it strips the site's furniture and the footnote markers and prints
what is left, page by page, with the page number on every block, so the person filling the metadata
is reading the book and not a summary of it.

    python3 scripts/adhkar/dump_chapter_pages.py waking 11 14

Nothing is written and nothing is fetched: the pages have to be in `source_pages/` already.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_adhkar_assets as build  # noqa: E402  (same directory, reused on purpose)


def main(argv):
    if len(argv) != 4:
        sys.exit("usage: dump_chapter_pages.py <name> <first page> <last page>")
    name, first, last = argv[1], int(argv[2]), int(argv[3])
    for page in range(first, last + 1):
        print(f"===== {name} - shamela page {page} (printed page {page + 1})")
        for line in build.body_lines(page):
            print(line)
        print()


if __name__ == "__main__":
    main(sys.argv)
