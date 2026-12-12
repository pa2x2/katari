#!/usr/bin/env bash
# Run by .github/workflows/renovate.yml once the app's token exists and before Renovate starts. The postUpgradeTasks
# commands run code from the updates they follow, so they run as a user of their own (renovate-task.sh), which can't
# read the runner user's files or processes, the app's key and token among them, nor write anything Renovate or the
# actions run. Then the runner's user gives up root, so it can't be made to undo any of this.
set -euo pipefail

runner=$(id -un)
task=renovate-task

sudo useradd --create-home --user-group "$task"
echo "$runner ALL=($task) NOPASSWD: ALL" | sudo tee "/etc/sudoers.d/$task" > /dev/null
sudo visudo --check --quiet --file="/etc/sudoers.d/$task"
# renovate-task.sh ends the user's processes after each command; a job left with cron or at would start after that.
echo "$task" | sudo tee --append /etc/cron.deny /etc/at.deny > /dev/null
sudo install -D --owner=root --group=root --mode=755 .github/renovate/renovate-task.sh /opt/renovate-task/renovate-task
echo /opt/renovate-task >> "$GITHUB_PATH"

# Renovate's clone, with the token in its remote URL, is under the home (RENOVATE_BASE_DIR), and so are the runner's
# work folders. Command lines show the token while Renovate's git commands run; hidepid hides other users' processes.
chmod 700 "$HOME"
sudo mount -o remount,hidepid=invisible /proc

# The runner image leaves much writable by every user, ACLs included: the tool cache that Node and the JDK are in, the
# Android SDK, /usr/local/bin and other folders on PATH. Renovate runs from there, and so do the actions' post steps,
# one of which is handed a token that saves caches main's runs restore. Only the shared temporary folders stay open,
# whose sticky bit keeps each user to its own files; renovate-task.sh clears the task's files from them.
shared=(/tmp /var/tmp /dev/shm)
printf '%s\n' "${shared[@]}" | sudo tee /opt/renovate-task/shared > /dev/null
not_shared=()
for dir in "${shared[@]}"; do not_shared+=(! -path "$dir"); done
task_writes() {
    sudo --non-interactive --user="$task" find / \( -path /proc -o -path /sys \) -prune \
        -o \( -type f -o -type d \) -writable ! -user "$task" "${not_shared[@]}" -print0 2> /dev/null || true
}
task_writes | sudo xargs --null --no-run-if-empty sh -c 'chmod o-w -- "$@" && setfacl --remove-all -- "$@"' sh
writable=$(task_writes | tr '\0' '\n')
if [[ -n $writable ]]; then echo "::error::$task can write what isn't its own: $writable"; exit 1; fi
# Nor what is made later: a folder's default ACL, such as /opt's, makes each new file in it writable by every user.
unchangeable=(-path /proc -o -path /sys)
while IFS= read -r mount; do
    unchangeable+=(-o -path "$mount")
done < <(findmnt --list --noheadings --output TARGET --options ro)
sudo find / \( "${unchangeable[@]}" \) -prune -o -type d -exec setfacl --remove-default -- {} +

# Without sudo or Docker, and with the kernel keeping a process out of its ancestors' memory, the runner's user can't
# reach the app's key, which the runner holds for the whole job.
sudo systemctl stop docker.socket docker.service
sudo rm "/etc/sudoers.d/$runner"

if sudo --non-interactive true 2> /dev/null || docker info > /dev/null 2>&1; then exit 1; fi
(( $(< /proc/sys/kernel/yama/ptrace_scope) >= 1 ))
sudo --non-interactive --user="$task" true
