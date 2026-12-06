#!/usr/bin/env bash
# Builds the desktop libarchive jar from what workspace.sh and build-jar.sh say now, under new coordinates: run it on a
# branch that moves a source (a Renovate pull request) or changes the build, before publishing.
#
# It runs pin-sources.sh, then gives the jar its version in gradle/libs.versions.toml, then runs build-jar.sh, stopping
# at the first failure. A published jar is never replaced, so the version moves only while the current one is
# published: to the new libarchive version when libarchive moved, otherwise to the next -<n> rebuild of the current
# one. Running it again after a failure keeps the version it gave, so fix the cause and run it again.
#
# Afterwards, try the desktop app with -PlocalLibarchive=true, run publish-release.sh, then commit and push.
#
# Requires what pin-sources.sh and build-jar.sh do.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)

"$here/pin-sources.sh"

. "$here/workspace.sh"

# Whether the release jar at URL $1, which Gradle downloads, exists.
published() {
    local status
    status=$(curl -sIL -o /dev/null -w '%{http_code}' "$1" || true)
    case $status in
        200) return 0 ;;
        404) return 1 ;;
        *)
            echo "$1 answered HTTP $status" >&2
            exit 1
            ;;
    esac
}

repository=$(git -C "$root" remote get-url origin | sed -E 's#^(git@github\.com:|https://github\.com/)##; s#\.git$##')
libarchive_version=$(source_field libarchive 1)
base=${jar_version%%-*}
version=$jar_version
if [ "$base" != "$libarchive_version" ]; then
    version=$libarchive_version
elif published "https://github.com/$repository/releases/download/$release_tag/$(basename "$staged_jar")"; then
    build=${jar_version#"$base"}
    build=${build#-}
    version=$base-$((${build:-0} + 1))
fi
if [ "$version" != "$jar_version" ]; then
    sed -i "s/^libarchive-desktop = \"$jar_version\"/libarchive-desktop = \"$version\"/" "$root/gradle/libs.versions.toml"
    echo "libarchive-desktop $jar_version -> $version"
fi

"$here/build-jar.sh"
