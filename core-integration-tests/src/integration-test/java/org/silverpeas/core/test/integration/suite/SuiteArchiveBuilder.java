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
package org.silverpeas.core.test.integration.suite;

import org.jboss.shrinkwrap.api.ArchivePath;
import org.jboss.shrinkwrap.api.Filter;
import org.jboss.shrinkwrap.api.GenericArchive;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.asset.EmptyAsset;
import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.jboss.shrinkwrap.api.importer.ExplodedImporter;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.jboss.shrinkwrap.api.spec.WebArchive;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Builder of the web archive deployed for all the integration tests. The archive is made up of:
 * <ul>
 *   <li>the libraries gathered by Maven in the {@code it-war-libs} directory of the build: the
 *   code under test, its runtime dependencies and the test tooling used within the container,
 *   except the libraries provided by WildFly; among them, the classes of core-war, without their
 *   persistence.xml which defines the same persistence unit as the one of the archive;</li>
 *   <li>the compiled integration tests and their resources, except those used only on the client
 *   side;</li>
 *   <li>the content of the {@code war} resource directory (web.xml, manifest, ...);</li>
 *   <li>the descriptors computed from the libraries (persistence.xml) or required by the tests
 *   (beans.xml, service providers of the Silverpeas kernel).</li>
 * </ul>
 *
 * @author mmoquillon
 */
final class SuiteArchiveBuilder {

  private static final String ARCHIVE_NAME = "silverpeas-integration-tests.war";
  private static final String LIBS_DIRECTORY = "it-war-libs";
  private static final String WAR_DIRECTORY = "war";
  private static final String CLIENT_PACKAGE_PATH = "/org/silverpeas/core/test/integration/suite/";
  private static final Set<String> CLIENT_RESOURCES = Set.of("/arquillian.xml",
      "/META-INF/services/org.jboss.arquillian.core.spi.LoadableExtension");
  /**
   * The production configuration put in the Silverpeas home of the tests: it is read from the
   * file system, not from the classpath of the archive.
   */
  private static final Set<String> SILVERPEAS_HOME_DIRECTORIES = Set.of("/properties/",
      "/resources/");
  /**
   * Prefixes of the libraries provided by WildFly. ical4j is provided by the org.mnode.ical4j
   * WildFly module (declared in the manifest) so that its JVM-global ZoneRulesProvider is
   * registered only once.
   */
  private static final List<String> LIBS_PROVIDED_BY_WILDFLY =
      List.of("resteasy", "jakarta", "javax", "hibernate", "ical4j", "h2-");
  /**
   * Prefixes of the libraries matching the ones above but not provided by WildFly: the HTML
   * provider of RESTEasy is packaged with Silverpeas, as in core-war.
   */
  private static final List<String> LIBS_NOT_PROVIDED_BY_WILDFLY = List.of("resteasy-html");
  private static final String WAR_CLASSES_LIB = "silverpeas-core-war-";
  private static final String PERSISTENCE_DESCRIPTOR = "META-INF/persistence.xml";

  private final Path testClassesDirectory;
  private final Path librariesDirectory;

  private SuiteArchiveBuilder(Path testClassesDirectory, Path librariesDirectory) {
    this.testClassesDirectory = testClassesDirectory;
    this.librariesDirectory = librariesDirectory;
  }

  /**
   * Gets a builder of the archive from the outputs of the Maven build of the integration tests:
   * the directory of the compiled tests and the one of the libraries gathered for the archive.
   *
   * @return a builder of the archive of the integration tests.
   */
  static SuiteArchiveBuilder fromMavenBuild() {
    try {
      Path testClasses = Path.of(SuiteArchiveBuilder.class.getProtectionDomain()
          .getCodeSource()
          .getLocation()
          .toURI());
      return new SuiteArchiveBuilder(testClasses, testClasses.resolveSibling(LIBS_DIRECTORY));
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Builds the archive.
   *
   * @return the web archive to deploy for the integration tests.
   */
  WebArchive build() {
    List<File> libraries = getLibraries();
    WebArchive war = ShrinkWrap.create(WebArchive.class, ARCHIVE_NAME)
        .addAsLibraries(libraries.stream()
            .filter(f -> !f.getName().startsWith(WAR_CLASSES_LIB))
            .toArray(File[]::new))
        .addAsWebInfResource(EmptyAsset.INSTANCE, "beans.xml")
        .addAsResource(new StringAsset(persistenceDescriptor(libraries)),
            "META-INF/persistence.xml")
        .addAsResource(new StringAsset("org.silverpeas.core.util.CDIContainer"),
            "META-INF/services/org.silverpeas.kernel.BeanContainer")
        .addAsResource(new StringAsset("org.silverpeas.kernel.test.TestSystemWrapper"),
            "META-INF/services/org.silverpeas.kernel.util.SystemWrapper")
        .addAsResource(
            new StringAsset("org.silverpeas.core.test.integration.TestResourcesLocation"),
            "META-INF/services/org.silverpeas.kernel.SilverpeasResourcesLocation");
    libraries.stream()
        .filter(f -> f.getName().startsWith(WAR_CLASSES_LIB))
        .map(SuiteArchiveBuilder::withoutPersistenceDescriptor)
        .forEach(war::addAsLibrary);
    war.merge(importDirectory(testClassesDirectory), "/WEB-INF/classes",
        inContainerTestFile());
    war.merge(importDirectory(testClassesDirectory.resolve(WAR_DIRECTORY)));
    return war;
  }

  private List<File> getLibraries() {
    if (!Files.isDirectory(librariesDirectory)) {
      throw new IllegalStateException("No libraries for the archive in " + librariesDirectory +
          ": run the Maven build with the integration-test profile first");
    }
    try (Stream<Path> files = Files.list(librariesDirectory)) {
      return files.filter(f -> f.getFileName().toString().endsWith(".jar"))
          .filter(f -> isNotProvidedByWildFly(f.getFileName().toString()))
          .sorted()
          .map(Path::toFile)
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JavaArchive withoutPersistenceDescriptor(File library) {
    JavaArchive archive = ShrinkWrap.createFromZipFile(JavaArchive.class, library);
    archive.delete(PERSISTENCE_DESCRIPTOR);
    return archive;
  }

  private static GenericArchive importDirectory(Path directory) {
    return ShrinkWrap.create(GenericArchive.class)
        .as(ExplodedImporter.class)
        .importDirectory(directory.toFile())
        .as(GenericArchive.class);
  }

  private static boolean isNotProvidedByWildFly(String library) {
    return LIBS_NOT_PROVIDED_BY_WILDFLY.stream().anyMatch(library::startsWith) ||
        LIBS_PROVIDED_BY_WILDFLY.stream().noneMatch(library::startsWith);
  }

  private static Filter<ArchivePath> inContainerTestFile() {
    Predicate<String> clientSide = path -> CLIENT_RESOURCES.contains(path) ||
        path.startsWith(CLIENT_PACKAGE_PATH) ||
        path.startsWith("/" + WAR_DIRECTORY + "/");
    Predicate<String> silverpeasHome = path -> SILVERPEAS_HOME_DIRECTORIES.stream()
        .anyMatch(path::startsWith);
    return path -> !clientSide.test(path.get()) && !silverpeasHome.test(path.get());
  }

  /**
   * The JPA entities are defined in the Silverpeas libraries: they have to be explicitly declared
   * as part of the persistence unit.
   */
  private static String persistenceDescriptor(List<File> libraries) {
    String jarFiles = libraries.stream()
        .map(File::getName)
        .filter(name -> name.startsWith("silverpeas-"))
        .map(name -> "    <jar-file>lib/" + name + "</jar-file>")
        .collect(Collectors.joining("\n"));
    return """
        <?xml version="1.0" encoding="UTF-8"?>
        <persistence xmlns="https://jakarta.ee/xml/ns/persistence" version="3.0">
          <persistence-unit name="silverpeas" transaction-type="JTA">
            <jta-data-source>java:/datasources/silverpeas</jta-data-source>
        %s
            <shared-cache-mode>NONE</shared-cache-mode>
            <properties>
              <property name="hibernate.show_sql" value="false"/>
              <property name="hibernate.cache.use_second_level_cache" value="false"/>
              <property name="hibernate.cache.region.factory_class"
                        value="org.hibernate.cache.internal.NoCachingRegionFactory"/>
            </properties>
          </persistence-unit>
        </persistence>
        """.formatted(jarFiles);
  }
}
