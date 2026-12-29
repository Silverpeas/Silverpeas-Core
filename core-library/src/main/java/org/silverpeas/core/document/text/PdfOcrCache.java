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

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FileUtils;
import org.silverpeas.core.util.file.FileRepositoryManager;

import org.silverpeas.core.annotation.Service;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.silverpeas.kernel.logging.SilverLogger;

/** Persistent, per-attachment text outside the downloadable workspace. */
@Service
public class PdfOcrCache {
  public PdfOcrCache() {
    this(() -> Path.of(FileRepositoryManager.getUploadPath()));
  }

  private final Supplier<Path> workspace;
  private final ReentrantLock[] locks = Stream.generate(ReentrantLock::new)
      .limit(128).toArray(ReentrantLock[]::new);
  private volatile long generation;

  PdfOcrCache(Supplier<Path> workspace) {
    this.workspace = workspace;
  }

  record Settings(List<String> options, long capacity, long timeoutNanos) {
  }

  private Path derived(Path source) {
    Path root = workspace.get().toAbsolutePath().normalize();
    Path file = source.toAbsolutePath().normalize();
    if (!file.startsWith(root) || file.equals(root) || root.getParent() == null) {
      return null;
    }
    return root.resolveSibling("derived-text").resolve(root.relativize(file));
  }

  /** Follow an attachment move without making derived data a prerequisite for the move. */
  public synchronized void move(Path source, Path destination) {
    try {
      Path from = derived(source);
      Path to = derived(destination);
      if (from == null || from.equals(to)) {
        return;
      }
      generation++;
      if (to == null) {
        FileUtils.deleteDirectory(from.toFile());
        return;
      }
      FileUtils.deleteDirectory(to.toFile());
      if (Files.isDirectory(from)) {
        Files.createDirectories(to.getParent());
        Files.move(from, to);
      }
    } catch (IOException | RuntimeException e) {
      SilverLogger.getLogger(this).warn("Unable to move derived PDF text", e);
      invalidate(source);
    }
  }

  public synchronized void invalidate(Path directory) {
    try {
      Path target = derived(directory);
      if (target != null) {
        generation++;
        FileUtils.deleteDirectory(target.toFile());
      }
    } catch (IOException | RuntimeException e) {
      SilverLogger.getLogger(this).warn("Unable to remove derived PDF text", e);
    }
  }

  String get(Path file, Settings settings, Supplier<String> extract)
      throws IOException, InterruptedException {
    Path path = file.toAbsolutePath().normalize();
    Path target = derived(path);
    if (settings.capacity() <= 0 || target == null) {
      return extract.get();
    }
    var lock = locks[Math.floorMod(path.hashCode(), locks.length)];
    if (!lock.tryLock(settings.timeoutNanos(), TimeUnit.NANOSECONDS)) {
      return null;
    }
    try {
      long epoch = generation;
      String digest = fingerprint(path);
      String key = digest + " " + DigestUtils.sha256Hex(String.join("\0", settings.options()));
      String existing = read(target, key, settings.capacity());
      if (existing != null && (!settings.options().contains("pages-v2") ||
          DocumentText.hasOrderedSections(existing))) {
        return existing;
      }
      String result = extract.get();
      // Persistence is optional. Never discard an extraction after a failed write or recheck.
      try {
        if (result != null && result.length() <= settings.capacity() &&
            digest.equals(fingerprint(path))) {
          store(target, key, result, epoch, settings.capacity());
        }
      } catch (IOException | RuntimeException e) {
        SilverLogger.getLogger(this).warn("Unable to persist derived PDF text", e);
      }
      return result;
    } finally {
      lock.unlock();
    }
  }

  private static String fingerprint(Path file) throws IOException {
    try (var input = Files.newInputStream(file)) {
      return DigestUtils.sha256Hex(input);
    }
  }

  private String read(Path target, String key, long capacity) {
    Path file = target.resolve("content.txt");
    Path meta = target.resolve("sha256");
    try {
      if (Files.isRegularFile(meta) && Files.size(meta) == 194 &&
          Files.isRegularFile(file) && Files.size(file) <= capacity) {
        String expected = Files.readString(meta);
        if (expected.startsWith(key + " ")) {
          String text = Files.readString(file);
          if (expected.equals(key + " " + DigestUtils.sha256Hex(text))) {
            return text;
          }
        }
      }
    } catch (IOException e) {
      SilverLogger.getLogger(this).warn("Unable to read derived PDF text", e);
    }
    return null;
  }

  private synchronized void store(Path target, String key, String result, long epoch, long limit)
      throws IOException {
    if (generation != epoch) {
      return;
    }
    Files.createDirectories(target);
    Path tmp = Files.createTempFile(target, "ocr", ".tmp");
    try {
      Files.writeString(tmp, result);
      if (Files.size(tmp) <= limit) {
        Files.move(tmp, target.resolve("content.txt"), StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(target.resolve("sha256"), key + " " + DigestUtils.sha256Hex(result));
      }
    } finally {
      Files.deleteIfExists(tmp);
    }
  }
}
