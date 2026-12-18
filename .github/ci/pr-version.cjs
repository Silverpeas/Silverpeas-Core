/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

/*
 * Computes, from the title of a pull request, the key shared by the pull requests of the
 * different Silverpeas projects about the same development (the Redmine ticket or the label
 * starting the title), and the version of the Maven artifacts built for them. The rules are the
 * ones of the Jenkins pipelines: "Feature #15535 ..." gives the key feature15535 and, with the
 * next release 6.5, the version 6.5-feature15535.
 *
 * Usage:
 *   node pr-version.cjs key <title>                    prints the key of the title
 *   node pr-version.cjs version <next release> <title> prints the version of the artifacts
 *   node pr-version.cjs matching <key>                 reads on the standard input the pull
 *     requests as listed by `gh pr list --json number,title,headRefOid` and prints the number and
 *     the head commit of those with the given key, one per line
 * An empty line is printed when the title has no key.
 * @author mmoquillon
 */
const TICKET = /^(Bug #?\d+|Feature #?\d+|Support #?\d+)/;
const LABEL = /^\[([^[\]]+)]/;
const FORBIDDEN_IN_LABEL = /[/><|:&?!;,*%$=}{#~'"\\°)([\]]/g;

function keyOf(title) {
  const ticket = TICKET.exec(title ?? '');
  if (ticket) {
    return ticket[1].toLowerCase().replace(/ #?/g, '');
  }
  const label = LABEL.exec(title ?? '');
  if (label) {
    return label[1].toLowerCase().replace(FORBIDDEN_IN_LABEL, '').trim().replace(/[ @]/g, '-');
  }
  return '';
}

function versionOf(nextRelease, title) {
  const key = keyOf(title);
  return key ? `${nextRelease}-${key}` : '';
}

function matchingPullRequests(pullRequests, key) {
  return key ? pullRequests.filter(pr => keyOf(pr.title) === key) : [];
}

function readStandardInput() {
  return require('node:fs').readFileSync(0, 'utf8');
}

function main([command, ...args]) {
  switch (command) {
    case 'key':
      return keyOf(args[0]);
    case 'version':
      return versionOf(args[0], args[1]);
    case 'matching':
      return matchingPullRequests(JSON.parse(readStandardInput()), args[0])
        .map(pr => `${pr.number} ${pr.headRefOid}`)
        .join('\n');
    default:
      throw new Error(`Unknown command: ${command}`);
  }
}

if (require.main === module) {
  try {
    console.log(main(process.argv.slice(2)));
  } catch (error) {
    console.error(error.message);
    process.exit(1);
  }
}

module.exports = { keyOf, versionOf, matchingPullRequests };
