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
 * Tests of the lookup of the build version of Silverpeas produced by the last successful build of
 * an AutoDeploy job of Jenkins. Jenkins is replaced by a local directory.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { mkdtempSync, mkdirSync, writeFileSync, rmSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join, resolve } = require('node:path');

const script = resolve(__dirname, 'autodeploy-version.sh');
let jenkins;

function lastSuccessfulBuildReport(job, report) {
  const dir = join(jenkins, 'job', job, 'lastSuccessfulBuild/artifact/target');
  mkdirSync(dir, { recursive: true });
  writeFileSync(join(dir, 'build.yaml'), report);
}

function autodeployVersion(...args) {
  return spawnSync('bash', [script, ...args], {
    encoding: 'utf8',
    env: { ...process.env, JENKINS_URL: `file://${jenkins}` }
  });
}

beforeEach(() => {
  jenkins = mkdtempSync(join(tmpdir(), 'autodeploy-version-'));
});

afterEach(() => rmSync(jenkins, { recursive: true, force: true }));

test('the version is the one of the report of the last successful build of the job', () => {
  lastSuccessfulBuildReport('Silverpeas_Master_AutoDeploy', `version: 6.5-build261217
parent: 2.0-build261217
release: '6.5'
commits:
  Silverpeas-Core: 5d28c1840bb6cce2089597d3f20671b639494c23
tested: true
`);
  lastSuccessfulBuildReport('Silverpeas_Stable_AutoDeploy', 'version: 6.4.10-build261217\n');
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '6.5-build261217\n');
});

test('a quoted version is unquoted', () => {
  lastSuccessfulBuildReport('Silverpeas_Master_AutoDeploy', "release: '6.5'\nversion: '6.5-build261217'\n");
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '6.5-build261217\n');
});

test('the version of another field of the report is got when asked', () => {
  lastSuccessfulBuildReport('Silverpeas_Master_AutoDeploy',
    "version: 7.0-build261230\nparent: '2.1-build261223'\nrelease: '7.0'\n");
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy', 'parent');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '2.1-build261223\n');
});

test('the lookup fails when the report has no such field', () => {
  lastSuccessfulBuildReport('Silverpeas_Master_AutoDeploy', 'version: 7.0-build261230\n');
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy', 'parent');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /No parent in the report of Silverpeas_Master_AutoDeploy/);
});

test('the lookup fails when the report has no version', () => {
  lastSuccessfulBuildReport('Silverpeas_Master_AutoDeploy', "release: '6.5'\n");
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /No build version in the report of Silverpeas_Master_AutoDeploy/);
});

test('the lookup fails when the job has no report', () => {
  const result = autodeployVersion('Silverpeas_Master_AutoDeploy');
  assert.notEqual(result.status, 0);
});
