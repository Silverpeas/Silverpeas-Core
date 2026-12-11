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

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const componentPath = path.join(__dirname, '../../main/webapp/util/javaScript/vuejs/components',
    'notification/silverpeas-user-notifications.js');

function loadComponent() {
  const links = [];
  const savedIds = [];
  const components = new Map();
  class SilverpeasClass {
    static extend(methods) {
      class ExtendedClass extends this {
        constructor() {
          super();
          this.initialize();
        }
      }
      Object.assign(ExtendedClass.prototype, methods);
      return ExtendedClass;
    }
  }

  vm.runInNewContext(fs.readFileSync(componentPath, 'utf8'), {
    SilverpeasClass,
    webContext: '',
    RESTAdapter: {get: () => ({put: ids => savedIds.push(ids[0].id)})},
    window: {USERNOTIFICATION_PROMISE: {then() {}}},
    VueJsAsyncComponentTemplateRepository: class {
      get(name, options) {
        return options;
      }
    },
    VuejsApiMixin: {},
    SpVue: {component: (name, options) => components.set(name, options)},
    spWindow: {loadLink: url => links.push(url)},
    sp: {promise: {newQueue() {}, resolveDirectlyWith() {}}},
    setTimeout() {},
    clearTimeout() {}
  });

  return {component: components.get('silverpeas-user-notifications'), links, savedIds};
}

function openNotification(read) {
  const {component, links, savedIds} = loadComponent();
  const panel = {
    ...component.data(),
    ...component.methods,
    $el: {querySelector: () => null},
    displayPopin: true
  };
  const notification = {id: 42, read, resourceViewUrl: '/resource'};
  panel.viewResourceOf(notification);
  assert.deepEqual(links, ['/resource']);
  assert.equal(panel.displayPopin, false);
  assert.equal(notification.read, true);
  return savedIds;
}

test('opening the resource of an unread notification without content marks it as read', () => {
  assert.deepEqual(openNotification(false), [42]);
});

test('opening the resource of a read notification does not save it again', () => {
  assert.deepEqual(openNotification(true), []);
});

test('updates the label on a header link or button', () => {
  const {component} = loadComponent();
  for (const tag of ['a', 'button']) {
    const control = {};
    component.methods.updateLabel.call({
      $el: {
        querySelector: selector => selector.split(', ').includes(tag) ? control : null
      },
      unreadLabel: 'Mes notifications'
    });
    assert.equal(control.innerText, 'Mes notifications');
  }
});
