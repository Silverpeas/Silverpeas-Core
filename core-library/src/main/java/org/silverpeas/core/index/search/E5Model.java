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
package org.silverpeas.core.index.search;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.onnxruntime.OrtException;
import org.apache.lucene.util.VectorUtil;

import java.io.IOException;
import java.nio.file.Path;

final class E5Model implements AutoCloseable {
  private static final int MAX_TOKENS = 512;
  private final OnnxTextModel model;

  E5Model(Path directory) throws IOException, OrtException {
    model = new OnnxTextModel(directory, MAX_TOKENS);
  }

  enum Input { QUERY, PASSAGE }

  float[] encode(Input input, String text) throws OrtException {
    if (input == Input.QUERY) {
      return infer(model.encode("query: " + text));
    }
    var sum = new float[384];
    accumulate(text, sum);
    return VectorUtil.l2normalize(sum);
  }

  // Bound tokenizer memory before checking the actual token count. A full window
  // may have been truncated, so split it and tokenize both halves with the E5 prefix.
  private void accumulate(String text, float[] sum) throws OrtException {
    if (text.isBlank()) {
      return;
    }
    if (text.length() <= 4096) {
      var encoding = model.encode("passage: " + text.strip());
      if (encoding.getIds().length < MAX_TOKENS) {
        var vector = infer(encoding);
        for (int i = 0; i < sum.length; i++) {
          sum[i] += vector[i] * encoding.getIds().length;
        }
        return;
      }
    }
    int middle = text.length() / 2;
    int space = text.lastIndexOf(' ', middle);
    int split = space > middle / 2 ? space : middle;
    if (Character.isLowSurrogate(text.charAt(split))) {
      split++;
    }
    accumulate(text.substring(0, split), sum);
    accumulate(text.substring(split), sum);
  }

  private float[] infer(Encoding encoding) throws OrtException {
    var tokens = model.hiddenStates(encoding);
    if (tokens[0].length != 384) {
      throw new IllegalStateException("Expected 384 dimensions for multilingual-e5-small");
    }
    return pool(tokens, encoding.getAttentionMask());
  }

  static float[] pool(float[][] tokens, long[] mask) {
    // L2 normalization cancels the division by the number of unmasked tokens.
    var sum = new float[tokens[0].length];
    for (int i = 0; i < mask.length; i++) {
      if (mask[i] != 0) {
        VectorUtil.add(sum, tokens[i]);
      }
    }
    return VectorUtil.l2normalize(sum);
  }

  @Override
  public void close() throws OrtException {
    model.close();
  }
}
