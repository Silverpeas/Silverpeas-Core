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
 * Tests of the rerun of the builds of the pull requests of the dependent projects about the same
 * development, once the pull request of an upstream project has been built. The GitHub CLI is
 * replaced by a stub.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { resolve } = require('node:path');
const { createGhStub } = require('./gh-stub.cjs');

const script = resolve(__dirname, 'rerun-downstream.sh');
let gh;

function rerunDownstream(...repositories) {
  return gh.run(script, ['feature15535', 'pr-build.yml', ...repositories]);
}

function actionsOnRuns() {
  return gh.calls(/^run (cancel|rerun)/);
}

beforeEach(() => {
  gh = createGhStub();
  gh.pullRequests('Silverpeas/Silverpeas-Components', [
    { number: 10, title: 'Feature #15535 Migrate the components', headRefOid: 'c10' },
    { number: 11, title: 'Bug #42 another development', headRefOid: 'c11' }
  ]);
  gh.pullRequests('Silverpeas/Silverpeas-Looks', [
    { number: 20, title: 'Feature #15535 Migrate the looks', headRefOid: 'l20' }
  ]);
  gh.lastRun('c11', 111, 'completed', 'success');
});

afterEach(() => gh.remove());

test('the completed build of the pull request about the same development is rerun', () => {
  gh.lastRun('c10', 100, 'completed', 'success');
  const result = rerunDownstream('Silverpeas/Silverpeas-Components');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), ['run rerun -R Silverpeas/Silverpeas-Components 100']);
});

test('the running build of the pull request about the same development is cancelled then rerun', () => {
  gh.lastRun('c10', 100, 'in_progress');
  const result = rerunDownstream('Silverpeas/Silverpeas-Components');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), [
    'run cancel -R Silverpeas/Silverpeas-Components 100',
    'run rerun -R Silverpeas/Silverpeas-Components 100'
  ]);
});

test('a pull request about the same development but not built yet is left as is', () => {
  const result = rerunDownstream('Silverpeas/Silverpeas-Components');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), []);
});

test('the builds of the pull requests about the same development are rerun in every given project', () => {
  gh.lastRun('c10', 100, 'completed', 'success');
  gh.lastRun('l20', 200, 'completed', 'success');
  const result = rerunDownstream('Silverpeas/Silverpeas-Components', 'Silverpeas/Silverpeas-Looks');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), [
    'run rerun -R Silverpeas/Silverpeas-Components 100',
    'run rerun -R Silverpeas/Silverpeas-Looks 200'
  ]);
});

test('a project without any pull request about the same development reruns nothing and succeeds', () => {
  gh.pullRequests('Silverpeas/Silverpeas-Components', [
    { number: 11, title: 'Bug #42 another development', headRefOid: 'c11' }
  ]);
  const result = rerunDownstream('Silverpeas/Silverpeas-Components');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), []);
});

test('no pull request about the same development in any project reruns nothing and succeeds', () => {
  gh.pullRequests('Silverpeas/Silverpeas-Components', [
    { number: 11, title: 'Bug #42 another development', headRefOid: 'c11' }
  ]);
  gh.pullRequests('Silverpeas/Silverpeas-Looks', [
    { number: 21, title: 'Support #7 yet another development', headRefOid: 'l21' }
  ]);
  const result = rerunDownstream('Silverpeas/Silverpeas-Components', 'Silverpeas/Silverpeas-Looks');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), []);
});
