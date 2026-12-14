#!/usr/bin/env bash
# Records the checksums gradle/katari.versions.toml pins beside a download, after Renovate has moved the download's
# version: the sums JetBrains and Adoptium publish beside their archives, and for the other downloads the SHA-256 of the
# files themselves.
#
#     pin-checksums.sh jbr | sync-server-runtime | appimagetool | appimage-runtime | ncnn | zig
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
zig)
    version=$(value zig)
    record zig-linux-x64-sha256 "$(hashed "https://ziglang.org/download/$version/zig-x86_64-linux-$version.tar.xz")"
    ;;
*)
    sed -n 's/^#     //p' "$0" >&2
    exit 2
    ;;
esac
