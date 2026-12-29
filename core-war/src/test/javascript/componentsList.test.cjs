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
 * Tests of the page listing, by suite, the applications that can be created in a space.
 * @author mmoquillon
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { runInNewContext } = require('node:vm');
const { resolve } = require('node:path');

const script = readFileSync(resolve(__dirname,
    '../../main/webapp/jobStartPagePeas/jsp/javascript/componentsList.js'), 'utf8');

/**
 * Loads the page with a single suite of the specified label and gives what is done with it.
 */
function loadPageWithSuite(label) {
  const page = {text: label, html: null, classes: []};
  const span = {};
  const others = new Proxy({}, {get: () => () => others});
  const jquery = {
    text: value => value === undefined ? page.text : (page.text = value),
    html: value => { page.html = value; },
    parents: () => ({addClass: name => page.classes.push(name)}),
    each: callback => callback.call(span)
  };
  const $ = target => {
    if (typeof target === 'function') {
      return target();
    }
    return target === span || target === '.linkSee span' ? jquery : others;
  };
  runInNewContext(script, {$});
  return page;
}

test('the number of a suite is removed from its name and qualifies its type', () => {
  const page = loadPageWithSuite('  01 Gestion documentaire \n');
  assert.equal(page.text, 'Gestion documentaire');
  assert.deepEqual(page.classes, ['type_01']);
});

test('the name of a suite is never interpreted as HTML', () => {
  const page = loadPageWithSuite('02 <img src=x onerror=alert(1)>');
  assert.equal(page.text, '<img src=x onerror=alert(1)>');
  assert.equal(page.html, null);
});
