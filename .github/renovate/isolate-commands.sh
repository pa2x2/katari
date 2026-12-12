#!/usr/bin/env bash
# Run by .github/workflows/renovate.yml once the app's token exists and before Renovate starts. The postUpgradeTasks
# commands run code from the updates they follow, so they run as a user of their own (renovate-task.sh), which can't
# read the runner user's files or processes, the app's key and token among them, or the actions later steps run.
# Then the runner's user gives up root, so it can't be made to undo any of this.
set -euo pipefail

runner=$(id -un)
task=renovate-task

sudo useradd --create-home --user-group "$task"
echo "$runner ALL=($task) NOPASSWD: ALL" | sudo tee "/etc/sudoers.d/$task" > /dev/null
sudo visudo --check --quiet --file="/etc/sudoers.d/$task"
# In a folder of its own: the runner image leaves /usr/local/bin writable by every user.
sudo install -D --owner=root --group=root --mode=755 .github/renovate/renovate-task.sh /opt/renovate-task/renovate-task

# Renovate's clone, with the token in its remote URL, is under the home (RENOVATE_BASE_DIR), and so are the runner's
# work folders. Command lines show the token while Renovate's git commands run; hidepid hides other users' processes.
chmod 700 "$HOME"
sudo mount -o remount,hidepid=invisible /proc

# Renovate goes on running git, npm and Node from its PATH, and the commands get the same one: Node's folder, the
# wrapper's and the system's. The runner image leaves much on its PATH writable by every user, ACLs included: the
# tool cache Node is in, /usr/local/bin, tools in /usr/bin link into such folders.
node_root=$(dirname "$(dirname "$(readlink -f "$(command -v node)")")")
renovate_path=$node_root/bin:/opt/renovate-task:/usr/bin:/bin
sudo chmod --recursive o-w "$node_root"
sudo setfacl --recursive --remove-all "$node_root"

# Prints what the commands' user can write of what Renovate may run: each file its PATH holds, where the links lead, and
# every folder above, since whoever can write a folder can swap what is in it; and all of Node's files.
writable_by_task() {
    # shellcheck disable=SC2016 # expanded by the task's shell
    sudo --non-interactive --user="$task" bash -c '
        IFS=: read -ra searched <<< "$1"
        for dir in "${searched[@]}"; do
            for entry in "$dir" "$dir"/*; do
                path=$(readlink -f -- "$entry") || continue
                while true; do
                    if [[ -w $path ]]; then echo "$path"; fi
                    if [[ $path == / ]]; then break; fi
                    path=${path%/*}
                    path=${path:-/}
                done
            done
        done
        find "$2" -writable 2> /dev/null
    ' bash "$renovate_path" "$node_root" | sort -u
}
writable_by_task | while IFS= read -r path; do
    sudo chmod o-w -- "$path"
    sudo setfacl --remove-all -- "$path"
done
writable=$(writable_by_task)
if [[ -n $writable ]]; then
    echo "::error::$task can write what Renovate may run: $writable"
    exit 1
fi
echo "path=$renovate_path" >> "$GITHUB_OUTPUT"

# Without sudo or Docker, and with the kernel keeping a process out of its ancestors' memory, the runner's user can't
# reach the app's key, which the runner holds for the whole job.
sudo systemctl stop docker.socket docker.service
sudo rm "/etc/sudoers.d/$runner"

if sudo --non-interactive true 2> /dev/null || docker info > /dev/null 2>&1; then exit 1; fi
(( $(< /proc/sys/kernel/yama/ptrace_scope) >= 1 ))
sudo --non-interactive --user="$task" true
