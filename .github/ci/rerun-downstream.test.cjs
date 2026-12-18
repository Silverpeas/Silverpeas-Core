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
 * replaced by a stub answering from files and logging the commands it gets.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { mkdtempSync, writeFileSync, readFileSync, existsSync, chmodSync, rmSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join, resolve } = require('node:path');

const script = resolve(__dirname, 'rerun-downstream.sh');
let stubDir;

const GH_STUB = `#!/usr/bin/env bash
echo "$*" >> "$STUB_DIR/calls.log"
repository=$4
case "$1 $2" in
  'pr list') cat "$STUB_DIR/pr-list-\${repository//\\//_}.json" ;;
  'run list')
    for (( i = 1; i <= $#; i++ )); do
      if [[ \${!i} == --commit ]]; then j=$((i + 1)); commit=\${!j}; fi
    done
    [[ -f "$STUB_DIR/run-\${commit}.txt" ]] && cat "$STUB_DIR/run-\${commit}.txt"
    ;;
  'run view') echo completed ;;
esac
exit 0
`;

function pullRequests(repository, list) {
  writeFileSync(join(stubDir, `pr-list-${repository.replace('/', '_')}.json`), JSON.stringify(list));
}

function lastRun(commit, id, status) {
  writeFileSync(join(stubDir, `run-${commit}.txt`), `${id} ${status}\n`);
}

function rerunDownstream(...repositories) {
  return spawnSync('bash', [script, 'feature15535', 'pr-build.yml', ...repositories], {
    encoding: 'utf8',
    env: { ...process.env, PATH: `${stubDir}:${process.env.PATH}`, STUB_DIR: stubDir, POLL_INTERVAL: '0' }
  });
}

function actionsOnRuns() {
  const log = join(stubDir, 'calls.log');
  return existsSync(log)
    ? readFileSync(log, 'utf8').split('\n').filter(call => /^run (cancel|rerun)/.test(call))
    : [];
}

beforeEach(() => {
  stubDir = mkdtempSync(join(tmpdir(), 'rerun-downstream-'));
  writeFileSync(join(stubDir, 'gh'), GH_STUB);
  chmodSync(join(stubDir, 'gh'), 0o755);
  pullRequests('Silverpeas/Silverpeas-Components', [
    { number: 10, title: 'Feature #15535 Migrate the components', headRefOid: 'c10' },
    { number: 11, title: 'Bug #42 another development', headRefOid: 'c11' }
  ]);
  pullRequests('Silverpeas/Silverpeas-Looks', [
    { number: 20, title: 'Feature #15535 Migrate the looks', headRefOid: 'l20' }
  ]);
  lastRun('c11', 111, 'completed');
});

afterEach(() => rmSync(stubDir, { recursive: true, force: true }));

test('the completed build of the pull request about the same development is rerun', () => {
  lastRun('c10', 100, 'completed');
  const result = rerunDownstream('Silverpeas/Silverpeas-Components');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), ['run rerun -R Silverpeas/Silverpeas-Components 100']);
});

test('the running build of the pull request about the same development is cancelled then rerun', () => {
  lastRun('c10', 100, 'in_progress');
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
  lastRun('c10', 100, 'completed');
  lastRun('l20', 200, 'completed');
  const result = rerunDownstream('Silverpeas/Silverpeas-Components', 'Silverpeas/Silverpeas-Looks');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(actionsOnRuns(), [
    'run rerun -R Silverpeas/Silverpeas-Components 100',
    'run rerun -R Silverpeas/Silverpeas-Looks 200'
  ]);
});
