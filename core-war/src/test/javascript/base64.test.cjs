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
 * Tests of the Base64 encoding and decoding of texts by the sp.base64 helpers, used among others
 * to pass in HTTP headers the note written by the user for the subscribers of a contribution.
 * @author mmoquillon
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { runInNewContext } = require('node:vm');
const { resolve } = require('node:path');

const webapp = resolve(__dirname, '../../main/webapp');
const silverpeasScript = readFileSync(resolve(webapp, 'util/javaScript/silverpeas.js'), 'utf8');
// only the definition of the sp.base64 object
const base64Definition = silverpeasScript.substring(
    silverpeasScript.indexOf('base64 : {') + 'base64 : '.length,
    silverpeasScript.indexOf('anim : new function')).trim().replace(/,$/, '');

function newBase64() {
  const context = {
    btoa: btoa,
    atob: atob,
    TextEncoder: TextEncoder,
    TextDecoder: TextDecoder,
    Uint8Array: Uint8Array
  };
  context.window = context;
  return runInNewContext('(' + base64Definition + ')', context);
}

function utf8Base64Of(text) {
  return Buffer.from(text, 'utf8').toString('base64');
}

test('an ASCII text is encoded as with btoa', () => {
  const base64 = newBase64();
  const text = 'kmelia1:Publication:42';

  assert.equal(base64.encode(text), btoa(text));
});

test('a text with accented characters is encoded from its UTF-8 bytes', () => {
  const base64 = newBase64();
  const text = '{"skip":false,"note":"Événement déplacé à côté"}';

  assert.equal(base64.encode(text), utf8Base64Of(text));
});

test('a text with characters out of Latin-1 is encoded from its UTF-8 bytes', () => {
  const base64 = newBase64();
  const text = 'Cœur de l\'événement : 15 € 🎉';

  assert.equal(base64.encode(text), utf8Base64Of(text));
});

test('a Base64 text of UTF-8 bytes is decoded back into the original text', () => {
  const base64 = newBase64();
  const text = 'Cœur de l\'événement : 15 € 🎉';

  assert.equal(base64.decode(utf8Base64Of(text)), text);
});

test('a text survives its encoding followed by its decoding', () => {
  const base64 = newBase64();
  const text = 'Réunion reportée à jeudi — merci de prévenir l\'équipe';

  assert.equal(base64.decode(base64.encode(text)), text);
});
