#!/usr/bin/env bash
# Moves the reduced ONNX Runtime to another ONNX Runtime version, or, without one, rebuilds the current version after
# models were added or changed. Without one on a Renovate branch, which moved the catalog to a new version but not
# ORT_COMMIT, it makes that version's first build instead.
#
#   upgrade.sh [version]
#
# Points gradle/libs.versions.toml at the new version of both libraries (and workspace.sh at the version's commit), then
# runs required-operators.sh, build.sh and verify.sh, stopping at the first failure. Needs an arm64 device that runs
# 32-bit code and an x86_64 emulator connected, and Docker. After a failure, fix its cause and run the remaining
# scripts directly, as running this again would move to yet another version. Afterwards, try the Android and the
# desktop app with -PlocalOnnxRuntime, run publish-release.sh, commit, and push.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
root=$(git -C "$here" rev-parse --show-toplevel)
catalog=$root/gradle/libs.versions.toml
current=$(sed -n 's/^onnxruntime = "\([^"]*\)".*/\1/p' "$catalog")

base=${current%%-*}
target=${1:-$base}
# The version's tag went with github.com/microsoft/onnxruntime (see workspace.sh), but the nuspec of Microsoft's NuGet
# package of each release still names the commit it was built from in full. Looked up before anything changes, so a
# failed lookup leaves the version where it was.
nuspec=https://api.nuget.org/v3-flatcontainer/microsoft.ml.onnxruntime/$target/microsoft.ml.onnxruntime.nuspec
if ! description=$(curl -sSfL "$nuspec"); then
    echo "Microsoft published no NuGet package of ONNX Runtime $target" >&2
    exit 1
fi
commit=$(python3 -I -c '
import re, sys, xml.etree.ElementTree as tree
repository = tree.parse(sys.stdin).getroot().find("./{*}metadata/{*}repository")
if (repository is None
        or not re.fullmatch(r"https://github\.com/microsoft/onnxruntime(\.git)?", repository.get("url", ""), re.I)
        or not re.fullmatch("[0-9a-f]{40}", repository.get("commit", ""))):
    sys.exit(1)
print(repository.get("commit"))' <<< "$description") || {
    echo "$nuspec names no ONNX Runtime $target commit" >&2
    exit 1
}
if [ $# -eq 1 ]; then
    version=$target
elif [ "$commit" != "$(sed -n 's/^ORT_COMMIT=//p' "$here/workspace.sh")" ]; then
    # Renovate moved the catalog to a new ONNX Runtime but not ORT_COMMIT: this is that version's first build.
    version=$current
else
    build=${current#"$base"}
    build=${build#-}
    version=$base-$((${build:-1} + 1))
fi
sed -i "s/^ORT_COMMIT=.*/ORT_COMMIT=$commit/" "$here/workspace.sh"
sed -i "s/^onnxruntime = \"$current\"/onnxruntime = \"$version\"/" "$catalog"
echo "onnxruntime $current -> $version"

"$here/required-operators.sh"
"$here/build.sh"
"$here/verify.sh"
