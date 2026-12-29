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
package org.silverpeas.core.node.coordinates.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.node.coordinates.model.Coordinate;
import org.silverpeas.core.node.coordinates.model.CoordinatePK;
import org.silverpeas.core.node.coordinates.model.CoordinatePoint;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the coordinates of the contributions on the axis of the classification
 * plan, from the service down to their persistence. A coordinate is a set of points, each of them
 * being a node of an axis; the leaf points are the most precise ones.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("coordinates-data-set.sql")
class CoordinatesServiceIT {

  private static final String INSTANCE_ID = "kmax888";
  private static final String OTHER_INSTANCE_ID = "kmax1144";
  private static final List<String> POINTS_OF_THE_OTHER_INSTANCE =
      List.of("1-1603-0-1-kmax1144", "1-1604-1-1-kmax1144", "1-1612-1-2-kmax1144",
          "2-1603-0-1-kmax1144", "2-1604-1-1-kmax1144", "2-1612-0-2-kmax1144",
          "2-1613-1-2-kmax1144");

  private CoordinatesService service;
  private final CoordinatePK pk = new CoordinatePK(null, null, INSTANCE_ID);

  @BeforeEach
  void getTheService() {
    service = ServiceProvider.getService(CoordinatesService.class);
  }

  @Test
  void getTheCoordinatesByTheirFatherIds() {
    assertThat(service.getCoordinatesByFatherIds(List.of(1060), pk),
        containsInAnyOrder("1", "2"));
  }

  @Test
  void getTheCoordinatesByTheirFatherPaths() {
    assertThat(service.getCoordinatesByFatherPaths(List.of("/0/1/1060"), pk),
        containsInAnyOrder("1", "2"));
  }

  @Test
  void getTheCoordinateIdsOfANode() {
    assertThat(service.getCoordinateIdsByNodeId(pk, "1060"), containsInAnyOrder("1", "2"));
    assertThat(service.getCoordinateIdsByNodeId(pk, "1061"), contains("3"));
  }

  @Test
  void getTheLeafPointsOfCoordinates() {
    List<Coordinate> coordinates = service.getCoordinatesByCoordinateIds(List.of("1", "2"), pk);

    assertThat(leafPointsOf(coordinates), containsInAnyOrder("1:1060,1064", "2:1058,1060"));
  }

  @Test
  void addACoordinate() throws SQLException {
    CoordinatePoint point1 = new CoordinatePoint(1, 1000, false);
    point1.setOrder(1);
    CoordinatePoint point2 = new CoordinatePoint(2, 2000, true);
    point2.setOrder(2);

    int coordinateId = service.addCoordinate(pk, List.of(point1, point2));

    assertThat(coordinateId, not(in(List.of(1, 2, 3))));
    assertThat(storedPoints(), hasItems(coordinateId + "-1000-0-1-kmax888",
        coordinateId + "-2000-1-2-kmax888"));
    assertThat(storedPoints(), hasSize(19));
  }

  @Test
  void addAPointToAllTheCoordinatesOfAComponentInstance() throws SQLException {
    service.addPointToAllCoordinates(pk, new CoordinatePoint(-1, 1000, false));

    assertThat(storedPoints(), hasItems("1-1000-0-3-kmax888", "2-1000-0-3-kmax888",
        "3-1000-0-3-kmax888"));
    assertThat(storedPoints(), hasSize(20));
  }

  @Test
  void deleteCoordinates() throws SQLException {
    service.deleteCoordinates(pk, List.of("1", "2"));

    assertThat(leafPointsOf(service.getCoordinatesByCoordinateIds(List.of("1", "2"), pk)),
        containsInAnyOrder("1:", "2:"));
    assertThat(storedPoints(), containsInAnyOrder(concat(POINTS_OF_THE_OTHER_INSTANCE,
        "3-1057-0-1-kmax888", "3-1058-1-2-kmax888", "3-1061-1-1-kmax888")));
  }

  @Test
  void deleteTheCoordinatesHavingSomePoints() throws SQLException {
    service.deleteCoordinatesByPoints(pk, List.of("1064", "1060", "1058"));

    assertThat(storedPoints(), containsInAnyOrder(concat(POINTS_OF_THE_OTHER_INSTANCE,
        "1-1057-0-1-kmax888", "2-1057-0-1-kmax888", "3-1057-0-1-kmax888",
        "3-1061-1-1-kmax888")));
  }

  @Test
  void deleteTheCoordinatesOfAComponentInstance() throws SQLException {
    ServiceProvider.getService(DefaultCoordinatesService.class).delete(INSTANCE_ID);

    assertThat(storedPoints(), containsInAnyOrder(POINTS_OF_THE_OTHER_INSTANCE.toArray()));
    assertThat(service.getCoordinateIdsByNodeId(new CoordinatePK(null, null, OTHER_INSTANCE_ID),
        "1604"), containsInAnyOrder("1", "2"));
  }

  @SuppressWarnings("unchecked")
  private static List<String> leafPointsOf(Collection<Coordinate> coordinates) {
    return coordinates.stream()
        .map(c -> c.getCoordinateId() + ":" +
            ((Collection<CoordinatePoint>) c.getCoordinatePoints()).stream()
                .map(p -> String.valueOf(p.getNodeId()))
                .sorted()
                .collect(Collectors.joining(",")))
        .toList();
  }

  private static Object[] concat(List<String> points, String... otherPoints) {
    return Stream.concat(points.stream(), Arrays.stream(otherPoints))
        .toArray();
  }

  private static List<String> storedPoints() throws SQLException {
    return JdbcSqlQuery.select(
            "coordinatesId, nodeId, coordinatesLeaf, coordinatesDisplayOrder, instanceId")
        .from("SB_Coordinates_Coordinates")
        .execute(r -> String.join("-", r.getString(1), r.getString(2), r.getString(3),
            r.getString(4), r.getString(5)));
  }
}
