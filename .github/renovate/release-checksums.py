"""Moves a library's component in gradle/verification-metadata.xml to a new GitHub release, with the SHA-256 sums the
release publishes.

    release-checksums.py <group>:<module> <version>
"""

import re
import sys
import urllib.request
from pathlib import Path

# The releases settings.gradle.kts downloads each library from: the repository, the release's tag and its sums file.
RELEASES = {
    "io.github.pa2x2:image-decoder-android": ("pa2x2/image-decoder", "image-decoder-{}", "image-decoder-{}"),
    "io.github.pa2x2:image-decoder-jvm": ("pa2x2/image-decoder", "image-decoder-{}", "image-decoder-{}"),
    "io.github.pa2x2:quickjs-kt-android": ("pa2x2/quickjs-kt", "quickjs-kt-{}", "quickjs-kt-{}"),
    "io.github.pa2x2:quickjs-kt-jvm": ("pa2x2/quickjs-kt", "quickjs-kt-{}", "quickjs-kt-{}"),
    "app.katari.libmpv:libmpv-android": ("pa2x2/mpv-android", "libmpv-{}", "libmpv-android-{}"),
}

if len(sys.argv) != 3 or sys.argv[1] not in RELEASES:
    sys.exit(__doc__)
(group, module), version = sys.argv[1].split(":"), sys.argv[2]
repository, tag, sums_name = RELEASES[sys.argv[1]]
sums_file = f"{sums_name.format(version)}-SHA256SUMS.txt"
url = f"https://github.com/{repository}/releases/download/{tag.format(version)}/{sums_file}"
with urllib.request.urlopen(url) as response:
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
