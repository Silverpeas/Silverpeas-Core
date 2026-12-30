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

# Packs into an archive the Silverpeas artifacts of the given versions found in the local Maven
# repository, so that the builds of the pull requests of the dependent projects can install them
# in their own local repository. The archive keeps the layout of the repository; the sources and
# javadoc jars are left out. The artifacts got from the upstream projects for the same pull request
# share the version and are packed too, so a project needs only the archive of its nearest
# upstream project. The other versions are the ones of the upstream artifacts that don't share the
# version of the project (the parent POM, Silverpeas-Project, isn't versioned as Silverpeas).
#
# Usage: pack-maven-artifacts.sh <version> <archive> [<other version>...]
# The local repository is $MAVEN_LOCAL_REPOSITORY, by default $HOME/.m2/repository.

set -euo pipefail

version=$1
archive=$(realpath -m "$2")
shift 2
repository=${MAVEN_LOCAL_REPOSITORY:-$HOME/.m2/repository}

cd "$repository"
names=(-name "$version")
for other_version in "$@"; do
  names+=(-o -name "$other_version")
done
mapfile -t directories < <(find org/silverpeas -type d \( "${names[@]}" \) -prune 2>/dev/null | sort)
if (( ${#directories[@]} == 0 )); then
  echo "No Silverpeas artifact of version $version in $repository" >&2
  exit 1
fi
tar -czf "$archive" --exclude='*-sources.jar' --exclude='*-javadoc.jar' "${directories[@]}"
echo "${#directories[@]} Silverpeas artifacts of version $version${*:+ $*} packed into $archive"
