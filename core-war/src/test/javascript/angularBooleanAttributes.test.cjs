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
const test = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { resolve } = require('node:path');
const { runInNewContext } = require('node:vm');

const angular = readFileSync(resolve(__dirname,
    '../../main/webapp/util/javaScript/angularjs/angular.min.js'), 'utf8');

// The bundled AngularJS is patched: jQuery requires a boolean attribute to be set with its
// name, whereas AngularJS sets it with true. If AngularJS is upgraded, the patch has to
// be applied again (and the minified names below to be updated).
const BOOLEAN_ATTRIBUTES = {disabled: 'disabled', checked: 'checked', readonly: 'readOnly'};

/** Calls the $set method of the AngularJS attributes and gives the arguments passed to attr(). */
function setAttribute(name, value) {
  const source = /\$set:(function\(a,b,d,e\)\{[\s\S]*?\}),\$observe:function/.exec(angular)[1];
  const calls = [];
  const attributes = {
    $attr: {},
    $$element: {
      0: {},
      prop: () => {},
      removeAttr: () => {},
      attr: (...args) => calls.push(args)
    }
  };
  const set = runInNewContext('(' + source + ')', {
    Zc: (element, attribute) => BOOLEAN_ATTRIBUTES[attribute.toLowerCase()],
    gd: {},
    Hc: attribute => attribute,
    wa: () => 'input',
    z: attribute => attribute === undefined,
    za: /^\w/
  });
  set.call(attributes, name, value);
  return calls;
}

test('a boolean attribute is set by AngularJS with its name', () => {
  assert.deepEqual(setAttribute('disabled', true), [['disabled', 'disabled']]);
  assert.deepEqual(setAttribute('checked', true), [['checked', 'checked']]);
  // jQuery Migrate compares the value with the name as it is passed
  assert.deepEqual(setAttribute('readonly', true), [['readOnly', 'readOnly']]);
});

test('a boolean attribute is still removed by AngularJS with false', () => {
  assert.deepEqual(setAttribute('disabled', false), [['disabled', false]]);
});

test('the other attributes are set by AngularJS with their value', () => {
  assert.deepEqual(setAttribute('draggable', true), [['draggable', true]]);
  assert.deepEqual(setAttribute('title', 'a title'), [['title', 'a title']]);
});

test('the unknown and empty options of a select are selected with the attribute name', () => {
  assert.doesNotMatch(angular, /\.attr\("selected",!0\)/);
});
