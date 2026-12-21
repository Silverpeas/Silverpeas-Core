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
 * Stub of the GitHub CLI for the tests of the CI scripts. It answers from files describing the
 * open pull requests of the repositories and the last run of the workflow for a commit, and it
 * logs the commands it gets. A downloaded run artifact is an archive named after the artifact,
 * containing a file whose content is the identifier of the run.
 * @author mmoquillon
 */
const { spawnSync } = require('node:child_process');
const { mkdtempSync, writeFileSync, readFileSync, existsSync, chmodSync, rmSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join } = require('node:path');

const GH_STUB = `#!/usr/bin/env bash
echo "$*" >> "$STUB_DIR/calls.log"
command="$1 $2"
shift 2
positional=()
while (( $# > 0 )); do
  case $1 in
    -R) repository=$2; shift 2 ;;
    --commit) commit=$2; shift 2 ;;
    -D) directory=$2; shift 2 ;;
    -n) artifact=$2; shift 2 ;;
    --*) shift 2 ;;
    *) positional+=("$1"); shift ;;
  esac
done
case $command in
  'pr list') cat "$STUB_DIR/pr-list-\${repository//\\//_}.json" ;;
  'run list') [[ -f "$STUB_DIR/run-\${commit}.txt" ]] && cat "$STUB_DIR/run-\${commit}.txt" ;;
  'run view') echo completed ;;
  'run download')
    [[ -f "$STUB_DIR/no-artifacts-\${positional[0]}" ]] && { echo "no artifact matches" >&2; exit 1; }
    mkdir -p "$directory/content"
    echo "\${positional[0]}" > "$directory/content/run"
    tar -czf "$directory/$artifact.tar.gz" -C "$directory/content" run
    rm -rf "$directory/content"
    ;;
esac
exit 0
`;

function createGhStub() {
  const dir = mkdtempSync(join(tmpdir(), 'gh-stub-'));
  writeFileSync(join(dir, 'gh'), GH_STUB);
  chmodSync(join(dir, 'gh'), 0o755);
  const log = join(dir, 'calls.log');
  return {
    dir,
    env: { ...process.env, PATH: `${dir}:${process.env.PATH}`, STUB_DIR: dir, POLL_INTERVAL: '0' },
    pullRequests(repository, list) {
      writeFileSync(join(dir, `pr-list-${repository.replace('/', '_')}.json`), JSON.stringify(list));
    },
    lastRun(commit, id, status, conclusion = '') {
      writeFileSync(join(dir, `run-${commit}.txt`), `${id} ${status} ${conclusion}\n`);
    },
    withoutArtifacts(run) {
      writeFileSync(join(dir, `no-artifacts-${run}`), '');
    },
    calls(pattern) {
      return existsSync(log)
        ? readFileSync(log, 'utf8').split('\n').filter(call => pattern.test(call))
        : [];
    },
    run(script, args, extraEnv = {}) {
      return spawnSync('/bin/bash', [script, ...args], { encoding: 'utf8', env: { ...this.env, ...extraEnv } });
    },
    remove() {
      rmSync(dir, { recursive: true, force: true });
    }
  };
}

module.exports = { createGhStub };
