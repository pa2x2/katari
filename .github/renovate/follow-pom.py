"""Sets a version in gradle/libs.versions.toml to the one a library's POM on Maven Central depends on, for a library the
app must take at the version another one was built against.

    follow-pom.py <catalog version key> <group>:<artifact>:<version> <followed group>[:<artifact>]
"""

import re
import sys
import urllib.request
import xml.etree.ElementTree as ElementTree
from pathlib import Path

if len(sys.argv) != 4:
    sys.exit(__doc__)
key, (group, artifact, version), followed = sys.argv[1], sys.argv[2].split(":"), sys.argv[3].split(":")
pom_url = (
    f"https://repo.maven.apache.org/maven2/{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.pom"
)
with urllib.request.urlopen(pom_url) as response:
    pom = ElementTree.fromstring(response.read())
ns = {"m": pom.tag[1 : pom.tag.index("}")]} if pom.tag.startswith("{") else {"m": ""}
versions = {
    dependency.findtext("m:version", namespaces=ns)
    for dependency in pom.iterfind("m:dependencies/m:dependency", ns)
    if [dependency.findtext("m:groupId", namespaces=ns), dependency.findtext("m:artifactId", namespaces=ns)][
        : len(followed)
    ]
    == followed
}
if len(versions) != 1 or None in versions or any("$" in v for v in versions):
    sys.exit(f"{pom_url} names {sorted(map(str, versions)) or 'no'} version for {':'.join(followed)}, not exactly one")

path = Path("gradle/libs.versions.toml")
text, count = re.subn(rf'^{re.escape(key)} = "[^"]*"', f'{key} = "{versions.pop()}"', path.read_text(), flags=re.M)
if count != 1:
    sys.exit(f"{path} has {count} entries named {key}")
path.write_text(text)
