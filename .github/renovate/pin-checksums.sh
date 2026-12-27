#!/usr/bin/env bash
# Records the checksums gradle/katari.versions.toml pins beside a download, after Renovate has moved the download's
# version: the sums JetBrains and Adoptium publish beside their archives, and for the other downloads the SHA-256 of the
# files themselves. libarchive and the libraries built into it are first checked against what their projects publish,
# and their entries in the desktop app's licences screen brought up to date. PDFium's archives are checked against the
# attestation GitHub signed when bblanchon/pdfium-binaries built them, and both apps' licences screens follow.
#
#     pin-checksums.sh jbr | sync-server-runtime | appimagetool | appimage-runtime | ncnn | pdfium | zig
#     pin-checksums.sh libarchive | zlib | bzip2 | xz | zstd | lz4
set -euo pipefail

versions=gradle/katari.versions.toml

value() {
    sed -n "s/^$1 = \"\(.*\)\"$/\1/p" "$versions"
}

record() {
    if [[ ! $2 =~ ^[0-9a-f]{64}([0-9a-f]{64})?$ ]]; then
        echo "No checksum to record for $1" >&2
        exit 1
    fi
    sed -i "s/^$1 = \"[0-9a-f]*\"$/$1 = \"$2\"/" "$versions"
}

published() {
    curl --fail --silent --show-error --location "$1" | cut -d ' ' -f 1
}

hashed() {
    curl --fail --silent --show-error --location "$1" | sha256sum | cut -d ' ' -f 1
}

# Records source archive $1, released at URL $3, if its project vouches for it: with an OpenPGP signature at its URL plus
# .asc or .sig by the key in signing-keys/$1.asc or, without a key there, a SHA-256 at its URL plus .sha256. $2 is the
# licence file in the archive, whose text the licences screen shows.
source_archive() {
    local name=$1 licence=$2 url=$3 key work sha256 entry
    key=$(dirname "$0")/signing-keys/$name.asc
    work=$(mktemp -d)
    curl --fail --silent --show-error --location --output "$work/archive" "$url"
    sha256=$(sha256sum < "$work/archive" | cut -d ' ' -f 1)
    if [[ -f $key ]]; then
        gpg --homedir "$work" --quiet --dearmor --output "$work/key.gpg" "$key"
        curl --fail --silent --location --output "$work/signature" "$url.asc" ||
            curl --fail --silent --show-error --location --output "$work/signature" "$url.sig"
        gpgv --homedir "$work" --keyring "$work/key.gpg" "$work/signature" "$work/archive"
    elif [[ $(published "$url.sha256") != "$sha256" ]]; then
        echo "$url does not have the SHA-256 its project publishes" >&2
        exit 1
    fi
    record "$name-sha256" "$sha256"

    mkdir "$work/source"
    tar --extract --file "$work/archive" --directory "$work/source" --strip-components 1
    entry=desktop/licences/libraries/libarchive-desktop-$name.json
    jq --arg version "$(value "$name")" '.artifactVersion = $version' "$entry" > "$work/entry"
    cp "$work/entry" "$entry"
    entry=desktop/licences/licenses/libarchive-desktop-$name.json
    jq --rawfile text "$work/source/$licence" '.content = $text' "$entry" > "$work/entry"
    cp "$work/entry" "$entry"
    rm -rf "$work"
}

# Records the archive of PDFium built for $1 and brings its licences up to date in the $2 app's licences screen, if one is
# given. The Rust library's notices, over 2 MB of HTML, stay a link.
pdfium_archive() {
    local platform=$1 app=${2:-} version release work entry file
    version=$(value pdfium)
    release=https://github.com/bblanchon/pdfium-binaries/releases/download/chromium%2F$version
    work=$(mktemp -d)
    curl --fail --silent --show-error --location --output "$work/archive.tgz" "$release/pdfium-$platform.tgz"
    curl --fail --silent --show-error --location --output "$work/attestation.json" "$release/pdfium-attestation.json"
    gh attestation verify "$work/archive.tgz" --bundle "$work/attestation.json" \
        --repo bblanchon/pdfium-binaries --source-ref refs/heads/master --deny-self-hosted-runners > /dev/null
    record "pdfium-$platform-sha256" "$(sha256sum < "$work/archive.tgz" | cut -d ' ' -f 1)"

    if [[ -n $app ]]; then
        mkdir "$work/pdfium"
        tar --extract --file "$work/archive.tgz" --directory "$work/pdfium"
        {
            cat "$work/pdfium/LICENSE"
            for file in "$work"/pdfium/licenses/*; do
                [[ $file != *.html ]] || continue
                printf '\n\n%s\n\n' "=== $(basename "${file%.*}") ==="
                cat "$file"
            done
            printf '\n\n%s\n\n%s\n' '=== rust-library ===' \
                'The Rust Standard Library is dual-licensed under Apache 2.0 and MIT terms: https://github.com/rust-lang/rust'
        } > "$work/licences.txt"
        entry=$app/licences/libraries/pdfium.json
        jq --arg version "$version" '.artifactVersion = $version' "$entry" > "$work/entry"
        cp "$work/entry" "$entry"
        entry=$app/licences/licenses/pdfium.json
        jq --rawfile text "$work/licences.txt" '.content = $text' "$entry" > "$work/entry"
        cp "$work/entry" "$entry"
    fi
    rm -rf "$work"
}

case ${1:-} in
jbr)
    version=$(value jbr)
    build=$(value jbr-build)
    downloads=https://cache-redirector.jetbrains.com/intellij-jbr
    for arch in x64 aarch64; do
        record "jbr-linux-$arch-sha512" "$(published "$downloads/jbr_jcef-$version-linux-$arch-$build.tar.gz.checksum")"
    done
    record jbr-sdk-linux-x64-sha512 "$(published "$downloads/jbrsdk_jcef-$version-linux-x64-$build.tar.gz.checksum")"
    ;;
sync-server-runtime)
    version=$(value sync-server-runtime)
    feature=${version%%.*}
    release=https://github.com/adoptium/temurin$feature-binaries/releases/download/jdk-${version/+/%2B}
    for arch in x64 aarch64; do
        record "sync-server-runtime-linux-$arch-sha256" \
            "$(published "$release/OpenJDK${feature}U-jre_${arch}_linux_hotspot_${version/+/_}.tar.gz.sha256.txt")"
    done
    ;;
appimagetool)
    release=https://github.com/AppImage/appimagetool/releases/download/$(value appimagetool)
    record appimagetool-sha256 "$(hashed "$release/appimagetool-x86_64.AppImage")"
    ;;
appimage-runtime)
    release=https://github.com/AppImage/type2-runtime/releases/download/$(value appimage-runtime)
    record appimage-runtime-sha256 "$(hashed "$release/runtime-x86_64")"
    ;;
ncnn)
    version=$(value ncnn)
    record ncnn-sha256 "$(hashed "https://github.com/Tencent/ncnn/releases/download/$version/ncnn-$version-full-source.zip")"
    ;;
pdfium)
    pdfium_archive android-arm
    pdfium_archive android-arm64 app
    pdfium_archive android-x64
    pdfium_archive linux-x64 desktop
    ;;
zig)
    version=$(value zig)
    record zig-linux-x64-sha256 "$(hashed "https://ziglang.org/download/$version/zig-x86_64-linux-$version.tar.xz")"
    ;;
libarchive)
    version=$(value libarchive)
    source_archive libarchive COPYING \
        "https://github.com/libarchive/libarchive/releases/download/v$version/libarchive-$version.tar.xz"
    ;;
zlib)
    version=$(value zlib)
    source_archive zlib LICENSE "https://github.com/madler/zlib/releases/download/v$version/zlib-$version.tar.xz"
    ;;
bzip2)
    source_archive bzip2 LICENSE "https://sourceware.org/pub/bzip2/bzip2-$(value bzip2).tar.gz"
    ;;
xz)
    version=$(value xz)
    source_archive xz COPYING.0BSD \
        "https://github.com/tukaani-project/xz/releases/download/v$version/xz-$version.tar.xz"
    ;;
zstd)
    version=$(value zstd)
    source_archive zstd LICENSE "https://github.com/facebook/zstd/releases/download/v$version/zstd-$version.tar.gz"
    ;;
lz4)
    version=$(value lz4)
    source_archive lz4 lib/LICENSE "https://github.com/lz4/lz4/releases/download/v$version/lz4-$version.tar.gz"
    ;;
*)
    sed -n 's/^#     //p' "$0" >&2
    exit 2
    ;;
esac
