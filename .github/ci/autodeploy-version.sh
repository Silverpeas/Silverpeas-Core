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

# Prints the build version of Silverpeas produced by the last successful build of the given
# AutoDeploy job of Jenkins (Silverpeas_Master_AutoDeploy for master, Silverpeas_Stable_AutoDeploy
# for the stable branch), read from the build report (build.yaml) the job archives. With a field,
# prints instead the version given by that field of the report: parent is the one of the parent
# POM (Silverpeas-Project), with which the BOMs of the dependencies are also published.
#
# Usage: autodeploy-version.sh <job> [<field>]
# JENKINS_URL is the URL of Jenkins (https://integration.silverpeas.org/jenkins).

set -euo pipefail

job=$1
field=${2:-version}
jenkins=${JENKINS_URL:-https://integration.silverpeas.org/jenkins}

version=$(curl -fsSL "$jenkins/job/$job/lastSuccessfulBuild/artifact/target/build.yaml" |
  sed -n "s/^$field:[[:space:]]*['\"]\{0,1\}\([^'\"[:space:]]*\).*$/\1/p")
if [[ -z $version ]]; then
  if [[ $field == version ]]; then
    echo "No build version in the report of $job" >&2
  else
    echo "No $field in the report of $job" >&2
  fi
  exit 1
fi
echo "$version"
