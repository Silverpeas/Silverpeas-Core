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
 * Tests of the fetching of the artifacts built for the pull request of the nearest upstream
 * project about the same development. The GitHub CLI is replaced by a stub.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { existsSync } = require('node:fs');
const { join, resolve } = require('node:path');
const { createGhStub } = require('./gh-stub.cjs');

const script = resolve(__dirname, 'fetch-upstream.sh');
let gh;
let directory;

function fetchUpstream(...repositories) {
  return gh.run(script, ['feature15535', 'pr-build.yml', directory, ...repositories]);
}

function fetchedRun() {
  const archive = join(directory, 'maven-artifacts.tar.gz');
  if (!existsSync(archive)) {
    return undefined;
  }
  return spawnSync('tar', ['-xzOf', archive, 'run'], { encoding: 'utf8' }).stdout.trim();
}

beforeEach(() => {
  gh = createGhStub();
  directory = join(gh.dir, 'upstream');
  gh.pullRequests('Silverpeas/Silverpeas-Core', [
    { number: 10, title: 'Feature #15535 Migrate the core', headRefOid: 'c10' },
    { number: 11, title: 'Bug #42 another development', headRefOid: 'c11' }
  ]);
  gh.pullRequests('Silverpeas/Silverpeas-Components', [
    { number: 20, title: 'Feature #15535 Migrate the components', headRefOid: 'p20' }
  ]);
  gh.pullRequests('Silverpeas/Silverpeas-Project', [
    { number: 30, title: 'Bug #42 another development', headRefOid: 'r30' }
  ]);
  gh.lastRun('c11', 111, 'completed', 'success');
  gh.lastRun('r30', 300, 'completed', 'success');
});

afterEach(() => gh.remove());

test('the artifacts of the successful build of the upstream pull request are fetched', () => {
  gh.lastRun('c10', 100, 'completed', 'success');
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(fetchedRun(), '100');
  assert.match(result.stdout, /Silverpeas\/Silverpeas-Core#10/);
});

test('only the artifacts of the nearest upstream project with such a pull request are fetched', () => {
  gh.lastRun('c10', 100, 'completed', 'success');
  gh.lastRun('p20', 200, 'completed', 'success');
  const result = fetchUpstream('Silverpeas/Silverpeas-Project', 'Silverpeas/Silverpeas-Components',
    'Silverpeas/Silverpeas-Core');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(fetchedRun(), '200');
  assert.deepEqual(gh.calls(/^run download/).length, 1);
});

test('nothing is fetched when no upstream project has a pull request about the same development', () => {
  const result = fetchUpstream('Silverpeas/Silverpeas-Project');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(fetchedRun(), undefined);
});

test('fetching fails while the build of the upstream pull request is running', () => {
  gh.lastRun('c10', 100, 'in_progress');
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /Silverpeas\/Silverpeas-Core#10 is being built.*rerun/);
  assert.equal(fetchedRun(), undefined);
});

test('fetching fails when the build of the upstream pull request has failed before publishing its artifacts', () => {
  gh.lastRun('c10', 100, 'completed', 'failure');
  gh.withoutArtifacts(100);
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /Silverpeas\/Silverpeas-Core#10 has failed before publishing/);
  assert.equal(fetchedRun(), undefined);
});

test('the artifacts of the upstream pull request are fetched when only its quality analysis has failed', () => {
  gh.lastRun('c10', 100, 'completed', 'failure');
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(fetchedRun(), '100');
  assert.match(result.stdout, /Silverpeas\/Silverpeas-Core#10 has failed after publishing/);
});

test('fetching fails when the upstream pull request is not built yet', () => {
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /Silverpeas\/Silverpeas-Core#10 is not built yet.*rerun/);
});

test('fetching fails when several upstream pull requests are about the same development', () => {
  gh.pullRequests('Silverpeas/Silverpeas-Core', [
    { number: 10, title: 'Feature #15535 Migrate the core', headRefOid: 'c10' },
    { number: 12, title: 'Feature #15535 Migrate the core again', headRefOid: 'c12' }
  ]);
  const result = fetchUpstream('Silverpeas/Silverpeas-Core');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /Several pull requests of Silverpeas\/Silverpeas-Core/);
});
