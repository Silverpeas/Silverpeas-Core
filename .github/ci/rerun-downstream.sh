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

# Reruns the build of the open pull requests of the given dependent projects that are about the
# same development (same key in their title) as the pull request just built, so that they are
# built against its new artifacts. A build still running is cancelled before being rerun, as it
# may use older artifacts; a pull request not built yet is left as is, its own build being to come.
# Rerunning the last run keeps it attached to the pull request, even when it comes from a fork.
#
# Usage: rerun-downstream.sh <key> <workflow file> <owner/repository>...
# The GitHub CLI has to be authenticated (GH_TOKEN) with the actions:write permission on the given
# repositories. POLL_INTERVAL is the number of seconds between two checks of a cancelled run (10).

set -euo pipefail

key=$1
workflow=$2
shift 2
ci_dir=$(dirname "$(realpath "$0")")
poll_interval=${POLL_INTERVAL:-10}

wait_for_completion() {
  local repository=$1 run=$2
  for _ in $(seq 60); do
    [[ $(gh run view -R "$repository" "$run" --json status --jq .status) == completed ]] && return 0
    sleep "$poll_interval"
  done
  echo "The run $run of $repository is still not completed after its cancellation" >&2
  return 1
}

rerun_last_build() {
  local repository=$1 number=$2 commit=$3 run status
  read -r run status _ < <(gh run list -R "$repository" --workflow "$workflow" --commit "$commit" \
    --limit 1 --json databaseId,status,conclusion --jq '.[] | "\(.databaseId) \(.status) \(.conclusion)"') || true
  if [[ -z ${run:-} ]]; then
    echo "$repository#$number not built yet: its own build will get the new artifacts"
    return 0
  fi
  if [[ $status != completed ]]; then
    gh run cancel -R "$repository" "$run"
    wait_for_completion "$repository" "$run"
  fi
  gh run rerun -R "$repository" "$run"
  echo "Build of $repository#$number rerun (run $run)"
}

for repository in "$@"; do
  while read -r number commit; do
    # a project without any matching pull request yields a single empty line: skip it so that the
    # loop neither builds from it nor ends on its falsy test, which would fail the whole script
    [[ -z $number ]] && continue
    rerun_last_build "$repository" "$number" "$commit"
  done < <(gh pr list -R "$repository" --state open --limit 500 --json number,title,headRefOid |
    node "$ci_dir/pr-version.cjs" matching "$key")
done
