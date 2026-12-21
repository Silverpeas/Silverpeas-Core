#!/usr/bin/env bash
#
# Copyright (C) 2000 - 2026 Silverpeas
#
# This program is free software: you can redistribute it and/or modify
# it under the terms of the GNU Affero General Public License as
# published by the Free Software Foundation, either version 3 of the
# License, or (at your option) any later version.
#
# As a special exception to the terms and conditions of version 3.0 of
# the GPL, you may redistribute this Program in connection with Free/Libre
# Open Source Software ("FLOSS") applications as described in Silverpeas's
# FLOSS exception.  You should have received a copy of the text describing
# the FLOSS exception, and it is also available here:
# "https://www.silverpeas.org/legal/floss_exception.html"
#
# This program is distributed in the hope that it will be useful,
# but WITHOUT ANY WARRANTY; without even the implied warranty of
# MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
# GNU Affero General Public License for more details.
#
# You should have received a copy of the GNU Affero General Public License
# along with this program.  If not, see <https://www.gnu.org/licenses/>.
#

# Fetches into the given directory the archive maven-artifacts.tar.gz of the Silverpeas artifacts
# built for the open pull request of the nearest upstream project about the same development (same
# key in its title). As each project republishes the artifacts got from its own upstream project,
# this archive is enough. Nothing is fetched when no upstream project has such a pull request.
#
# Fails when the build of that upstream pull request is running, has failed before publishing its
# artifacts or hasn't been done yet: the upstream build reruns this one once it has published them.
# The artifacts of an upstream build that has failed after publishing them (on its quality
# analysis) are fetched.
#
# Usage: fetch-upstream.sh <key> <workflow file> <directory> <owner/repository>...
# The repositories are given from the nearest upstream project to the farthest one. The GitHub CLI
# has to be authenticated (GH_TOKEN) with the actions:read permission on these repositories.

set -euo pipefail

key=$1
workflow=$2
directory=$3
shift 3
ci_dir=$(dirname "$(realpath "$0")")

fail() {
  echo "$1" >&2
  exit 1
}

for repository in "$@"; do
  mapfile -t pull_requests < <(gh pr list -R "$repository" --state open --limit 500 \
    --json number,title,headRefOid | node "$ci_dir/pr-version.cjs" matching "$key" | sed '/^$/d')
  (( ${#pull_requests[@]} == 0 )) && continue
  (( ${#pull_requests[@]} > 1 )) &&
    fail "Several pull requests of $repository are about $key: ${pull_requests[*]}"

  read -r number commit <<< "${pull_requests[0]}"
  read -r run status conclusion < <(gh run list -R "$repository" --workflow "$workflow" \
    --commit "$commit" --limit 1 --json databaseId,status,conclusion \
    --jq '.[] | "\(.databaseId) \(.status) \(.conclusion)"') || true
  [[ -z ${run:-} ]] &&
    fail "$repository#$number is not built yet: this build will be rerun once it is built"
  [[ $status != completed ]] &&
    fail "$repository#$number is being built (run $run): this build will be rerun at its end"

  # a failed build may have published its artifacts before failing (on its quality analysis):
  # they are then good enough to build the dependent projects
  gh run download -R "$repository" "$run" -n maven-artifacts -D "$directory" ||
    fail "The build of $repository#$number has failed before publishing its artifacts (run $run): fix it first"
  echo "Artifacts of $repository#$number fetched from the run $run"
  [[ $conclusion != success ]] &&
    echo "::warning::The build of $repository#$number has failed after publishing its artifacts (run $run)"
  exit 0
done
echo "No upstream pull request about $key"
