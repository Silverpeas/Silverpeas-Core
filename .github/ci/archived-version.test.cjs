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
 * Tests of the reading, in an archive of Silverpeas artifacts published by the build of an
 * upstream pull request, of the version of a given artifact.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { mkdtempSync, mkdirSync, writeFileSync, rmSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join, resolve } = require('node:path');

const script = resolve(__dirname, 'archived-version.sh');
let workDir;
let archive;

function archiveArtifacts(...paths) {
  const content = join(workDir, 'content');
  paths.forEach(path => {
    mkdirSync(join(content, path, '..'), { recursive: true });
    writeFileSync(join(content, path), path);
  });
  spawnSync('tar', ['-czf', archive, '-C', content, 'org']);
}

function archivedVersion(artifact) {
  return spawnSync('bash', [script, archive, artifact], { encoding: 'utf8' });
}

beforeEach(() => {
  workDir = mkdtempSync(join(tmpdir(), 'archived-version-'));
  archive = join(workDir, 'maven-artifacts.tar.gz');
});

afterEach(() => rmSync(workDir, { recursive: true, force: true }));

test('the version of an archived artifact is the one of its directory', () => {
  archiveArtifacts(
    'org/silverpeas/core/core/7.0-feature15669/core-7.0-feature15669.pom',
    'org/silverpeas/silverpeas-project/2.1-feature15669/silverpeas-project-2.1-feature15669.pom');
  const result = archivedVersion('org/silverpeas/silverpeas-project');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '2.1-feature15669\n');
});

test('the version of an artifact whose path is also the one of a group is the one of its POM', () => {
  archiveArtifacts(
    'org/silverpeas/core/silverpeas-core/7.0-feature15669/silverpeas-core-7.0-feature15669.jar',
    'org/silverpeas/core/silverpeas-core/7.0-feature15669/silverpeas-core-7.0-feature15669.pom',
    'org/silverpeas/core/7.0-feature15669/core-7.0-feature15669.pom');
  const result = archivedVersion('org/silverpeas/core');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '7.0-feature15669\n');
});

test('the artifacts of a group sharing the path of an artifact are not taken for it', () => {
  archiveArtifacts(
    'org/silverpeas/core/silverpeas-core/7.0-feature15669/silverpeas-core-7.0-feature15669.pom');
  const result = archivedVersion('org/silverpeas/core');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '');
});

test('nothing is printed for an artifact that is not in the archive', () => {
  archiveArtifacts('org/silverpeas/core/core/7.0-feature15669/core-7.0-feature15669.pom');
  const result = archivedVersion('org/silverpeas/silverpeas-project');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '');
});

test('an artifact whose path prefixes the one of another artifact is not taken for it', () => {
  archiveArtifacts(
    'org/silverpeas/silverpeas-test-dependencies-bom/2.1-feature15669/silverpeas-test-dependencies-bom-2.1-feature15669.pom');
  const result = archivedVersion('org/silverpeas/silverpeas-test');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '');
});

test('nothing is printed when there is no archive', () => {
  const result = archivedVersion('org/silverpeas/silverpeas-project');
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout, '');
});
