#!/usr/bin/env bash
# The one command the runner's user may still run as root once isolate-commands.sh is done, installed there as
# /usr/libexec/renovate-task/sandbox. It runs a postUpgradeTasks command as the renovate-task user in a systemd service
# of its own, on a fresh copy of what renovate-task.sh put in /var/lib/renovate-task/input. The service can write only
# that copy, its own /tmp, which holds its home, and its own /dev/shm. It can't see /home, the system's /tmp, where
# Renovate keeps its clone with the app's token, or another user's processes. Every process it starts ends with it, and
# so do its /tmp and /dev/shm, so a command starts with nothing an earlier one left.
#
#     sandbox <command> [<argument>...]
set -euo pipefail

task=renovate-task
work=/var/lib/$task

rm -rf -- "$work/output"
install --directory --owner="$task" --group="$task" "$work/output"

# With the spool read-only and NoNewPrivileges on, cron and at take no job that would outlive the service.
exec systemd-run --quiet --wait --pipe --collect --service-type=exec --uid="$task" --gid="$task" \
    --property=EnvironmentFile="/usr/libexec/$task/environment" \
    --property=ProtectSystem=strict --property=ReadWritePaths="$work/output" --property=ProtectHome=yes \
    --property=PrivateTmp=yes --property=TemporaryFileSystem=/dev/shm:mode=1777 --property=ProtectProc=invisible \
    --property=NoNewPrivileges=yes --property=KillSignal=SIGKILL \
    -- /usr/bin/bash -c '
        set -euo pipefail
        mkdir -- "$HOME"
        cp --recursive --no-dereference --preserve=mode,timestamps -- "$1/input/." "$1/output/clone"
        cd -- "$1/output/clone"
        shift
        exec "$@"
    ' bash "$work" "$@"
