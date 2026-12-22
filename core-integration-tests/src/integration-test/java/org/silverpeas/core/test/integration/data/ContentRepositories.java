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
package org.silverpeas.core.test.integration.data;

import org.apache.commons.io.FileUtils;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.jcr.JCRSession;
import org.silverpeas.core.util.file.FileRepositoryManager;

import javax.jcr.Node;
import javax.jcr.NodeIterator;
import javax.jcr.RepositoryException;
import javax.jcr.nodetype.NodeType;
import java.io.File;

/**
 * The repositories of the contents other than the database: the JCR repository, in which the
 * documents are referenced, and the file system, in which are stored the files of the component
 * instances and the indexes of the search engine. They are emptied after each test modifying the
 * data.
 *
 * @author mmoquillon
 */
public final class ContentRepositories {

  private ContentRepositories() {
  }

  /**
   * Empties the JCR repository, the upload directory of the component instances and the index
   * directory.
   */
  public static void clear() {
    clearJcrRepository();
    FileUtils.deleteQuietly(new File(FileRepositoryManager.getAbsolutePath("")));
    FileUtils.deleteQuietly(new File(IndexFileManager.getIndexUpLoadPath()));
  }

  /**
   * The documents of each component instance are stored under a folder node, child of the root
   * node: all these folders are removed.
   */
  private static void clearJcrRepository() {
    try (JCRSession session = JCRSession.openSystemSession()) {
      NodeIterator nodes = session.getRootNode().getNodes();
      while (nodes.hasNext()) {
        Node node = nodes.nextNode();
        if (node.getPrimaryNodeType().isNodeType(NodeType.NT_FOLDER)) {
          node.remove();
        }
      }
      session.save();
    } catch (RepositoryException e) {
      throw new IllegalStateException(e);
    }
  }
}
