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

const {deepEqual, equal} = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {join} = require('node:path');
const {test} = require('node:test');
const {runInNewContext} = require('node:vm');

const webapp = join(__dirname, '../../main/webapp');

test('displays one level at a time and returns from a deep space through its parents', () => {
  let component;
  const calls = [];
  const root = {id: '1', type: 2, label: 'Root "Test" < & >'};
  const rootSpaces = [root, {id: '50', type: 2, label: 'Other root'}];
  const initialData = {rootSpaces, spaces: [], applications: []};
  runInNewContext(readFileSync(join(webapp,
      'jobStartPagePeas/jsp/javascript/vuejs/admin-navigation.js'), 'utf8'), {
    VueJsAsyncComponentTemplateRepository: class {
      get(name, options) {
        return options;
      }
    },
    VuejsApiMixin: {},
    SpVue: {component: (name, options) => { component = options; }},
    webContext: '',
    document: {
      getElementById: id => {
        equal(id, 'admin-navigation');
        return {dataset: {navigation: JSON.stringify(initialData)}};
      }
    },
    jumpToSpace: id => calls.push(['root', id]),
    jumpToSubSpace: id => calls.push(['subspace', id]),
    jumpToComponent: id => calls.push(['application', id])
  });

  let api;
  const view = {...component.data(), extendApiWith: methods => { api = methods; }};
  component.created.call(view);
  for (const [name, getter] of Object.entries(component.computed)) {
    Object.defineProperty(view, name, {get: getter.bind(view)});
  }
  for (const [name, method] of Object.entries(component.methods)) {
    view[name] = method.bind(view);
  }

  const levels = Array.from({length: 24}, (_, index) => ({
    id: String(index + 2), type: 3, label: 'Subspace ' + (index + 1)
  }));
  equal(view.currentSpace, undefined);
  deepEqual(JSON.parse(JSON.stringify(view.visibleSpaces)), rootSpaces);
  api.injectData.call(view, {rootSpaces: [], spaces: [], applications: []});
  equal(view.visibleSpaces.length, 0);
  view.openSpace(root);
  deepEqual(calls.pop(), ['root', root.id]);

  const {type, ...currentRootSpace} = root;
  for (let depth = 0; depth <= levels.length; depth++) {
    const spaces = levels.slice(depth, depth + 1);
    api.injectData.call(view, {rootSpaces, currentRootSpace, spaces,
      spacePath: levels.slice(0, depth)});
    equal(view.currentSpace.id, depth ? levels[depth - 1].id : root.id);
    equal(view.visibleSpaces, spaces);
    if (spaces.length) {
      view.openSpace(spaces[0]);
      deepEqual(calls.pop(), ['subspace', spaces[0].id]);
    }
  }

  view.openApplication({id: 'app42'});
  deepEqual(calls.pop(), ['application', 'app42']);
  for (let depth = levels.length; depth >= 0; depth--) {
    api.injectData.call(view, {rootSpaces, currentRootSpace, spaces: [],
      spacePath: levels.slice(0, depth)});
    view.goBack();
    if (depth > 1) {
      deepEqual(calls.pop(), ['subspace', levels[depth - 2].id]);
    } else {
      deepEqual(calls.pop(), ['root', depth === 1 ? root.id : undefined]);
    }
  }
  equal(calls.length, 0);
});

test('opens a domain from its row or a label inside the row', () => {
  let click;
  const selected = [];
  runInNewContext(readFileSync(join(webapp, 'jobDomainPeas/js/domain-navigation.js'), 'utf8'), {
    document: {
      getElementById: id => {
        equal(id, 'admin-domain-list');
        return {addEventListener: (event, listener) => {
          equal(event, 'click');
          click = listener;
        }};
      }
    },
    spAdminWindow: {loadDomain: id => selected.push(id)}
  });

  for (const domainId of ['-1', '0', '12']) {
    click({target: {closest: selector => {
      equal(selector, 'button[data-domain-id]');
      return {dataset: {domainId}};
    }}});
  }
  click({target: {closest: () => null}});
  deepEqual(selected, ['-1', '0', '12']);
});
