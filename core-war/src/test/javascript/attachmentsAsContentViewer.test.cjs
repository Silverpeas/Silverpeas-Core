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
 * Tests that AttachmentsAsContentViewer, when given a domSelector (and no parentContainer),
 * resolves its root container synchronously at construction, while the element is present in the
 * document just before the inline script. This removes the race in which the deferred domInit()
 * would look up the element too late (or after a re-render) and crash on appendChild of null.
 * @author mmoquillon
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { runInNewContext } = require('node:vm');
const { resolve } = require('node:path');

const script = readFileSync(resolve(__dirname,
    '../../main/webapp/util/javaScript/silverpeas-view.js'), 'utf8');

/**
 * Instantiates AttachmentsAsContentViewer with a domSelector resolving (or not) to an element, and
 * reports what the (synchronous) construction did: the selectors queried, whether the deferred
 * initialization was scheduled, and the errors logged.
 */
function construct({elementFound}) {
  const observations = {queriedSelectors: [], deferredScheduled: false, errors: []};
  const element = {appendChild() {}, classList: {add() {}}};

  const jQuery = function() { return {}; };
  jQuery.fn = {};

  const context = {
    webContext: '/silverpeas',
    jQuery: jQuery,
    ViewSettings: {
      get(key) { return key === 'dac.cns' ? {getElement() { return true; }} : ''; }
    },
    extendsObject: function() {
      const args = Array.prototype.slice.call(arguments);
      if (typeof args[0] === 'boolean') { args.shift(); }
      const target = args.shift();
      args.forEach(function(source) {
        if (source) { Object.keys(source).forEach(function(k) { target[k] = source[k]; }); }
      });
      return target;
    },
    whenSilverpeasEntirelyLoaded: function() { observations.deferredScheduled = true; },
    document: {
      querySelector(selector) {
        observations.queriedSelectors.push(selector);
        return elementFound ? element : null;
      }
    },
    sp: {
      log: {error: m => observations.errors.push(m), debug() {}, warn() {}},
      element: {asVanillaOne: x => x, querySelectorAll: () => []},
      component: {extractNameFromInstanceId: id => id.replace(/\d+$/, '')},
      contribution: {id: {from: () => ({asString: () => 'cid-' + Math.random()})}},
      param: {singleToObject: () => ({})},
      ajaxRequest: () => {
        const request = {
          withParam() { return request; },
          sendAndPromiseJsonResponse() { return {then() { return this; }}; }
        };
        return request;
      }
    }
  };
  context.window = context;
  context.top = context;
  runInNewContext(script, context);

  context.window.AttachmentsAsContentViewer({
    domSelector: '#attachments-as-content-42',
    componentInstanceId: 'kmelia1',
    resourceId: '42',
    resourceType: 'Publication'
  });
  return observations;
}

test('the root container is resolved synchronously at construction when the element is present', () => {
  const obs = construct({elementFound: true});
  assert.deepEqual(obs.queriedSelectors, ['#attachments-as-content-42'],
      'the element must be looked up once, during the synchronous construction');
  assert.equal(obs.deferredScheduled, true, 'the deferred initialization must still be scheduled');
  assert.deepEqual(obs.errors, []);
});

test('a domSelector matching no element is handled gracefully, without scheduling nor throwing', () => {
  const obs = construct({elementFound: false});
  assert.deepEqual(obs.queriedSelectors, ['#attachments-as-content-42'],
      'the element must be looked up during the synchronous construction');
  assert.equal(obs.deferredScheduled, false,
      'with no element, the deferred initialization (which would crash on appendChild) must not be scheduled');
  assert.equal(obs.errors.length, 1, 'the missing element must be reported');
});
