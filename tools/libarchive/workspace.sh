# Sourced by the libarchive scripts next to it: what they build, where they keep downloads and builds, and where they
# stage the jar. The jar's version comes from gradle/libs.versions.toml: the libarchive version, with a -<n> suffix for
# later builds of it (a published jar is never replaced, so a rebuild for another zlib, say, needs new coordinates).
#
# Each source is pinned by its SHA-256, so a replaced download cannot change what gets built. A version moves by changing
# it and its URL; pin-sources.sh (which upgrade.sh runs) then checks the new download against what its project
# publishes and records its SHA-256 here.

# The oldest glibc the library may need. The JetBrains Runtime the AppImage ships needs 2.28, so a lower floor gains
# nothing and a higher one would drop distributions the app runs on today.
GLIBC_FLOOR=2.28

ZIG_VERSION=0.17.1
ZIG_URL=https://ziglang.org/download/$ZIG_VERSION/zig-x86_64-linux-$ZIG_VERSION.tar.xz
ZIG_SHA256=3581863e3cbcfd0fce0efc682ce7e9e93da96668a977791d356a26d2a7e9b17a
# The key Zig signs its downloads with, from https://ziglang.org/download/.
ZIG_MINISIGN_KEY=RWSGOq2NVecA2UPNdBUZykf1CCb147pkmdtYxgb3Ti+JO/wCYvhbAb/U

# name version url sha256; libarchive first, then the libraries built into it. A source with a key in signing-keys/
# (<name>.asc) must come with an OpenPGP signature at its URL plus .asc or .sig; one without, with a SHA-256 its project
# publishes at its URL plus .sha256 (lz4 signs nothing).
SOURCES=(
    "libarchive 3.8.11 https://github.com/libarchive/libarchive/releases/download/v3.8.11/libarchive-3.8.11.tar.xz a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2"
    "zlib 1.4 https://github.com/madler/zlib/releases/download/v1.4/zlib-1.4.tar.xz 4f11c512053d7bab8d9e9b89bde3575add3e4c50a383b42ef6cb837035fc5a7c"
    "bzip2 1.0.8 https://sourceware.org/pub/bzip2/bzip2-1.0.8.tar.gz ab5a03176ee106d3f0fa90e381da478ddae405918153cca248e682cd0c4a2269"
    "xz 5.8.4 https://github.com/tukaani-project/xz/releases/download/v5.8.4/xz-5.8.4.tar.xz 4ce24038fd4221e0d13bc1a2de7a4db56e90b92b3bf75321f6c14be73f65de4b"
    "zstd 1.6.0 https://github.com/facebook/zstd/releases/download/v1.6.0/zstd-1.6.0.tar.gz eb33e51f49a15e023950cd7825ca74a4a2b43db8354825ac24fc1b7ee09e6fa3"
    "lz4 1.11.1 https://github.com/lz4/lz4/releases/download/v1.11.1/lz4-1.11.1.tar.gz 683fed08a844ad012196381e40badf80c0bbe4962959761416d41c9e67d77ec7"
)

here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
root=$(git -C "$here" rev-parse --show-toplevel)
jar_version=$(sed -n 's/^libarchive-desktop = "\([^"]*\)".*/\1/p' "$root/gradle/libs.versions.toml")
work=${LIBARCHIVE_BUILD_DIR:-$HOME/.cache/katari-libarchive}
downloads=$work/downloads
release_tag=libarchive-$jar_version
# settings.gradle.kts reads the staged jar from here with -PlocalLibarchive=true, in the layout of the release
# download URL.
staged_jar=$work/release/$release_tag/libarchive-linux-x86-64-$jar_version.jar

# Prints field $2 of source $1: 1 for its version, 2 for its URL, 3 for its SHA-256.
source_field() {
    local entry
    for entry in "${SOURCES[@]}"; do
        read -r -a fields <<< "$entry"
        if [ "${fields[0]}" = "$1" ]; then
            echo "${fields[$2]}"
            return
        fi
    done
    echo "no source $1" >&2
    exit 1
}

# Downloads $1 to $2 unless it is there.
download() {
    if [ ! -f "$2" ]; then
        mkdir -p "$(dirname "$2")"
        curl -sSfL -o "$2.part" "$1"
        mv "$2.part" "$2"
    fi
}

# Downloads $1 to $2 unless it is there, and stops unless it has the SHA-256 $3.
fetch() {
    download "$1" "$2"
    local actual
    actual=$(sha256sum < "$2" | cut -d' ' -f1)
    if [ "$actual" != "$3" ]; then
        echo "$1 has SHA-256 $actual, not the pinned $3" >&2
        exit 1
    fi
}
