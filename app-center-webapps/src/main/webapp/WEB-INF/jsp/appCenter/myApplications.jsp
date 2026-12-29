<%@page import="org.apache.commons.text.StringEscapeUtils"%>
<%@ page import="java.util.HashMap" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%@ page import="javax.portlet.PortletPreferences" %>
<%@ page import="org.exoplatform.commons.utils.CommonsUtils" %>
<%@ page import="org.exoplatform.portal.application.PortalRequestContext" %>
<%@ page import="org.exoplatform.portal.localization.LocaleContextInfoUtils" %>
<%@ page import="org.exoplatform.web.PortalHttpServletResponseWrapper" %>
<%@ page import="io.meeds.social.translation.service.TranslationService" %>
<%@ page import="io.meeds.appcenter.service.MyApplicationsSettingsService" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects/>
<portlet:actionURL var="saveSettingsUrl" />
<%!
  // a value printed into the init block below as a single-quoted string literal, null as null:
  // myApplicationsService.js#isRenderedWithSettings reads the block back with single quotes
  private static String scriptString(Object value) {
    return value == null ? "null" : "'" + StringEscapeUtils.escapeEcmaScript(String.valueOf(value)).replace("<", "\\u003c") + "'";
  }
%>
<%
  String objectType = "myApplicationsPortlet";
  String fieldName  = "headerTitle";
  Object settingNameParam = request.getAttribute("settingName");
  String settingName = (settingNameParam instanceof String[]) ? ((String[]) settingNameParam)[0]
          : (String) settingNameParam;
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  boolean allowHide = Boolean.TRUE.equals(request.getAttribute("allowHide"));
  boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));

  PortletPreferences preferences = renderRequest.getPreferences();
  int maxAppsToList = Integer.parseInt(preferences.getValue("maxAppsToList", "4"));
  boolean showHeader = Boolean.parseBoolean(preferences.getValue("showHeader", "true"));
  String listingMode = MyApplicationsSettingsService.getListingMode(preferences.getValue(MyApplicationsSettingsService.LISTING_MODE, null));
  String selectionMode = MyApplicationsSettingsService.getSelectionMode(preferences.getValue(MyApplicationsSettingsService.SELECTION_MODE, null));
  List<Long> listedApplicationIds = MyApplicationsSettingsService.getApplicationIds(preferences.getValue(MyApplicationsSettingsService.APPLICATION_IDS, null));
  List<Long> listedCategoryIds = MyApplicationsSettingsService.getCategoryIds(preferences.getValue(MyApplicationsSettingsService.CATEGORY_IDS, null));
  String applicationIds = listedApplicationIds.toString().replace(" ", "");
  String categoryIds = listedCategoryIds.toString().replace(" ", "");
  // Each display setting is printed as the service reads it, never as stored: null without a template
  Map<String, String> storedDisplay = new HashMap<>();
  for (String setting : preferences.getMap().keySet()) {
    storedDisplay.put(setting, preferences.getValue(setting, null));
  }
  String template = MyApplicationsSettingsService.getTemplate(storedDisplay.get(MyApplicationsSettingsService.TEMPLATE));
  Map<String, Object> display = template == null ? Map.of() : MyApplicationsSettingsService.getDisplaySettings(storedDisplay);
  Object showSeeMore = display.get(MyApplicationsSettingsService.SHOW_SEE_MORE);
  Object listInRow = display.get(MyApplicationsSettingsService.LIST_IN_ROW);
  Object showIcon = display.get(MyApplicationsSettingsService.SHOW_ICON);
  Object iconSize = display.get(MyApplicationsSettingsService.ICON_SIZE);
  Object showName = display.get(MyApplicationsSettingsService.SHOW_NAME);
  Object color = display.get(MyApplicationsSettingsService.COLOR);
  Object style = display.get(MyApplicationsSettingsService.STYLE);
  Object radius = display.get(MyApplicationsSettingsService.RADIUS);
  Object appColors = display.get(MyApplicationsSettingsService.APP_COLORS);
  Object namePosition = display.get(MyApplicationsSettingsService.NAME_POSITION);
  Object border = display.get(MyApplicationsSettingsService.BORDER);
  Object hoverEffect = display.get(MyApplicationsSettingsService.HOVER_EFFECT);
  Object hAlign = display.get(MyApplicationsSettingsService.H_ALIGN);
  Object vAlign = display.get(MyApplicationsSettingsService.V_ALIGN);
  String headerTitle = CommonsUtils.getService(TranslationService.class).getTranslationLabelOrDefault(objectType,
          settingName, fieldName, LocaleContextInfoUtils.getUserLocale(request.getRemoteUser()));
  // The browser asks the portlet's list while the scripts load, and uses its answer only for the exact address that the
  // page asks
  String listAddress = MyApplicationsSettingsService.getListAddress(settingName, listingMode, selectionMode, maxAppsToList,
          listedApplicationIds, listedCategoryIds);
  if (request.getRemoteUser() != null && listAddress != null) {
    PortalHttpServletResponseWrapper responseWrapper = (PortalHttpServletResponseWrapper) PortalRequestContext.getCurrentInstance().getResponse();
    responseWrapper.addHeader("Link", "<" + listAddress + ">; rel=preload; as=fetch; crossorigin=use-credentials", false);
  }
  // One mount point per window: several Shortcuts portlets can share a page
  String appId = "myApplications" + renderRequest.getWindowID();
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=StringEscapeUtils.escapeHtml4(appId)%>">
    <%-- myApplicationsService.js#isRenderedWithSettings parses this init block to confirm a save: keep settingName first and one "key: value," per line, a list printed as [a,b] --%>
    <script type="text/javascript">
      require(['PORTLET/app-center/AppCenterMyApplicationsPortlet'], app => app.init(<%=scriptString(appId)%>, {
        settingName: <%=scriptString(settingName)%>,
        maxAppsToList: <%=scriptString(maxAppsToList)%>,
        listingMode: <%=scriptString(listingMode)%>,
        selectionMode: <%=scriptString(selectionMode)%>,
        applicationIds: <%=applicationIds%>,
        categoryIds: <%=categoryIds%>,
        showHeader: <%=showHeader%>,
        template: <%=scriptString(template)%>,
        showSeeMore: <%=showSeeMore%>,
        listInRow: <%=listInRow%>,
        showIcon: <%=showIcon%>,
        iconSize: <%=iconSize%>,
        showName: <%=showName%>,
        color: <%=scriptString(color)%>,
        style: <%=scriptString(style)%>,
        radius: <%=scriptString(radius)%>,
        appColors: <%=appColors%>,
        namePosition: <%=scriptString(namePosition)%>,
        border: <%=border%>,
        hoverEffect: <%=scriptString(hoverEffect)%>,
        hAlign: <%=scriptString(hAlign)%>,
        vAlign: <%=scriptString(vAlign)%>,
        headerTitle: <%=scriptString(headerTitle)%>,
        canEdit: <%=canEdit%>,
        allowHide: <%=allowHide%>,
        hidden: <%=hidden%>,
        saveSettingsUrl: <%=scriptString(saveSettingsUrl)%>
      }));
    </script>
  </div>
</div>
