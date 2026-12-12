<%--
  ~ Copyright (C) 2000 - 2026 Silverpeas
  ~
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU Affero General Public License as
  ~ published by the Free Software Foundation, either version 3 of the
  ~ License, or (at your option) any later version.
  ~
  ~ As a special exception to the terms and conditions of version 3.0 of
  ~ the GPL, you may redistribute this Program in connection with Free/Libre
  ~ Open Source Software ("FLOSS") applications as described in Silverpeas's
  ~ FLOSS exception.  You should have received a copy of the text describing
  ~ the FLOSS exception, and it is also available here:
  ~ "https://www.silverpeas.org/legal/floss_exception.html"
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU Affero General Public License for more details.
  ~
  ~ You should have received a copy of the GNU Affero General Public License
  ~ along with this program.  If not, see <https://www.gnu.org/licenses/>.
  --%>

<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>

<fmt:setLocale value="${sessionScope['SilverSessionController'].favoriteLanguage}"/>
<view:setBundle basename="org.silverpeas.jobStartPagePeas.multilang.jobStartPagePeasBundle"/>
<fmt:message var="backLabel" key="GML.back"/>
<fmt:message var="spacesLabel" key="GML.spaces"/>
<fmt:message var="noSpacesLabel" key="JSPP.noSpaces"/>
<c:url var="componentIcons" value="/util/icons/component"/>

<silverpeas-component-template name="root">
  <nav v-if="navigation" ref="panel" class="admin-navigation" aria-label="${spacesLabel}">
    <div v-if="currentSpace" class="admin-navigation-space-header">
      <button type="button" class="admin-navigation-row admin-navigation-up"
          aria-label="${backLabel}" title="${backLabel}" v-on:click="goBack"></button>
      <button type="button" ref="currentSpaceControl" class="admin-navigation-row admin-navigation-current-space"
          v-bind:aria-current="navigation.currentApplication ? null : 'true'"
          v-on:click="openSpace(currentSpace)">
        <span>{{ currentSpace.label }}</span>
      </button>
    </div>
    <ul class="admin-navigation-list">
      <li v-for="space in visibleSpaces" v-bind:key="space.id">
        <button type="button" class="admin-navigation-row" v-on:click="openSpace(space)">
          <span>{{ space.label }}</span>
        </button>
      </li>
    </ul>
    <p v-if="!currentSpace && !visibleSpaces.length" class="admin-navigation-empty">${noSpacesLabel}</p>
    <template v-if="currentSpace && navigation.applications.length">
      <ul class="admin-navigation-list">
        <li v-for="application in navigation.applications" v-bind:key="application.id">
          <button type="button" class="admin-navigation-row admin-navigation-application"
              v-bind:aria-current="navigation.currentApplication?.id === application.id ? 'true' : null"
              v-on:click="openApplication(application)">
            <img v-bind:src="'${componentIcons}/' + application.name + 'Small.gif'" alt=""/>
            <span>{{ application.label }}</span>
          </button>
        </li>
      </ul>
    </template>
  </nav>
</silverpeas-component-template>
