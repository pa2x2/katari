#!/usr/bin/env bash
# Moves the Gradle wrapper to the version Renovate has put in its distributionUrl: records the SHA-256 Gradle publishes
# beside the distribution, then runs the wrapper task, which brings gradlew and the wrapper jar along.
#
#     gradle-wrapper.sh <version>
set -euo pipefail

if (( $# != 1 )); then
    sed -n 's/^#     //p' "$0" >&2
    exit 2
fi
version=$1

sum=$(curl --fail --silent --show-error --location "https://services.gradle.org/distributions/gradle-$version-bin.zip.sha256")
if [[ ! $sum =~ ^[0-9a-f]{64}$ ]]; then
    echo "No checksum for Gradle $version" >&2
    exit 1
fi
# The wrapper checks the distribution it downloads to run the task against the sum already in the file.
sed -i "s/^distributionSha256Sum=.*/distributionSha256Sum=$sum/" gradle/wrapper/gradle-wrapper.properties
./gradlew --console=plain wrapper --gradle-version "$version" --gradle-distribution-sha256-sum "$sum"
