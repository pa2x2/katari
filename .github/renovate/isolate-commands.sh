#!/usr/bin/env bash
# Run by .github/workflows/renovate.yml once the app's token exists and before Renovate starts. The postUpgradeTasks
# commands run code from the updates they follow, so renovate-task.sh starts each through sandbox.sh, as a user of its
# own in a systemd service that sees nothing of the runner's user, the app's key and token among them, and writes
# nothing Renovate or the actions run. Then the runner's user gives up root but for that launcher, so it can't be made
# to undo any of this.
set -euo pipefail

runner=$(id -un)
task=renovate-task
bin=/usr/libexec/$task

# Its home is in the service's own /tmp, which ends with it. Java reads the home from this entry, not from $HOME.
sudo useradd --system --user-group --home-dir /tmp/home "$task"
sudo install -D --mode=755 .github/renovate/renovate-task.sh "$bin/renovate-task"
sudo install --mode=755 .github/renovate/sandbox.sh "$bin/sandbox"
# The service's whole environment: neither sudo nor systemd-run passes on the caller's.
printf '%s\n' "PATH=$PATH" "JAVA_HOME=$JAVA_HOME" "ANDROID_HOME=$ANDROID_HOME" LANG=C.UTF-8 |
    sudo install --mode=644 /dev/stdin "$bin/environment"
sudo install --directory --owner="$runner" --group="$runner" "/var/lib/$task/input"
echo "$runner ALL=(root) NOPASSWD: $bin/sandbox" | sudo tee "/etc/sudoers.d/$task" > /dev/null
sudo visudo --check --quiet --file="/etc/sudoers.d/$task"
echo "$bin" >> "$GITHUB_PATH"

# Without sudo, but for the launcher, or Docker, and with the kernel keeping a process out of its ancestors' memory, the
# runner's user can't reach the app's key, which the runner holds for the whole job.
sudo systemctl stop docker.socket docker.service
sudo rm "/etc/sudoers.d/$runner"

if sudo --non-interactive true 2> /dev/null || docker info > /dev/null 2>&1; then exit 1; fi
(( $(< /proc/sys/kernel/yama/ptrace_scope) >= 1 ))
# Nor can it change what sudo still runs as root.
for path in "$bin/sandbox" "$bin/environment" "$bin" /usr/libexec /usr /; do
    if [[ -w $path ]]; then
        echo "::error::$runner can write $path"
        exit 1
    fi
done
sudo --non-interactive "$bin/sandbox" true
