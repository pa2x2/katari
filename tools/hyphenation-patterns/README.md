# Hyphenation patterns

The desktop book reader hyphenates words itself, since Skia, which draws the desktop app's text, has no hyphenation.
It uses the [hyph-utf8](https://www.hyphenation.org) patterns, the same TeX patterns Android's hyphenation is built
from. `fetch-patterns.py` copies them, at the tex-hyphen commit it names, into
`features/entry-interactions/book/src/desktopMain/resources/app/katari/entry/interactions/book/hyphenation/`:

- `hyph-<name>.pat.txt` and `hyph-<name>.hyp.txt`, hyph-utf8's patterns and exceptions, unmodified;
- `hyph-<name>.notice.txt`, the copyright and licence notice from the header of the language's `.tex` file;
- `languages.tsv`, which maps language tags to pattern files with their typesetting hyphenmins.

It also writes the licence screen's entry for them, `desktop/licences/*/hyphenation-patterns-*.json`.

`LANGUAGES` in the script lists the languages copied. Patterns available only under the GPL or the LGPL, or without
a licence, are left out.

Run it after changing the commit or the language list:

```sh
python3 tools/hyphenation-patterns/fetch-patterns.py
```
