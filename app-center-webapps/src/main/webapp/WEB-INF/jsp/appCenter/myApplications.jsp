<%@page import="org.apache.commons.text.StringEscapeUtils"%>
<%@ page import="javax.portlet.PortletPreferences" %>
<%@ page import="org.exoplatform.commons.utils.CommonsUtils" %>
<%@ page import="org.exoplatform.portal.localization.LocaleContextInfoUtils" %>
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
  String applicationIds = MyApplicationsSettingsService.getApplicationIds(preferences.getValue(MyApplicationsSettingsService.APPLICATION_IDS, null)).toString().replace(" ", "");
  String categoryIds = MyApplicationsSettingsService.getCategoryIds(preferences.getValue(MyApplicationsSettingsService.CATEGORY_IDS, null)).toString().replace(" ", "");
  // Each display setting is printed from its parsed value, never as stored: null when unset or invalid, the color empty
  String template = MyApplicationsSettingsService.getTemplate(preferences.getValue(MyApplicationsSettingsService.TEMPLATE, null));
  Boolean showSeeMore = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.SHOW_SEE_MORE, null));
  Boolean listInRow = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.LIST_IN_ROW, null));
  Boolean showIcon = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.SHOW_ICON, null));
  Integer iconSize = MyApplicationsSettingsService.getIconSize(preferences.getValue(MyApplicationsSettingsService.ICON_SIZE, null));
  Boolean showName = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.SHOW_NAME, null));
  String color = MyApplicationsSettingsService.getColor(preferences.getValue(MyApplicationsSettingsService.COLOR, null));
  Boolean outlined = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.OUTLINED, null));
  Boolean compact = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.COMPACT, null));
  String radius = MyApplicationsSettingsService.getRadius(preferences.getValue(MyApplicationsSettingsService.RADIUS, null));
  Boolean appColors = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.APP_COLORS, null));
  String namePosition = MyApplicationsSettingsService.getNamePosition(preferences.getValue(MyApplicationsSettingsService.NAME_POSITION, null));
  Boolean transparent = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.TRANSPARENT, null));
  Boolean border = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.BORDER, null));
  Boolean hoverAnimation = MyApplicationsSettingsService.getDisplayFlag(preferences.getValue(MyApplicationsSettingsService.HOVER_ANIMATION, null));
  String hoverEffect = MyApplicationsSettingsService.getHoverEffect(preferences.getValue(MyApplicationsSettingsService.HOVER_EFFECT, null));
  String hAlign = MyApplicationsSettingsService.getAlignment(preferences.getValue(MyApplicationsSettingsService.H_ALIGN, null));
  String vAlign = MyApplicationsSettingsService.getAlignment(preferences.getValue(MyApplicationsSettingsService.V_ALIGN, null));
  String headerTitle = CommonsUtils.getService(TranslationService.class).getTranslationLabelOrDefault(objectType,
          settingName, fieldName, LocaleContextInfoUtils.getUserLocale(request.getRemoteUser()));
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
        outlined: <%=outlined%>,
        compact: <%=compact%>,
        radius: <%=scriptString(radius)%>,
        appColors: <%=appColors%>,
        namePosition: <%=scriptString(namePosition)%>,
        transparent: <%=transparent%>,
        border: <%=border%>,
        hoverAnimation: <%=hoverAnimation%>,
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
