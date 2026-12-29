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

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.rendering.PageDrawer;
import org.apache.pdfbox.rendering.PageDrawerParameters;

import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Locates images as PDFBox draws them. Only pixels from the final page are read, so cropping
 * and opaque overlays are respected. Never OCR the raw, possibly redacted, image stream.
 */
final class EmbeddedImageRenderer extends PDFRenderer {
  private final List<Rectangle> regions = new ArrayList<>();

  EmbeddedImageRenderer(PDDocument document) {
    super(document);
    setSubsamplingAllowed(true);
  }

  @Override
  protected PageDrawer createPageDrawer(PageDrawerParameters parameters) throws IOException {
    return new PageDrawer(parameters) {
      @Override
      public void drawImage(PDImage image) throws IOException {
        if (!image.isStencil() && largeEnough(image.getWidth(), image.getHeight())) {
          var transform = getGraphics().getTransform();
          transform.concatenate(getGraphicsState().getCurrentTransformationMatrix()
              .createAffineTransform());
          var bounds = transform.createTransformedShape(new Rectangle2D.Float(0, 0, 1, 1));
          addRegion(bounds.getBounds());
        }
        super.drawImage(image);
      }
    };
  }

  private static boolean largeEnough(int width, int height) {
    return Math.min(width, height) >= 48 && (long) width * height >= 20000;
  }

  private void addRegion(Rectangle area) {
    if (!largeEnough(area.width, area.height)) {
      return;
    }
    // Merge overlapping drawings and bound the work for PDFs composed of many tiles.
    if (regions.size() >= 32) {
      regions.forEach(area::add);
      regions.clear();
    }
    for (var it = regions.iterator(); it.hasNext();) {
      var other = it.next();
      if (area.intersects(other)) {
        area.add(other);
        it.remove();
      }
    }
    regions.add(area);
  }

  List<BufferedImage> images(int index, float scale) throws IOException {
    regions.clear();
    var page = renderImage(index, scale, ImageType.RGB);
    var bounds = new Rectangle(page.getWidth(), page.getHeight());
    return regions.stream().map(bounds::intersection)
        .filter(r -> largeEnough(r.width, r.height))
        .map(r -> page.getSubimage(r.x, r.y, r.width, r.height)).toList();
  }

  String fingerprint(BufferedImage image) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      int width = image.getWidth();
      var row = new int[width];
      for (int y = 0; y < image.getHeight(); y++) {
        image.getRGB(0, y, width, 1, row, 0, width);
        for (int pixel : row) {
          digest.update((byte) (pixel >> 16));
          digest.update((byte) (pixel >> 8));
          digest.update((byte) pixel);
        }
      }
      return width + ":" + HexFormat.of().formatHex(digest.digest());
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
