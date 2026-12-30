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

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The scripts creating the database of Silverpeas for H2, as run at the installation of
 * Silverpeas. They are read from the migration descriptors of the modules of Silverpeas
 * ({@code modules/*.xml}, whatever their name, as with the migration tool of Silverpeas): for
 * each module, the scripts of its current version, found in {@code db/h2/<module>/<version>/}.
 * The modules are taken by their order, then by their name; the modules without order come last.
 * <p>
 * The scripts are split into the ones creating the schema (tables, constraints, indexes) and the
 * ones initializing the reference data ({@code init*.sql}): the latter have to be loaded again
 * each time the database is emptied. The variables they refer to ({@code ${NAME}}) are replaced
 * by the given values.
 * </p>
 *
 * @author mmoquillon
 */
public final class ProductionDatabaseScripts {

  private static final int UNORDERED = Integer.MAX_VALUE;
  private static final String MIGRATION_NS = "http://silverpeas.org/xml/ns/migration";
  private static final String DATABASE = "h2";
  private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Z_]+)}");

  private final List<SqlScript> schemaScripts;
  private final List<SqlScript> referenceDataScripts;

  private ProductionDatabaseScripts(List<SqlScript> schemaScripts,
      List<SqlScript> referenceDataScripts) {
    this.schemaScripts = schemaScripts;
    this.referenceDataScripts = referenceDataScripts;
  }

  /**
   * Reads the scripts from the specified migrations directory.
   *
   * @param migrations the directory of the migrations of Silverpeas, with the {@code modules}
   * and the {@code db} directories.
   * @param variables the values of the variables referred to by the scripts.
   * @return the scripts creating the database.
   * @throws IllegalStateException if a script isn't an SQL one or if it refers to a variable
   * without value.
   */
  public static ProductionDatabaseScripts from(Path migrations, Map<String, String> variables) {
    List<SqlScript> scripts = readModules(migrations).stream()
        .sorted(Comparator.comparingInt(Module::order).thenComparing(Module::name))
        .flatMap(module -> module.scripts().stream()
            .map(script -> read(migrations, module, script, variables)))
        .toList();
    return new ProductionDatabaseScripts(
        scripts.stream().filter(s -> !isReferenceData(s)).toList(),
        scripts.stream().filter(ProductionDatabaseScripts::isReferenceData).toList());
  }

  /**
   * Gets the scripts creating the schema of the database: tables, constraints and indexes.
   *
   * @return the schema scripts, in the order they have to be run.
   */
  public List<SqlScript> getSchemaScripts() {
    return schemaScripts;
  }

  /**
   * Gets the scripts inserting the reference data: access levels, default domains,
   * administrator, notification channels, ...
   *
   * @return the reference data scripts, in the order they have to be run.
   */
  public List<SqlScript> getReferenceDataScripts() {
    return referenceDataScripts;
  }

  private static boolean isReferenceData(SqlScript script) {
    return Path.of(script.path()).getFileName().toString().startsWith("init");
  }

  private static SqlScript read(Path migrations, Module module, String script,
      Map<String, String> variables) {
    String path = module.name() + "/" + module.version() + "/" + script;
    try {
      String content =
          Files.readString(migrations.resolve("db").resolve(DATABASE).resolve(path),
              StandardCharsets.UTF_8);
      return SqlScript.parse(path, replaceVariables(path, content, variables));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String replaceVariables(String path, String content,
      Map<String, String> variables) {
    Matcher matcher = VARIABLE.matcher(content);
    return matcher.replaceAll(match -> {
      String value = variables.get(match.group(1));
      if (value == null) {
        throw new IllegalStateException("No value for the variable " + match.group() + " in " +
            path);
      }
      return Matcher.quoteReplacement(value);
    });
  }

  private static List<Module> readModules(Path migrations) {
    try (Stream<Path> descriptors = Files.list(migrations.resolve("modules"))) {
      DocumentBuilder parser = newParser();
      return descriptors
          .filter(p -> p.getFileName().toString().endsWith(".xml"))
          .map(p -> readModule(parser, p))
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static Module readModule(DocumentBuilder parser, Path descriptor) {
    try {
      Document document = parser.parse(descriptor.toFile());
      Element migration = document.getDocumentElement();
      Element current = (Element) migration.getElementsByTagNameNS(MIGRATION_NS, "current").item(0);
      NodeList scripts = current.getElementsByTagNameNS(MIGRATION_NS, "script");
      List<String> names = IntStream.range(0, scripts.getLength())
          .mapToObj(i -> (Element) scripts.item(i))
          .map(script -> sqlScriptName(descriptor, script))
          .toList();
      return new Module(migration.getAttribute("module"), orderOf(migration),
          current.getAttribute("version"), names);
    } catch (SAXException | IOException e) {
      throw new IllegalStateException("Invalid migration descriptor " + descriptor, e);
    }
  }

  /**
   * The order of a module among the others. As at the installation of Silverpeas, a module
   * without order, as the ones of the components, comes after all the ordered modules.
   */
  private static int orderOf(Element migration) {
    String order = migration.getAttribute("order");
    return order.isBlank() ? UNORDERED : Integer.parseInt(order);
  }

  private static String sqlScriptName(Path descriptor, Element script) {
    if (!"sql".equals(script.getAttribute("type"))) {
      throw new IllegalStateException("Script other than SQL in " + descriptor + ": " +
          script.getAttribute("name"));
    }
    return script.getAttribute("name");
  }

  private static DocumentBuilder newParser() {
    try {
      // the parser of the JDK, and not any other one found in the classpath
      DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultNSInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      return factory.newDocumentBuilder();
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException(e);
    }
  }

  private record Module(String name, int order, String version, List<String> scripts) {
  }
}
