#!/usr/bin/env bash
# Pins every download of workspace.sh whose SHA-256 there no longer matches it, as after Renovate moves a version and
# URL and leaves the old checksum: it downloads the file, checks it against what its project publishes, and records its
# SHA-256 in workspace.sh. A download that fails its check stops it, and nothing of that download is recorded.
#
# Zig's must carry a minisign signature by ZIG_MINISIGN_KEY for its own file name. A source with a key in
# signing-keys/ must carry an OpenPGP signature by that key; one without, a SHA-256 its project publishes beside it.
# A project's new signing key goes into signing-keys/ by hand, after checking it is theirs.
#
# Requires curl, gpg (gpgv) and minisign.
set -euo pipefail

. "$(dirname "$0")/workspace.sh"

checks=$(mktemp -d)
trap 'rm -rf "$checks"' EXIT

# Prints the SHA-256 of file $1.
sha256() {
    sha256sum < "$1" | cut -d' ' -f1
}

# Downloads the first of the URLs after $1 that exists to $1, and fails if none does.
download_any() {
    local target=$1 url
    shift
    for url in "$@"; do
        if curl -sSfL -o "$target" "$url" 2> /dev/null; then
            return
        fi
    done
    echo "none of $* exists" >&2
    return 1
}

# Checks the download $2 of source $1 from URL $3 against what its project publishes.
check_source() {
    local name=$1 file=$2 url=$3 key=$here/signing-keys/$1.asc
    if [ -f "$key" ]; then
        gpg --dearmor < "$key" > "$checks/$name.gpg"
        download_any "$checks/$name.sig" "$url.asc" "$url.sig"
        gpgv --homedir "$checks" --keyring "$checks/$name.gpg" "$checks/$name.sig" "$file"
    else
        download_any "$checks/$name.sha256" "$url.sha256"
        if [ "$(cut -d' ' -f1 < "$checks/$name.sha256")" != "$(sha256 "$file")" ]; then
            echo "$url does not have the SHA-256 its project publishes at $url.sha256" >&2
            return 1
        fi
    fi
}

zig=$downloads/${ZIG_URL##*/}
download "$ZIG_URL" "$zig"
actual=$(sha256 "$zig")
if [ "$actual" != "$ZIG_SHA256" ]; then
    curl -sSfL -o "$checks/zig.minisig" "$ZIG_URL.minisig"
    # The trusted comment names the signed file, so another signed Zig download cannot stand in for this one.
    verified=$(minisign -Vm "$zig" -x "$checks/zig.minisig" -P "$ZIG_MINISIGN_KEY")
    if ! grep -qF "$(printf 'file:%s\t' "${ZIG_URL##*/}")" <<< "$verified"$'\t'; then
        echo "the signature of $ZIG_URL is for another file: $verified" >&2
        exit 1
    fi
    sed -i "s/^ZIG_SHA256=$ZIG_SHA256\$/ZIG_SHA256=$actual/" "$here/workspace.sh"
    echo "pinned zig $ZIG_VERSION: $actual"
fi

for entry in "${SOURCES[@]}"; do
    read -r -a fields <<< "$entry"
    name=${fields[0]} version=${fields[1]} url=${fields[2]} pinned=${fields[3]}
    archive=$downloads/${url##*/}
    download "$url" "$archive"
    actual=$(sha256 "$archive")
    if [ "$actual" != "$pinned" ]; then
        check_source "$name" "$archive" "$url"
        sed -i "/\"$name $version /s/ $pinned\"/ $actual\"/" "$here/workspace.sh"
        echo "pinned $name $version: $actual"
    fi
done
