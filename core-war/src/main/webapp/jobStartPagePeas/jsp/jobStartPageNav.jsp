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
<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>

<fmt:setLocale value="${sessionScope['SilverSessionController'].favoriteLanguage}"/>
<view:setBundle bundle="${requestScope.resources.multilangBundle}"/>

<c:set var="startSpaceId" value="${requestScope.CurrentSpaceId}"/>
<c:set var="startSubSpaceId" value="${requestScope.CurrentSubSpaceId}"/>

<fmt:message var="spacesLabel" key="GML.spaces"/>

<%@ page import="org.silverpeas.web.jobstartpage.NavBarJsonEncoder" %>
<%@ include file="check.jsp" %>
<adminTags:refreshSpaceNavigation/>

<view:script src="/jobStartPagePeas/jsp/javascript/vuejs/admin-navigation.js"/>

<div class="intfdcolor">
  <span class="treeview-label">${spacesLabel}</span>
</div>
<c:set var="initialNavigation" value="<%=NavBarJsonEncoder.with(jobStartPageSC).encode()%>"/>
<div id="admin-navigation" data-navigation="<c:out value='${initialNavigation}'/>">
  <admin-navigation v-on:api="apiAvailable"></admin-navigation>
</div>
<script type="text/javascript">
  function jumpToSpace(spaceId) {
    spAdminWindow.loadSpace(spaceId);
  }

  function jumpToSubSpace(spaceId) {
    spAdminWindow.loadSubSpace(spaceId);
  }

  function jumpToComponent(componentId) {
    spAdminWindow.loadComponent(componentId);
  }

  window.adminApp = SpVue.createApp({
    data : function() {
      return {
        api : undefined
      }
    },
    methods: {
      apiAvailable: function (api) {
        this.api = api;
        const startSpaceId = '${startSpaceId}';
        const startSubSpaceId = '${startSubSpaceId}';
        setTimeout(function (){
          if (startSubSpaceId) {
            jumpToSubSpace(startSubSpaceId);
          } else if (startSpaceId) {
            jumpToSpace(startSpaceId);
          } else {
            jumpToSpace();
          }
        }, 0);
      }
    }
  }).mount('#admin-navigation');
  spAdminLayout.getBody().getNavigation().addEventListener('json-load', function(e) {
    adminApp.api.injectData(e.detail.data);
    spProgressMessage.hide();
  }, 'jobStartPageNav');
  spAdminLayout.getBody().getNavigation().dispatchEvent('load');
</script>