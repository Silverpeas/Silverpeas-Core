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
package org.silverpeas.core.test.integration.ldap;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.opends.messages.Message;
import org.opends.server.backends.MemoryBackend;
import org.opends.server.core.DirectoryServer;
import org.opends.server.types.DN;
import org.opends.server.types.DirectoryEnvironmentConfig;
import org.opends.server.types.LDIFImportConfig;
import org.opends.server.util.EmbeddedUtils;
import org.opends.server.util.StaticUtils;
import org.silverpeas.core.test.integration.MavenBuild;
import org.silverpeas.core.test.integration.TestExecution;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * An OpenDJ directory server embedded in the application server, listening on the port set in
 * its configuration, for the tests on the LDAP domains. Started for the first test requiring it,
 * it runs until the undeployment of the tests (see {@link EmbeddedLdapServerShutdown}): its start
 * takes several seconds. Before each test, the entries of the directory are replaced by the ones
 * of the LDIF file, so that the changes of a test don't leak into the next ones.
 * <p>
 * As any JUnit 5 extension of the integration tests, it is run on the client side too, where it
 * does nothing.
 * </p>
 * @author mmoquillon
 */
public class EmbeddedLdapServer implements BeforeEachCallback {

  private static final String BACKEND_ID = "silverpeas";
  private static MemoryBackend backend;

  private final String serverHome;
  private final String ldifFile;
  private final String baseDN;

  /**
   * Constructs an embedded LDAP server.
   * @param serverHome the path of the home directory of the server, relative to the test
   * resources.
   * @param ldifFile the path of the LDIF file with the entries of the directory, relative to the
   * test resources.
   * @param baseDN the base DN of the entries of the directory.
   */
  public EmbeddedLdapServer(String serverHome, String ldifFile, String baseDN) {
    this.serverHome = serverHome;
    this.ldifFile = ldifFile;
    this.baseDN = baseDN;
  }

  @Override
  public void beforeEach(ExtensionContext context) throws Exception {
    if (TestExecution.isInContainer(context)) {
      startIfNeeded();
      loadEntries();
    }
  }

  /**
   * Stops the server if it is running.
   */
  static synchronized void stop() {
    if (EmbeddedUtils.isRunning()) {
      EmbeddedUtils.stopServer(EmbeddedLdapServer.class.getName(), Message.EMPTY);
    }
    backend = null;
  }

  private synchronized void startIfNeeded() throws Exception {
    if (!EmbeddedUtils.isRunning()) {
      Path home = MavenBuild.getTestResourcesDirectory().resolve(serverHome);
      Files.createDirectories(home.resolve("locks"));
      Files.createDirectories(home.resolve("logs"));
      DirectoryEnvironmentConfig config = new DirectoryEnvironmentConfig();
      config.setServerRoot(home.toFile());
      config.setConfigFile(home.resolve(Path.of("config", "config.ldif")).toFile());
      config.setDisableConnectionHandlers(false);
      config.setMaintainConfigArchive(false);
      EmbeddedUtils.startServer(config);
      backend = null;
    }
  }

  private synchronized void loadEntries() throws Exception {
    DN dn = DN.decode(baseDN);
    if (backend == null) {
      backend = new MemoryBackend();
      backend.setBackendID(BACKEND_ID);
      backend.setBaseDNs(new DN[]{dn});
      backend.initializeBackend();
      DirectoryServer.registerBackend(backend);
    }
    backend.clearMemoryBackend();
    backend.addEntry(StaticUtils.createEntry(dn), null);
    Path ldif = MavenBuild.getTestResourcesDirectory().resolve(ldifFile);
    try (InputStream entries = new FileInputStream(ldif.toFile())) {
      LDIFImportConfig importConfig = new LDIFImportConfig(entries);
      importConfig.setAppendToExistingData(true);
      importConfig.setReplaceExistingEntries(true);
      importConfig.setValidateSchema(false);
      backend.importLDIF(importConfig);
    }
  }
}
