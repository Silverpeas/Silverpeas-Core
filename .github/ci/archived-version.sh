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

# Prints the version of the given artifact in an archive of Silverpeas artifacts published by the
# build of an upstream pull request (see pack-maven-artifacts.sh), nothing when the archive doesn't
# exist or doesn't contain that artifact. The version is the one of the POM of the artifact, as the
# path of an artifact can also be the one of a group (org/silverpeas/core is the path of the root
# POM org.silverpeas:core and of the group org.silverpeas.core).
#
# Usage: archived-version.sh <archive> <artifact path>
# The artifact path is the one of the artifact in a Maven repository, without the version
# (org/silverpeas/silverpeas-project for org.silverpeas:silverpeas-project).

set -euo pipefail

archive=$1
artifact=${2%/}
name=${artifact##*/}

[[ -f $archive ]] || exit 0
# the listing is fully read before matching it, as an early end of the reading would fail the pipe
listing=$(tar -tzf "$archive")
sed -n "s|^$artifact/\([^/]*\)/$name-\1\.pom$|\1|p" <<< "$listing" | sort -u | sed -n 1p
