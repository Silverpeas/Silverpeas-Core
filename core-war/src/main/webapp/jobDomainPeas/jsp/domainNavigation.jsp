<%--

    Copyright (C) 2000 - 2026 Silverpeas

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation, either version 3 of the
    License, or (at your option) any later version.

    As a special exception to the terms and conditions of version 3.0 of
    the GPL, you may redistribute this Program in connection with Free/Libre
    Open Source Software ("FLOSS") applications as described in Silverpeas's
    FLOSS exception.  You should have received a copy of the text describing
    the FLOSS exception, and it is also available here:
    "https://www.silverpeas.org/legal/floss_exception.html"

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.

--%>
<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.Map" %>
<%@ page import="org.silverpeas.core.admin.domain.driver.ldapdriver.LDAPDriver" %>
<%@ page import="org.silverpeas.core.admin.domain.driver.sqldriver.SQLDriver" %>
<%@ page import="org.silverpeas.core.admin.domain.driver.scimdriver.SCIMDriver" %>
<%@ page import="org.silverpeas.core.admin.domain.driver.googledriver.GoogleDriver" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>

<fmt:setLocale value="${sessionScope['SilverSessionController'].favoriteLanguage}"/>
<view:setBundle bundle="${requestScope.resources.multilangBundle}"/>
<view:setBundle bundle="${requestScope.resources.iconsBundle}" var="icons"/>

<fmt:message var="domainsLabel" key="JDP.domains"/>
<fmt:message var="mixedDomainLabel" key="JDP.domainMixt"/>
<fmt:message var="groupIconUrl" key="JDP.group" bundle="${icons}"/>
<c:url var="groupIconUrl" value="${groupIconUrl}"/>
<fmt:message var="synchronizedGroupIconUrl" key="JDP.groupSynchronized" bundle="${icons}"/>
<c:url var="synchronizedGroupIconUrl" value="${synchronizedGroupIconUrl}"/>
<c:set var="domainTypeKeys" value="<%=Map.of(
    LDAPDriver.class.getName(), "JDP.domainType.ldap",
    SQLDriver.class.getName(), "JDP.localDomain",
    SCIMDriver.class.getName(), "JDP.domainType.scim",
    GoogleDriver.class.getName(), "JDP.domainType.google")%>"/>
<fmt:message var="groupLabel" key="GML.groupe"/>

<c:set var="allDomains" value="${requestScope.allDomains}"/>
<jsp:useBean id="allDomains" type="java.util.List<org.silverpeas.core.admin.domain.model.Domain>"/>
<c:set var="currentDomainId" value=""/>
<c:if test="${requestScope.CurrentDomain != null}">
  <c:set var="currentDomainId" value="${requestScope.CurrentDomain.id}"/>
</c:if>
<c:set var="domainRootGroups" value="${requestScope.domainRootGroups}"/>
<c:set var="appRootGroups" value="${requestScope.appRootGroups}"/>
<jsp:useBean id="domainRootGroups" type="org.silverpeas.core.admin.user.model.Group[]"/>
<jsp:useBean id="appRootGroups" type="org.silverpeas.core.admin.user.model.Group[]"/>

<%@ include file="check.jsp" %>

<script type="text/javascript">
  function viewGroup(groupId) {
    spAdminWindow.loadGroup(groupId);
  }

  function refreshCurrentLevel() {
    spAdminLayout.getBody().getNavigation().load(webContext + "/RjobDomainPeas/jsp/domainRefreshCurrentLevel");
  }
</script>
<div class="intfdcolor">
  <span class="domains-label">${domainsLabel} : </span>
</div>
<nav class="admin-navigation" aria-label="${domainsLabel}">
  <ul id="admin-domain-list" class="admin-navigation-list">
    <c:forEach var="domain" items="${allDomains}">
      <c:set var="domainName" value="${domain.mixedOne ? mixedDomainLabel : domain.name}"/>
      <li>
        <button type="button" class="admin-navigation-row" data-domain-id="<c:out value='${domain.id}'/>"
            aria-current="${domain.id eq currentDomainId}">
          <span>
            <c:out value="${domainName}"/>
            <c:set var="domainTypeKey" value="${domainTypeKeys[domain.driverClassName]}"/>
            <c:if test="${not empty domainTypeKey}">
              <small><fmt:message key="${domainTypeKey}"/></small>
            </c:if>
          </span>
        </button>
      </li>
    </c:forEach>
  </ul>
</nav>
<view:script src="/jobDomainPeas/js/domain-navigation.js"/>
<c:if test="${fn:length(domainRootGroups) > 0}">
  <div class="intfdcolor51 domain-group-list">
    <c:forEach var="group" items="${domainRootGroups}">
      <img class="GroupIcon" src="${group.synchronized ? synchronizedGroupIconUrl : groupIconUrl}" alt="${groupLabel}" title="${groupLabel}"/>
      &nbsp;<button type="button" class="link" onclick="viewGroup('${group.id}');">${silfn:escapeHtml(group.name).concat(' (').concat(group.totalUsersCount).concat(')')}</button><br/>
    </c:forEach>
  </div>
</c:if>
<c:if test="${fn:length(appRootGroups) > 0}">
    <c:if test="${fn:length(domainRootGroups) > 0}">
     <hr/>
    </c:if>
    <div class="intfdcolor51 domain-group-list">
        <c:forEach var="group" items="${appRootGroups}">
            <img class="GroupIcon" src="${groupIconUrl}" alt="${groupLabel}" title="${groupLabel}"/>
            &nbsp;<button type="button" class="link" onclick="viewGroup('${group.id}');">${silfn:escapeHtml(group.name).concat(' (').concat(group.totalUsersCount).concat(')')}</button><br/>
        </c:forEach>
    </div>
</c:if>
<script type="text/javascript">
  spAdminLayout.getBody().getNavigation().dispatchEvent('load');
</script>