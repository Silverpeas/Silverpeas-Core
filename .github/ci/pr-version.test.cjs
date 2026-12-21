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
 * Tests of the computation, from the title of a pull request, of the key shared by the pull
 * requests of the different Silverpeas projects about the same development, and of the version
 * of the Maven artifacts built for them.
 * @author mmoquillon
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { resolve } = require('node:path');
const { keyOf, versionOf, matchingPullRequests } = require('./pr-version.cjs');

const cli = resolve(__dirname, 'pr-version.cjs');

test('the key of a title starting with a Redmine ticket is the lower-cased ticket', () => {
  assert.equal(keyOf('Feature #15535 Migrate to jQuery 3.7.1'), 'feature15535');
  assert.equal(keyOf('Bug #15549: fix the export'), 'bug15549');
  assert.equal(keyOf('Support #42 help'), 'support42');
});

test('the hash sign of the ticket is optional', () => {
  assert.equal(keyOf('Bug 15549 fix the export'), 'bug15549');
  assert.equal(keyOf('Feature 15535'), 'feature15535');
});

test('the key of a title starting with a label is the sanitized label', () => {
  assert.equal(keyOf('[Jakarta EE 11] upgrade'), 'jakarta-ee-11');
  assert.equal(keyOf('[ci/github: PR build!] move the builds'), 'cigithub-pr-build');
  assert.equal(keyOf('[ me@home ] something'), 'me-home');
});

test('a title starting neither with a ticket nor with a label has no key', () => {
  assert.equal(keyOf('Take into account SonarQube analysis feedback'), '');
  assert.equal(keyOf('Fix bug #15549'), '');
  assert.equal(keyOf(''), '');
  assert.equal(keyOf(undefined), '');
});

test('the version of the artifacts is the next release suffixed with the key', () => {
  assert.equal(versionOf('6.5', 'Feature #15535 Migrate to jQuery'), '6.5-feature15535');
  assert.equal(versionOf('6.5', '[Jakarta EE 11] upgrade'), '6.5-jakarta-ee-11');
});

test('there is no version of the artifacts without key', () => {
  assert.equal(versionOf('6.5', 'Update the parent POM'), '');
});

test('only the pull requests with the same key match', () => {
  const pullRequests = [
    { number: 1, title: 'Feature #15535 Migrate the components to jQuery', headRefOid: 'a1' },
    { number: 2, title: 'Feature #155351 another feature', headRefOid: 'b2' },
    { number: 3, title: 'Feature 15535 the looks', headRefOid: 'c3' },
    { number: 4, title: 'Bug #15535 not the same ticket', headRefOid: 'd4' }
  ];
  assert.deepEqual(matchingPullRequests(pullRequests, 'feature15535').map(pr => pr.number), [1, 3]);
});

test('no pull request matches an empty key', () => {
  const pullRequests = [{ number: 1, title: 'Some change without ticket', headRefOid: 'a1' }];
  assert.deepEqual(matchingPullRequests(pullRequests, ''), []);
});

test('the command line prints the version of the artifacts', () => {
  const result = spawnSync('node', [cli, 'version', '6.5', 'Bug #15549 fix'], { encoding: 'utf8' });
  assert.equal(result.status, 0);
  assert.equal(result.stdout, '6.5-bug15549\n');
});

test('the command line prints the key of a title', () => {
  const result = spawnSync('node', [cli, 'key', '[Jakarta EE 11] upgrade'], { encoding: 'utf8' });
  assert.equal(result.status, 0);
  assert.equal(result.stdout, 'jakarta-ee-11\n');
});

test('the command line prints the number and the head commit of the matching pull requests', () => {
  const pullRequests = JSON.stringify([
    { number: 12, title: 'Feature #15535 Migrate', headRefOid: 'abc' },
    { number: 13, title: 'Bug #1 other', headRefOid: 'def' }
  ]);
  const result = spawnSync('node', [cli, 'matching', 'feature15535'],
    { input: pullRequests, encoding: 'utf8' });
  assert.equal(result.status, 0);
  assert.equal(result.stdout, '12 abc\n');
});

test('the command line fails on an unknown command', () => {
  const result = spawnSync('node', [cli, 'unknown'], { encoding: 'utf8' });
  assert.notEqual(result.status, 0);
});
