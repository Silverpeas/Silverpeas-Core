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
 * Behaviour of the page listing, by suite, the applications that can be created in a space.
 */
(function() {

  /**
   * Splits the label of a suite, prefixed by its two-digits number (for example "01 Documents"),
   * into the number and the name to display.
   */
  function parseSuite(label) {
    const text = label.trim();
    return {number: text.substring(0, 2), name: text.substring(3)};
  }

  $(function() {
    $('.linkSee').on('click', function() {
      $('.applicationsType ul').hide();
      $('.linkSee').removeClass('select');
      $(this).addClass('select');
      $(this).parents('.applicationsType').children('ul').show();
    });

    $('.application a').on('mouseenter', function() {
      $(this).children('p').show();
      $(this).children('h3').hide();
    }).on('mouseleave', function() {
      $(this).children('h3').show();
      $(this).children('p').hide();
    });

    $('.linkSee span').each(function() {
      const suite = parseSuite($(this).text());
      // the name is a text, not some HTML: it must not be interpreted by the browser
      $(this).text(suite.name);
      $(this).parents('.applicationsType').addClass('type_' + suite.number);
    });

    $('.type_01 ul').show();
    $('.type_01 .linkSee').addClass('select');
  });
})();
