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
package org.silverpeas.core.document.text;

import java.io.Reader;
import java.io.StringWriter;
import org.apache.commons.io.input.CharSequenceReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.tika.sax.BodyContentHandler;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

// Tika marks each page with a div, including pages containing only an image.
final class PdfPages extends BodyContentHandler {
  private static final Pattern PAGINATION = Pattern.compile(
      "(?iu)^[\\s–—-]*(?:page\\s*)?\\d+(?:\\s*(?:/|sur|of)\\s*\\d+)?[\\s–—-]*$");

  boolean embedded;
  final List<Integer> nativePages = new ArrayList<>();
  final List<Integer> scans = new ArrayList<>();
  private record Range(int start, int end) { }
  private final List<Range> ranges = new ArrayList<>();
  private final Map<Integer, StringBuilder> ocr = new HashMap<>();
  private final StringWriter body;
  private int pageStart;
  private int page = -1;
  private int depth;
  boolean truncated;
  boolean attempted;
  boolean nativeFailed;
  boolean failed;
  boolean complete;
  String binary;
  String models;
  String languages;

  void addOcr(int number, String value) {
    if (!value.isBlank()) {
      ocr.computeIfAbsent(number, ignored -> new StringBuilder()).append(value.strip()).append("\n\n");
    }
  }

  Reader nativeReader() {
    return new CharSequenceReader(body.getBuffer());
  }

  private String pageText(Range range) {
    return body.getBuffer().substring(range.start(), range.end()).strip();
  }

  String structured() {
    if (ranges.isEmpty() || depth != 0) {
      return toString();
    }
    var result = new StringBuilder();
    for (int i = 0; i < ranges.size(); i++) {
      DocumentText.appendPage(result, i + 1, pageText(ranges.get(i)), ocr.get(i));
    }
    return result.toString();
  }

  private final int maxPages;

  PdfPages(int maxPages) {
    this(new StringWriter(), maxPages);
  }

  private PdfPages(StringWriter writer, int maxPages) {
    super(writer);
    body = writer;
    this.maxPages = maxPages;
  }

  @Override
  public void startElement(String uri, String name, String qName, Attributes attributes)
      throws SAXException {
    if (maxPages == 0) {
      super.startElement(uri, name, qName, attributes);
      return;
    }
    if (depth > 0) {
      depth++;
    } else if ("div".equals(name) && "page".equals(attributes.getValue("class"))) {
      depth = 1;
      page++;
      pageStart = body.getBuffer().length();
    }
    super.startElement(uri, name, qName, attributes);
  }

  @Override
  public void endElement(String uri, String name, String qName) throws SAXException {
    if (depth > 0 && --depth == 0) {
      // Tika inserts paragraph separators in the body writer, outside SAX characters().
      var range = new Range(pageStart, body.getBuffer().length());
      ranges.add(range);
      String pageText = pageText(range);
      boolean scan = pageText.codePoints().noneMatch(Character::isLetterOrDigit) ||
          PAGINATION.matcher(pageText).matches();
      if (!scan && embedded) {
        nativePages.add(page);
      } else if (scan && scans.size() < maxPages) {
        scans.add(page);
      } else if (scan) {
        truncated = true;
      }
    }
    super.endElement(uri, name, qName);
  }
}
