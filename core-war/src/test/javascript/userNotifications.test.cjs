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

function contentClickHandler() {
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
  const content = template.match(/<div class="user-notification-content"[^>]*>/)[0];
  const binding = content.match(/v-on:click="(\w+)"/);
  assert.ok(binding, 'The notification body must handle clicks before its parent');
  return components.get('silverpeas-user-notification-list-item').methods[binding[1]];
}

for (const href of ['http://example.org/', 'HTTPS://example.org/']) {
  test(`clicking ${href} in notification content preserves native navigation`, () => {
    assert.equal(clickOnLink(href), true);
  });
}

for (const href of ['/resource', '//example.org/', 'mailto:info@example.org']) {
  test(`clicking ${href} still reaches the notification row`, () => {
    assert.equal(clickOnLink(href), false);
  });
}

function clickOnLink(href) {
  const anchor = {getAttribute: name => {
    assert.equal(name, 'href');
    return href;
  }};
  let stopped = false;
  contentClickHandler()({
    target: {closest: selector => {
      assert.equal(selector, 'a[href]');
      return anchor;
    }},
    currentTarget: {contains: element => element === anchor},
    stopPropagation() { stopped = true; },
    preventDefault() { assert.fail('The link must remain clickable'); }
  });
  return stopped;
}

test('clicking ordinary notification content still reaches the notification row', () => {
  contentClickHandler()({
    target: {closest: () => null},
    currentTarget: {contains: () => false},
    stopPropagation() { assert.fail('The row must still receive the click'); },
    preventDefault() { assert.fail('The handler must not cancel the click'); }
  });
});
