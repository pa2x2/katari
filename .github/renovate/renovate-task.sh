#!/usr/bin/env bash
# Runs one postUpgradeTasks command through sandbox.sh, which isolate-commands.sh installs with this script in
# /usr/libexec/renovate-task. The command runs code from the updates it follows, so it runs as the renovate-task user on
# a copy of Renovate's clone without .git, whose remote URL holds the app's token, and with none of Renovate's
# environment, whose GIT_CONFIG_* settings hold the token too. Of what it leaves, only regular files that git doesn't
# ignore and the given paths match come back, never git's own files, such as .gitignore. Renovate commits all of them
# and keeps them in its clone for the commands of the branch's later updates, so an update's code reaches no file but
# those its command names.
#
#     renovate-task <path>... -- <command> [<argument>...]
#
# Each path is a glob from the top of the repository, in git's pathspec syntax, such as tools/*/SHA256SUMS.
set -euo pipefail

returns=()
while (( $# )) && [[ $1 != -- ]]; do
    returns+=(":(glob)$1")
    shift
done
if (( ${#returns[@]} == 0 || $# < 2 )); then
    sed -n 's/^#     //p' "$0" >&2
    exit 2
fi
shift

work=/var/lib/renovate-task
# What the commands make and never commit, which never comes back.
generated=(
    --filter='- /.git/' --filter='- node_modules/' --filter='- build/' --filter='- .gradle/' --filter='- .kotlin/'
)

root=$(git rev-parse --show-toplevel)

rsync --recursive --links --perms --times --delete "${generated[@]}" "$root/" "$work/input/"

status=0
sudo --non-interactive /usr/libexec/renovate-task/sandbox "$@" || status=$?

returned=$(mktemp --directory)
trap 'rm -rf -- "$returned"' EXIT
# Symlinks arrive munged, pointing nowhere, so no path read from the folder below leads outside it. In a local copy
# the receiving side is rsync's remote one, so the option goes there.
rsync --recursive --links --remote-option=--munge-links --executability "${generated[@]}" \
    "$work/output/clone/" "$returned/"

# git decides what changed by the clone's own ignore and attribute rules, not the ones the command may have rewritten.
find "$returned" -type f \( -name .gitignore -o -name .gitattributes \) -delete
git -C "$root" ls-files -z -- ':(glob)**/.gitignore' ':(glob)**/.gitattributes' |
    rsync --from0 --files-from=- "$root/" "$returned/"

while IFS= read -r -d '' entry; do
    path=${entry:3}
    case ${path##*/} in
    .git*) continue ;;
    esac
    target=$root/$path
    # A tracked symlink may lead elsewhere; a file goes only where it stays inside the clone.
    [[ $(realpath --canonicalize-missing -- "$target") == "$root"/* ]] || continue
    if [[ -f $returned/$path && ! -L $returned/$path ]]; then
        mkdir -p -- "$(dirname -- "$target")"
        rm -f -- "$target"
        cp -- "$returned/$path" "$target"
        if [[ -x $returned/$path ]]; then chmod +x -- "$target"; fi
    elif [[ ! -e $returned/$path && ! -L $returned/$path && ! -L $target ]]; then
        rm -f -- "$target"
    fi
done < <(git -C "$returned" --no-optional-locks --git-dir="$root/.git" --work-tree="$returned" \
    status --porcelain=v1 -z --untracked-files=all --no-renames -- "${returns[@]}")

exit "$status"
