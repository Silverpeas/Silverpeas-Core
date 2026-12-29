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
 * Tests that the ChartManager escapes the labels of the chart items before giving them to the
 * plot library, which builds the legend and the tooltips as HTML from them.
 * @author mmoquillon
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { runInNewContext } = require('node:vm');
const { resolve } = require('node:path');

const script = readFileSync(resolve(__dirname,
    '../../main/webapp/util/javaScript/silverpeas-chart.js'), 'utf8');

/**
 * Builds a pie chart with the given items and returns the series handed to jQuery.plot.
 */
function plotDataOf(items, {displayAsBars = false} = {}) {
  let captured;
  const chainable = {
    on() { return chainable; },
    parent() { return {hasClass() { return true; }}; },
    wrap() { return chainable; },
    after() { return chainable; },
    next() { return chainable; }
  };
  const jQuery = function() { return chainable; };
  jQuery.datepicker = {regional: {'': {monthNamesShort: [], dayNamesShort: []}}};
  jQuery.datechecker = {settings: {language: ''}};
  jQuery.plot = function(selector, data) { captured = data; };

  function deepMerge(target, source) {
    Object.keys(source).forEach(function(key) {
      if (key === '__proto__' || key === 'constructor' || key === 'prototype') {
        return;
      }
      const value = source[key];
      if (value && typeof value === 'object' && !Array.isArray(value) &&
          target[key] && typeof target[key] === 'object') {
        deepMerge(target[key], value);
      } else {
        target[key] = value;
      }
    });
    return target;
  }

  const context = {
    jQuery: jQuery,
    SilverpeasPluginBundle: function() { this.get = function() { return 'other'; }; },
    chartPieCombinationThreshold: 100,
    defaultChartColors: ['#f00', '#0f0', '#00f'],
    extendsObject: function() {
      const args = Array.prototype.slice.call(arguments);
      if (typeof args[0] === 'boolean') { args.shift(); }
      const target = args.shift();
      args.forEach(function(source) { if (source) { deepMerge(target, source); } });
      return target;
    }
  };
  context.window = context;
  runInNewContext(
      "String.prototype.noHTML = function() { return this.replace(/&/g, '&amp;')" +
      ".replace(/>/g, '&gt;').replace(/</g, '&lt;'); };\n" + script, context);

  new context.ChartManager({
    chartSelector: '#chart',
    isDisplayAsBars: displayAsBars,
    chart: {chartType: 'pie', title: '', items: items, axis: {x: {title: ''}, y: {title: ''}}}
  });
  return captured;
}

test('a label with HTML special characters is escaped before reaching the plot library', () => {
  const data = plotDataOf([{label: '<img src=x onerror=alert(1)>', value: 5}]);
  assert.equal(data[0].label, '&lt;img src=x onerror=alert(1)&gt;');
});

test('an ampersand in a label is escaped as well', () => {
  const data = plotDataOf([{label: 'R&D', value: 3}]);
  assert.equal(data[0].label, 'R&amp;D');
});

test('a label without special character is left unchanged', () => {
  const data = plotDataOf([{label: 'Projets', value: 1}]);
  assert.equal(data[0].label, 'Projets');
});

test('a bar chart label is escaped in the category of the series data', () => {
  const data = plotDataOf([{label: '<b>bar</b>', value: 2}], {displayAsBars: true});
  assert.equal(data[0].data[0][0], '&lt;b&gt;bar&lt;/b&gt;');
});
