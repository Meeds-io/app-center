<%@page import="org.exoplatform.social.webui.Utils"%>
<%@page import="io.meeds.appcenter.portlet.ApplicationViewerPortlet"%>
<%
  String applicationId = ApplicationViewerPortlet.toApplicationId((String) request.getAttribute(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));
  boolean addressed = Boolean.TRUE.equals(request.getAttribute(ApplicationViewerPortlet.VIEWER_ADDRESSED));
  String elementId = (String) request.getAttribute(ApplicationViewerPortlet.VIEWER_ELEMENT_ID);
%>
<div class="VuetifyApp">
  <div
    data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=elementId%>">
  </div>
  <script>
<% if (addressed) { %>
    // an application the page address names, a detached one, is shown with no application frame around it
    document.currentScript?.closest?.('.PORTLET-FRAGMENT')?.classList?.add?.('no-layout-style');
<% } %>
    window.require(['SHARED/appStandaloneViewerBundle'], app => app.init(<%=applicationId%>, <%=Utils.toScriptString(elementId)%>, <%=addressed%>));
  </script>
</div>
