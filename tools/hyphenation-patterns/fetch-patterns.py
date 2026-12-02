#!/usr/bin/env python3
"""Copies hyph-utf8's hyphenation patterns into the book reader's desktop resources and the desktop licence screen.

Skia, which draws the desktop app's text, has no hyphenation, so the desktop book reader hyphenates with these
patterns itself. Each language's `.pat.txt` and `.hyp.txt` files, the form hyph-utf8 publishes for programs other than
TeX, are copied unmodified, and beside them a `.notice.txt` with the copyright and licence notice from the header of
the language's `.tex` file. `languages.tsv` maps language tags to them with their typesetting hyphenmins, and the
licence screen gets one library with every copied file's notice.

Usage: fetch-patterns.py (from anywhere; paths are relative to the repository)
"""
import io
import json
import re
import shutil
import tarfile
import urllib.request
from pathlib import Path

COMMIT = "5684c0f51c0b81133db2efbe60a408b4155a3ff5"
ARCHIVE = f"https://github.com/hyphenation/tex-hyphen/archive/{COMMIT}.tar.gz"
PATTERNS = "hyph-utf8/tex/generic/hyph-utf8/patterns"

REPOSITORY = Path(__file__).resolve().parents[2]
RESOURCES = REPOSITORY / "features/entry-interactions/book/src/desktopMain/resources/app/katari/entry/interactions/book/hyphenation"
LICENCES = REPOSITORY / "desktop/licences"
LICENCE_PREFIX = "hyphenation-patterns-"

# Language tag (lowercase BCP 47, matched by its longest prefix) -> pattern file. Left out: patterns only under the GPL
# or LGPL (cs, id, mk, sr-cyrl, lv, hy) or no licence at all (ro, mn-cyrl-x-lmc), scripts that are not hyphenated
# (ar, fa, he, vi have no patterns; th breaks lines by dictionary) and variants no language tag names.
LANGUAGES = {
    "af": "af", "am": "mul-ethi", "as": "as", "be": "be", "bg": "bg", "bn": "bn", "ca": "ca", "cop": "cop",
    "cu": "cu", "cy": "cy", "da": "da", "de": "de-1996", "de-1901": "de-1901", "de-ch": "de-ch-1901",
    "el": "el-monoton", "en": "en-us", "en-gb": "en-gb", "eo": "eo", "es": "es", "et": "et", "eu": "eu",
    "fi": "fi", "fr": "fr", "fur": "fur", "ga": "ga", "gl": "gl", "grc": "grc", "gu": "gu", "hi": "hi", "hr": "hr",
    "hsb": "hsb", "hu": "hu", "ia": "ia", "is": "is", "it": "it", "ka": "ka", "kk": "kk", "kmr": "kmr", "kn": "kn",
    "la": "la", "lt": "lt", "ml": "ml", "mn": "mn-cyrl", "mr": "mr", "nb": "nb", "nl": "nl", "nn": "nn", "no": "nb",
    "oc": "oc", "or": "or", "pa": "pa", "pl": "pl", "pms": "pms", "pt": "pt", "rm": "rm", "ru": "ru", "sa": "sa",
    "sk": "sk", "sl": "sl", "sq": "sq", "sr": "sh-cyrl", "sr-latn": "sh-latn", "sv": "sv", "ta": "ta", "te": "te",
    "ti": "mul-ethi", "tk": "tk", "tr": "tr", "uk": "uk",
}


def main():
    with urllib.request.urlopen(ARCHIVE) as response:
        archive = tarfile.open(fileobj=io.BytesIO(response.read()), mode="r:gz")
    root = f"tex-hyphen-{COMMIT}/{PATTERNS}"

    def member(path):
        try:
            return archive.extractfile(f"{root}/{path}").read().decode("utf-8")
        except KeyError:
            return None

    shutil.rmtree(RESOURCES, ignore_errors=True)
    RESOURCES.mkdir(parents=True)
    copied = {}
    index = []
    for tag, name in sorted(LANGUAGES.items()):
        if name not in copied:
            tex = member(f"tex/hyph-{name}.tex")
            copied[name] = tex
            for kind in ("pat", "hyp"):
                listed = member(f"txt/hyph-{name}.{kind}.txt")
                if listed is not None:
                    (RESOURCES / f"hyph-{name}.{kind}.txt").write_text(listed, encoding="utf-8")
            (RESOURCES / f"hyph-{name}.notice.txt").write_text("\n".join(notice(tex)) + "\n", encoding="utf-8")
        left, right = hyphenmins(copied[name])
        index.append(f"{tag}\t{name}\t{left}\t{right}")
    (RESOURCES / "languages.tsv").write_text("\n".join(index) + "\n", encoding="utf-8")

    write_licences(copied)
    print(f"{len(LANGUAGES)} language tags, {len(copied)} pattern files")


def hyphenmins(tex):
    header = header_lines(tex)
    text = "\n".join(header)
    block = re.search(r"typesetting:\s*\n\s*left:\s*(\d+)\s*\n\s*right:\s*(\d+)", text)
    if not block:
        block = re.search(r"hyphenmins:\s*\n(?:\s*generation:\s*\n)?\s*left:\s*(\d+)\s*\n\s*right:\s*(\d+)", text)
    return (int(block.group(1)), int(block.group(2))) if block else (2, 2)


def header_lines(tex):
    lines = []
    for line in tex.splitlines():
        if not line.startswith("%"):
            break
        lines.append(line[1:].removeprefix(" "))
    return lines


def write_licences(copied):
    libraries = LICENCES / "libraries"
    licenses = LICENCES / "licenses"
    for stale in [*libraries.glob(f"{LICENCE_PREFIX}*.json"), *licenses.glob(f"{LICENCE_PREFIX}*.json")]:
        stale.unlink()
    ids = []
    for name, tex in sorted(copied.items()):
        licence_id = f"{LICENCE_PREFIX}{name}"
        ids.append(licence_id)
        title = next((line[len("title: "):] for line in header_lines(tex) if line.startswith("title: ")), name)
        write_json(licenses / f"{licence_id}.json", {
            "hash": licence_id,
            "name": title,
            "content": "\n".join(notice(tex)) + "\n",
        })
    write_json(libraries / f"{LICENCE_PREFIX}hyph-utf8.json", {
        "uniqueId": "org.hyphenation:hyph-utf8",
        "artifactVersion": COMMIT[:7],
        "name": "hyph-utf8 hyphenation patterns",
        "description": "The patterns the desktop book reader hyphenates words with.",
        "website": "https://www.hyphenation.org",
        "licenses": ids,
    })


def notice(tex):
    """The header of a `.tex` file down to its typesetting details: what it is, who holds its copyright and its licence."""
    lines = []
    for line in header_lines(tex):
        if line.startswith("hyphenmins:") or line.startswith("texlive:"):
            break
        lines.append(line)
    return lines


def write_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
