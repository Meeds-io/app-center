<%@page import="org.exoplatform.social.webui.Utils"%>
<%@page import="io.meeds.appcenter.portlet.ApplicationViewerPortlet"%>
<%
  Object storedValue = request.getAttribute(ApplicationViewerPortlet.VIEWER_APPLICATION_ID);
  Long applicationId = storedValue instanceof Long ? (Long) storedValue : null;
  String elementId = (String) request.getAttribute(ApplicationViewerPortlet.VIEWER_ELEMENT_ID);
  String pageReference = (String) request.getAttribute(ApplicationViewerPortlet.VIEWER_PAGE_REFERENCE);
  String storageId = (String) request.getAttribute(ApplicationViewerPortlet.VIEWER_STORAGE_ID);
%>
<div class="VuetifyApp">
  <div
    data-app="true"
    class="v-application transparent v-application--is-ltr theme--light"
    id="<%=elementId%>">
  </div>
  <script>
    window.require(['SHARED/appStandaloneViewerBundle'], app => app.initSettings(<%=Utils.toScriptString(elementId)%>, <%=applicationId%>, <%=pageReference == null ? "null" : Utils.toScriptString(pageReference)%>, <%=storageId == null ? "null" : Utils.toScriptString(storageId)%>));
  </script>
</div>
