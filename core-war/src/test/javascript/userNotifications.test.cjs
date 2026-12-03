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
const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const componentDir = path.resolve(__dirname,
    '../../main/webapp/util/javaScript/vuejs/components/notification');
const source = fs.readFileSync(path.join(componentDir, 'silverpeas-user-notifications.js'), 'utf8');
const template = fs.readFileSync(
    path.join(componentDir, 'silverpeas-user-notification-templates.jsp'), 'utf8');

function notificationClickHandler() {
  const components = new Map();
  function extend(definition) {
    return Object.assign(function() {
      definition.initialize?.call(this);
    }, {extend});
  }

  vm.runInNewContext(source, {
    SilverpeasClass: {extend},
    webContext: '',
    RESTAdapter: {get: () => ({})},
    window: {USERNOTIFICATION_PROMISE: {then() {}}},
    VueJsAsyncComponentTemplateRepository: function() {
      this.get = (name, definition) => definition;
    },
    VuejsApiMixin: {},
    SpVue: {component: (name, definition) => components.set(name, definition)}
  });
  const binding = template.match(/v-on:click\.native\.stop="(\w+)\(\$event, notification\)"/);
  assert.ok(binding, 'The notification row must stop propagation without canceling navigation');
  return components.get('silverpeas-user-notifications').methods[binding[1]];
}

function clickNotification(href, notification = {resourceViewUrl: '/contribution'}) {
  const anchor = href === null ? null : {getAttribute: () => href};
  const result = {prevented: false, opened: undefined};
  notificationClickHandler().call({
    viewResourceOf(item) { result.opened = item.resourceViewUrl; }
  }, {
    target: {closest: selector => {
      assert.equal(selector, '.user-notification-content a[href]');
      return anchor;
    }},
    currentTarget: {contains: element => element === anchor},
    preventDefault() { result.prevented = true; }
  }, notification);
  return result;
}

test('clicking explicit HTTP(S) links preserves native navigation', () => {
  for (const href of ['http://example.org/', 'HTTPS://example.org/']) {
    assert.deepEqual(clickNotification(href), {prevented: false, opened: undefined});
  }
});

test('other clicks still open the associated resource when present', () => {
  for (const href of [null, '/resource', '//example.org/', 'mailto:info@example.org']) {
    assert.deepEqual(clickNotification(href), {prevented: true, opened: '/contribution'});
  }
});

test('clicking a row with no accessible resource cancels the default action', () => {
  for (const notification of [{}, {deleted: true, resourceViewUrl: '/contribution'}]) {
    assert.deepEqual(clickNotification(null, notification), {prevented: true, opened: undefined});
  }
});
