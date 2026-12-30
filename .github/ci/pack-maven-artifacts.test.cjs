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
 * Tests of the packing, from the local Maven repository, of the Silverpeas artifacts built for a
 * pull request, so that the builds of the pull requests of the dependent projects can get them.
 * @author mmoquillon
 */
const { test, beforeEach, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { mkdtempSync, mkdirSync, writeFileSync, rmSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join, resolve } = require('node:path');

const script = resolve(__dirname, 'pack-maven-artifacts.sh');
let workDir;
let repository;

function install(path) {
  mkdirSync(join(repository, path, '..'), { recursive: true });
  writeFileSync(join(repository, path), path);
}

function pack(version, ...otherVersions) {
  return spawnSync('bash', [script, version, join(workDir, 'artifacts.tar.gz'), ...otherVersions], {
    encoding: 'utf8',
    env: { ...process.env, MAVEN_LOCAL_REPOSITORY: repository }
  });
}

function packedFiles() {
  const listing = spawnSync('tar', ['-tzf', join(workDir, 'artifacts.tar.gz')], { encoding: 'utf8' });
  return listing.stdout.split('\n').filter(entry => entry && !entry.endsWith('/')).sort();
}

beforeEach(() => {
  workDir = mkdtempSync(join(tmpdir(), 'pack-maven-artifacts-'));
  repository = join(workDir, 'repository');
  install('org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.jar');
  install('org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535-tests.jar');
  install('org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535-sources.jar');
  install('org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535-javadoc.jar');
  install('org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.pom');
  install('org/silverpeas/core/core/6.5-feature15535/core-6.5-feature15535.pom');
  install('org/silverpeas/core/silverpeas-core/6.5-SNAPSHOT/silverpeas-core-6.5-SNAPSHOT.jar');
  install('org/apache/commons/commons-lang3/6.5-feature15535/commons-lang3-6.5-feature15535.jar');
  install('org/silverpeas/silverpeas-project/2.1-feature15535/silverpeas-project-2.1-feature15535.pom');
  install('org/silverpeas/silverpeas-project/2.1-build261223/silverpeas-project-2.1-build261223.pom');
});

afterEach(() => rmSync(workDir, { recursive: true, force: true }));

test('only the Silverpeas artifacts of the version of the pull request are packed', () => {
  const result = pack('6.5-feature15535');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(packedFiles(), [
    'org/silverpeas/core/core/6.5-feature15535/core-6.5-feature15535.pom',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535-tests.jar',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.jar',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.pom'
  ]);
});

test('packing fails when no Silverpeas artifact has the version of the pull request', () => {
  const result = pack('6.5-bug1');
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /No Silverpeas artifact of version 6\.5-bug1/);
});

test('the Silverpeas artifacts of the other given versions are packed too', () => {
  const result = pack('6.5-feature15535', '2.1-feature15535');
  assert.equal(result.status, 0, result.stderr);
  assert.deepEqual(packedFiles(), [
    'org/silverpeas/core/core/6.5-feature15535/core-6.5-feature15535.pom',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535-tests.jar',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.jar',
    'org/silverpeas/core/silverpeas-core/6.5-feature15535/silverpeas-core-6.5-feature15535.pom',
    'org/silverpeas/silverpeas-project/2.1-feature15535/silverpeas-project-2.1-feature15535.pom'
  ]);
});
