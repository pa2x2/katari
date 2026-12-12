#!/usr/bin/env bash
# Runs one postUpgradeTasks command as the renovate-task user that isolate-commands.sh creates; installed there as
# /opt/renovate-task/renovate-task. The command runs code from the updates it follows, so it works on a copy of
# Renovate's clone without .git, whose remote URL holds the app's token, and in an environment without the GIT_CONFIG_*
# settings Renovate passes it, which hold the token too. It starts with nothing an earlier command left, and leaves no
# process behind. Of what it leaves, only regular files that git doesn't ignore and the given paths match come back,
# never git's own files, such as .gitignore. Renovate commits all of them and keeps them in its clone for the commands
# of the branch's later updates, so an update's code reaches no file but those its command names.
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

user=renovate-task
home=/home/$user
staging=$home/clone
# What the commands make and never commit, which never comes back.
generated=(
    --filter='- /.git/' --filter='- node_modules/' --filter='- build/' --filter='- .gradle/' --filter='- .kotlin/'
)
# rsync starts its other side as `<rsh> <host> rsync --server …`; with the host env, that is `env rsync --server …` as
# the task's user.
task_rsh=(--rsh="sudo --non-interactive --user=$user --")

root=$(git rev-parse --show-toplevel)

as_task() {
    sudo --non-interactive --user="$user" -- "$@"
}

# Every process of the task's user, those whose parents have ended among them: one signal to all of them leaves none to
# start another. A process left running could change the copy after it has come back, or what the next command makes.
# kill -1 succeeds whenever any other process exists, so pgrep tells when none of the user's is left.
end_task_processes() {
    # shellcheck disable=SC2016 # expanded by the task's shell
    as_task bash -c '
        for _ in {1..50}; do
            kill -KILL -1 2> /dev/null
            pgrep --uid "$UID" --ignore-ancestors > /dev/null && { sleep 0.1; continue; }
            if (( $? == 1 )); then exit 0; fi
            exit 2
        done
        exit 1
    '
}

end_task_processes
# Besides its home, the user can write only in the shared temporary folders isolate-commands.sh lists.
mapfile -t shared < /opt/renovate-task/shared
# shellcheck disable=SC2016 # expanded by the task's shell
as_task bash -c '
    set -euo pipefail
    find "$@" -mindepth 1 -maxdepth 1 -user "$(id -un)" -print0 |
        while IFS= read -r -d "" entry; do
            if [[ ! -L $entry ]]; then chmod --recursive u+rwx -- "$entry"; fi
            rm -rf -- "$entry"
        done
' bash "$home" "${shared[@]}"

rsync --recursive --links --perms --times "${generated[@]}" "${task_rsh[@]}" "$root/" "env:$staging/"

status=0
as_task env --ignore-environment HOME="$home" PATH="$PATH" LANG=C.UTF-8 \
    JAVA_HOME="${JAVA_HOME:-}" ANDROID_HOME="${ANDROID_HOME:-}" \
    bash -c 'cd -- "$1" && shift && exec "$@"' bash "$staging" "$@" || status=$?

end_task_processes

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
done < <(git -C "$returned" --no-optional-locks --git-dir="$root/.git" --work-tree="$returned" \
    status --porcelain=v1 -z --untracked-files=all --no-renames -- "${returns[@]}")

exit "$status"
