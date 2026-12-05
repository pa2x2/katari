"""Moves a library's component in gradle/verification-metadata.xml to a new release, with the sums the release
publishes: the releases of the pa2x2 forks, which publish io.github.<owner>:<name>-<platform> from
github.com/<owner>/<name> under the tag <name>-<version>, with <name>-<version>-SHA256SUMS.txt.

    release-checksums.py io.github.<owner>:<name>-<platform> <version>
"""

import re
import sys
import urllib.request
from pathlib import Path

if len(sys.argv) != 3:
    sys.exit(__doc__)
(group, module), version = sys.argv[1].split(":"), sys.argv[2]
repository = f"{group.removeprefix('io.github.')}/{module.rsplit('-', 1)[0]}"
release = f"{repository.split('/')[1]}-{version}"
sums_file = f"{release}-SHA256SUMS.txt"
with urllib.request.urlopen(f"https://github.com/{repository}/releases/download/{release}/{sums_file}") as response:
    sums = {name: digest for digest, name in (line.split() for line in response.read().decode().splitlines() if line)}

path = Path("gradle/verification-metadata.xml")
text = path.read_text()
pattern = re.compile(
    rf'( *<component group="{re.escape(group)}" name="{re.escape(module)}" version=")([^"]+)(">.*?</component>)', re.S
)
match = pattern.search(text)
if not match:
    sys.exit(f"{path} has no component {group}:{module}")
old_version = match.group(2)
component = match.group(1) + version + match.group(3).replace(old_version, version)


def artifact_sum(artifact):
    name = artifact.group(1)
    if name not in sums:
        sys.exit(f"{sums_file} has no sum for {name}")
    return f'{artifact.group(0).split("<sha256")[0]}<sha256 value="{sums[name]}" origin="{sums_file}"/>'


component = re.sub(r'<artifact name="([^"]+)">\s*<sha256 [^>]*/>', artifact_sum, component)
path.write_text(text[: match.start()] + component + text[match.end() :])
