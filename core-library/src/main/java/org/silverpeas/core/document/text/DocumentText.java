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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Ordered pages in the persistent pages-v2 format. */
public record DocumentText(List<Page> pages, boolean complete, String content) {
  private static final Pattern HEADER = Pattern.compile("(?m)^--- PAGE ([0-9]+) ---\\n\\n\\[Texte natif]\\n");
  private static final String OCR = "\n\n[Texte OCR]\n";

  private static final String ESCAPED = "--- ESCAPED ---\n";
  private static final Pattern RESERVED = Pattern.compile(
      "(?m)^(?=\\\\|--- PAGE [0-9]+ ---$|\\[Texte (?:natif|OCR)\\]$)");
  private static final Pattern PREFIX = Pattern.compile("(?m)^\\\\");

  private static final Pattern LABEL = Pattern.compile(
      "(?m)^(?:--- PAGE ([0-9]+) ---|\\[Texte (natif|OCR)\\])$");

  // A legacy file may have a valid checksum but contain unescaped document labels.
  static boolean hasOrderedSections(String content) {
    var labels = LABEL.matcher(content);
    int number = 1;
    while (labels.find()) {
      if (!Integer.toString(number++).equals(labels.group(1)) ||
          !labels.find() || !"natif".equals(labels.group(2)) ||
          !labels.find() || !"OCR".equals(labels.group(2))) {
        return false;
      }
    }
    return number > 1;
  }

  static java.io.Reader indexReader(String content) {
    var labels = LABEL.matcher(withoutPreamble(content));
    var text = new StringBuilder(content.length());
    while (labels.find()) {
      labels.appendReplacement(text, "");
    }
    labels.appendTail(text);
    return new org.apache.commons.io.input.CharSequenceReader(
        content.startsWith(ESCAPED) ? decode(content, text.toString()) : text);
  }

  static void appendPage(StringBuilder out, int number, String nativeText, CharSequence ocr) {
    out.append("--- PAGE ").append(number).append(" ---\n\n[Texte natif]\n");
    appendText(out, nativeText);
    out.append(OCR);
    if (ocr == null) {
      out.append('\n');
    } else {
      appendText(out, ocr);
    }
  }

  private static void appendText(StringBuilder out, CharSequence text) {
    var matcher = RESERVED.matcher(text);
    if (matcher.find()) {
      if (out.indexOf(ESCAPED) != 0) {
        out.insert(0, ESCAPED);
      }
      do {
        matcher.appendReplacement(out, "\\\\");
      } while (matcher.find());
      matcher.appendTail(out);
    } else {
      out.append(text);
    }
  }

  static String decode(String content, String text) {
    return content.startsWith(ESCAPED) ? PREFIX.matcher(text).replaceAll("") : text;
  }

  static String withoutPreamble(String content) {
    return content.startsWith(ESCAPED) ? content.substring(ESCAPED.length()) : content;
  }

  public DocumentText {
    pages = List.copyOf(pages);
  }

  public record Page(int number, String nativeText, String ocrText) {
    public String text() {
      return (nativeText + "\n\n" + ocrText).strip();
    }
  }

  static DocumentText parse(String content, boolean complete) throws IOException {
    String raw = content;
    content = withoutPreamble(raw);
    var header = HEADER.matcher(content);
    var pages = new ArrayList<Page>();
    if (!header.lookingAt()) {
      throw new IOException("Missing PDF page header");
    }
    boolean more;
    do {
      int number = pages.size() + 1;
      int start = header.end();
      int split = content.indexOf(OCR, start);
      if (!Integer.toString(number).equals(header.group(1)) || split < 0) {
        throw new IOException("Invalid PDF page structure");
      }
      more = header.find();
      int end = more ? header.start() : content.length();
      if (split + OCR.length() > end) {
        throw new IOException("Missing OCR section");
      }
      pages.add(new Page(number, decode(raw, content.substring(start, split)),
          decode(raw, content.substring(split + OCR.length(), end).strip())));
    } while (more);
    return new DocumentText(pages, complete, decode(raw, content));
  }
}
