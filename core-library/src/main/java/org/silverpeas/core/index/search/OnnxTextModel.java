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
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.djl.util.Utils;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

final class OnnxTextModel implements AutoCloseable {
  private final HuggingFaceTokenizer tokenizer;
  private final OrtSession session;

  OnnxTextModel(Path directory, int maxTokens) throws IOException, OrtException {
    if (!Files.isRegularFile(directory.resolve("model.onnx")) ||
        !Files.isRegularFile(directory.resolve("tokenizer.json"))) {
      throw new IOException("Missing local model files in " + directory);
    }
    // DJL may otherwise detect a GPU and download a CUDA library at runtime.
    if (!"cpu".equals(Utils.getEnvOrSystemProperty("RUST_FLAVOR"))) {
      throw new IOException("Set RUST_FLAVOR=cpu before starting Silverpeas for local inference");
    }
    tokenizer = HuggingFaceTokenizer.builder()
        .optTokenizerPath(directory.resolve("tokenizer.json"))
        .optPadding(false).optTruncation(true).optMaxLength(maxTokens).build();
    try (var options = new OrtSession.SessionOptions()) {
      options.setIntraOpNumThreads(1);
      options.setInterOpNumThreads(1);
      session = OrtEnvironment.getEnvironment().createSession(
          directory.resolve("model.onnx").toString(), options);
    } catch (OrtException | RuntimeException | LinkageError e) {
      tokenizer.close();
      throw e;
    }
  }

  Encoding encode(String text) {
    return tokenizer.encode(text);
  }

  float relevance(String query, String passage) throws OrtException {
    var pair = tokenizer.encode(query, passage);
    var scores = (float[][]) run(pair, "logits");
    if (scores.length != 1 || scores[0].length != 1 || !Float.isFinite(scores[0][0])) {
      throw new IllegalStateException("Expected one finite relevance score");
    }
    return scores[0][0];
  }

  float[][] hiddenStates(Encoding encoding) throws OrtException {
    return ((float[][][]) run(encoding, "last_hidden_state"))[0];
  }

  private Object run(Encoding encoding, String output) throws OrtException {
    var env = OrtEnvironment.getEnvironment();
    boolean includeTypes = session.getInputNames().contains("token_type_ids");
    try (var ids = OnnxTensor.createTensor(env, new long[][]{encoding.getIds()});
         var mask = OnnxTensor.createTensor(env, new long[][]{encoding.getAttentionMask()});
         var types = includeTypes ?
             OnnxTensor.createTensor(env, new long[][]{encoding.getTypeIds()}) : null;
         var result = session.run(includeTypes ?
             Map.of("input_ids", ids, "attention_mask", mask, "token_type_ids", types) :
             Map.of("input_ids", ids, "attention_mask", mask))) {
      return result.get(output).orElseThrow().getValue();
    }
  }

  @Override
  public void close() throws OrtException {
    try {
      session.close();
    } finally {
      tokenizer.close();
    }
  }
}
