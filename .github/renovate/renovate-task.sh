#!/usr/bin/env bash
# Runs one postUpgradeTasks command as the renovate-task user that isolate-commands.sh creates; installed there as
# /opt/renovate-task/renovate-task. The command runs code from the updates it follows, so it works on a copy of Renovate's
# clone without .git, whose remote URL holds the app's token, and in an environment without the GIT_CONFIG_* settings
# Renovate passes it, which hold the token too. Its processes end with it. Of what it leaves, only regular files that
# git doesn't ignore come back, and never git's own files, such as .gitignore.
#
#     renovate-task <command> [<argument>...]
set -euo pipefail

if (( $# == 0 )); then
    sed -n 's/^#     //p' "$0" >&2
    exit 2
fi

user=renovate-task
staging=/home/$user/clone
# What the commands make and never commit. It stays on the task's side between commands and is never sent back.
generated=(--filter='- /.git/' --filter='- node_modules/' --filter='- build/' --filter='- .gradle/' --filter='- .kotlin/')
# rsync starts its other side as `<rsh> <host> rsync --server …`; with the host env, that is `env rsync --server …` as the
# task's user.
task_rsh=(--rsh="sudo --non-interactive --user=$user --")

root=$(git rev-parse --show-toplevel)
prefix=$(git rev-parse --show-prefix)

as_task() {
    sudo --non-interactive --user="$user" -- "$@"
}

rsync --recursive --links --perms --times --delete "${generated[@]}" "${task_rsh[@]}" "$root/" "env:$staging/"

status=0
as_task env --ignore-environment HOME="/home/$user" PATH="$PATH" LANG=C.UTF-8 \
    JAVA_HOME="${JAVA_HOME:-}" ANDROID_HOME="${ANDROID_HOME:-}" \
    bash -c 'cd -- "$1" && shift && exec "$@"' bash "$staging/$prefix" "$@" || status=$?

# A process left running would see the token in the command lines of Renovate's next git commands, were /proc not
# hiding them, and could change the copy after it has come back.
as_task pkill --signal KILL --uid "$user" || true

returned=$(mktemp --directory)
trap 'rm -rf -- "$returned"' EXIT
# Symlinks arrive munged, pointing nowhere, so nothing written into the folder lands outside it.
rsync --recursive --links --munge-links --executability "${generated[@]}" "${task_rsh[@]}" "env:$staging/" "$returned/"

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
done < <(git --no-optional-locks --git-dir="$root/.git" --work-tree="$returned" \
    status --porcelain=v1 -z --untracked-files=all --no-renames)

exit "$status"
