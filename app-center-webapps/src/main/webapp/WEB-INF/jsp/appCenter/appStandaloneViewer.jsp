<%@page import="org.exoplatform.social.webui.Utils"%>
<%@page import="io.meeds.appcenter.portlet.ApplicationViewerPortlet"%>
<%
  Object storedValue = request.getAttribute(ApplicationViewerPortlet.VIEWER_APPLICATION_ID);
  Long applicationId = storedValue instanceof Long ? (Long) storedValue : null;
  String elementId = (String) request.getAttribute(ApplicationViewerPortlet.VIEWER_ELEMENT_ID);
%>
<div class="VuetifyApp">
  <div data-app="true" class="v-application v-application--is-ltr theme--light" id="<%=elementId%>"></div>
  <script>
    window.require(['SHARED/appStandaloneViewerBundle'], app => app.init(<%=applicationId%>, <%=Utils.toScriptString(elementId)%>));
  </script>
</div>
