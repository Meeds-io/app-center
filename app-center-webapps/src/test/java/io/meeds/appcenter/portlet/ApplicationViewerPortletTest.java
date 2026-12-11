/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.appcenter.portlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import javax.portlet.PortletConfig;
import javax.portlet.PortletContext;
import javax.portlet.PortletPreferences;
import javax.portlet.PortletRequestDispatcher;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.util.Util;

import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class ApplicationViewerPortletTest {

  private static final Path         JSP_FOLDER     = Path.of("src/main/webapp/WEB-INF/jsp/appCenter");

  private static final String       VIEW_PATH      = "/WEB-INF/jsp/appCenter/appStandaloneViewer.jsp";

  private static final String       EDIT_PATH      = "/WEB-INF/jsp/appCenter/appStandaloneViewerEdit.jsp";

  private static final String       WINDOW_ID      = "portal#global:/app-viewer/AppCenterStandaloneViewer/42";

  private static final String       STORAGE_ID     = "42";

  private static final String       PAGE_REFERENCE = "portal::global::app-viewer";

  @Mock
  private PortletConfig             portletConfig;

  @Mock
  private PortletContext            portletContext;

  @Mock
  private PortletRequestDispatcher  requestDispatcher;

  @Mock
  private RenderRequest             renderRequest;

  @Mock
  private RenderResponse            renderResponse;

  @Mock
  private PortletPreferences        preferences;

  @Mock
  private PortalRequestContext      portalRequestContext;

  @Mock
  private HttpServletRequest        httpRequest;

  @Mock
  private Page                      page;

  @Mock
  private UIPortlet                 uiPortlet;

  private Map<String, Object>       attributes     = new HashMap<>();

  private MockedStatic<Util>        portalUtil;

  private MockedStatic<UIPortlet>   currentPortlet;

  private ApplicationViewerPortlet  portlet;

  @BeforeEach
  void setUp() throws Exception {
    portalUtil = mockStatic(Util.class);
    portalUtil.when(Util::getPortalRequestContext).thenReturn(portalRequestContext);
    currentPortlet = mockStatic(UIPortlet.class);
    currentPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(uiPortlet);

    lenient().when(portletConfig.getInitParameter("portlet-view-dispatched-file-path")).thenReturn(VIEW_PATH);
    lenient().when(portletConfig.getInitParameter("portlet-edit-dispatched-file-path")).thenReturn(EDIT_PATH);
    lenient().when(portletConfig.getPortletContext()).thenReturn(portletContext);
    lenient().when(portletContext.getRequestDispatcher(VIEW_PATH)).thenReturn(requestDispatcher);
    lenient().when(portletContext.getRequestDispatcher(EDIT_PATH)).thenReturn(requestDispatcher);
    lenient().when(renderRequest.getPreferences()).thenReturn(preferences);
    lenient().when(renderRequest.getWindowID()).thenReturn(WINDOW_ID);
    lenient().doAnswer(invocation -> attributes.put(invocation.getArgument(0), invocation.getArgument(1)))
             .when(renderRequest)
             .setAttribute(anyString(), any());
    lenient().when(portalRequestContext.getRequest()).thenReturn(httpRequest);
    lenient().when(portalRequestContext.getPage()).thenReturn(page);
    lenient().when(page.getPageKey()).thenReturn(PageKey.parse(PAGE_REFERENCE));
    lenient().when(uiPortlet.getStorageId()).thenReturn(STORAGE_ID);

    portlet = new ApplicationViewerPortlet();
    portlet.init(portletConfig);
  }

  @AfterEach
  void tearDown() {
    currentPortlet.close();
    portalUtil.close();
  }

  @Test
  void aPositiveNumberIsAnApplicationId() {
    assertEquals("12", ApplicationViewerPortlet.toApplicationId("12"));
    assertEquals("7", ApplicationViewerPortlet.toApplicationId("007"));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = { "", " ", "0", "-5", "abc", "12'", "12 ", "1e3", "10\"</script>", "99999999999999999999" })
  void anyOtherValueIsNoApplicationId(String value) {
    assertNull(ApplicationViewerPortlet.toApplicationId(value));
  }

  @Test
  void theStoredApplicationWinsOverTheAddressedOne() {
    assertEquals("5", ApplicationViewerPortlet.getApplicationId("5", "12"));
    assertFalse(ApplicationViewerPortlet.isAddressed("5", "12"));
  }

  @Test
  void theAddressedApplicationIsShownWhenNoneIsStored() {
    assertEquals("12", ApplicationViewerPortlet.getApplicationId(null, "12"));
    assertTrue(ApplicationViewerPortlet.isAddressed(null, "12"));
    // a cleared or invalid setting is no setting
    assertEquals("12", ApplicationViewerPortlet.getApplicationId("", "12"));
    assertTrue(ApplicationViewerPortlet.isAddressed("", "12"));
    assertEquals("12", ApplicationViewerPortlet.getApplicationId("<script>", "12"));
  }

  @Test
  void noApplicationIsShownWhenNoneIsStoredNorAddressed() {
    assertNull(ApplicationViewerPortlet.getApplicationId(null, null));
    assertNull(ApplicationViewerPortlet.getApplicationId("", "abc"));
    assertFalse(ApplicationViewerPortlet.isAddressed(null, null));
    assertFalse(ApplicationViewerPortlet.isAddressed("", "abc"));
  }

  @Test
  void theElementIdKeepsOnlyWhatASelectorAccepts() {
    assertEquals("appStandaloneViewerportalglobalapp-viewerAppCenterStandaloneViewer42",
                 ApplicationViewerPortlet.getElementId("appStandaloneViewer", WINDOW_ID));
    assertEquals("appStandaloneViewer", ApplicationViewerPortlet.getElementId("appStandaloneViewer", null));
    assertEquals("appStandaloneViewerab", ApplicationViewerPortlet.getElementId("appStandaloneViewer", "a\"<b>"));
  }

  @Test
  void theEditDispatchedPathIsMandatory() {
    when(portletConfig.getInitParameter("portlet-edit-dispatched-file-path")).thenReturn(null);
    ApplicationViewerPortlet viewerPortlet = new ApplicationViewerPortlet();
    assertThrows(IllegalStateException.class, () -> viewerPortlet.init(portletConfig));
  }

  @Test
  void theViewShowsTheStoredApplication() throws Exception {
    when(preferences.getValue("applicationId", null)).thenReturn("5");
    when(httpRequest.getParameter("applicationId")).thenReturn("12");

    portlet.doView(renderRequest, renderResponse);

    assertEquals("5", attributes.get(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));
    assertEquals(Boolean.FALSE, attributes.get(ApplicationViewerPortlet.VIEWER_ADDRESSED));
    assertEquals("appStandaloneViewerportalglobalapp-viewerAppCenterStandaloneViewer42",
                 attributes.get(ApplicationViewerPortlet.VIEWER_ELEMENT_ID));
    verify(portletContext).getRequestDispatcher(VIEW_PATH);
    verify(requestDispatcher).include(renderRequest, renderResponse);
  }

  @Test
  void theViewShowsTheAddressedApplicationWhenNoneIsStored() throws Exception {
    when(httpRequest.getParameter("applicationId")).thenReturn("12");

    portlet.doView(renderRequest, renderResponse);

    assertEquals("12", attributes.get(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));
    assertEquals(Boolean.TRUE, attributes.get(ApplicationViewerPortlet.VIEWER_ADDRESSED));
    verify(requestDispatcher).include(renderRequest, renderResponse);
  }

  @Test
  void theEditFormReceivesTheStoredApplicationAndTheWindowItWrites() throws Exception {
    when(preferences.getValue("applicationId", null)).thenReturn("5");

    portlet.doEdit(renderRequest, renderResponse);

    assertEquals("5", attributes.get(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));
    assertEquals(PAGE_REFERENCE, attributes.get(ApplicationViewerPortlet.VIEWER_PAGE_REFERENCE));
    assertEquals(STORAGE_ID, attributes.get(ApplicationViewerPortlet.VIEWER_STORAGE_ID));
    assertEquals("appStandaloneViewerSettingsportalglobalapp-viewerAppCenterStandaloneViewer42",
                 attributes.get(ApplicationViewerPortlet.VIEWER_ELEMENT_ID));
    verify(portletContext).getRequestDispatcher(EDIT_PATH);
    verify(requestDispatcher).include(renderRequest, renderResponse);
  }

  @Test
  void theEditFormReceivesNoInvalidStoredValue() throws Exception {
    when(preferences.getValue("applicationId", null)).thenReturn("5\"</script>");

    portlet.doEdit(renderRequest, renderResponse);

    assertNull(attributes.get(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));
  }

  @Test
  void theViewsPrintOnlyAValidatedApplicationId() throws Exception {
    String view = read("appStandaloneViewer.jsp");
    assertTrue(view.contains("String applicationId = ApplicationViewerPortlet.toApplicationId((String) request.getAttribute(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));"));
    assertTrue(view.contains("app.init(<%=applicationId%>, <%=Utils.toScriptString(elementId)%>, <%=addressed%>)"));
    assertTrue(view.contains("boolean addressed = Boolean.TRUE.equals(request.getAttribute(ApplicationViewerPortlet.VIEWER_ADDRESSED));"));
    assertFalse(view.contains("getParameter("));
    String edit = read("appStandaloneViewerEdit.jsp");
    assertTrue(edit.contains("String applicationId = ApplicationViewerPortlet.toApplicationId((String) request.getAttribute(ApplicationViewerPortlet.VIEWER_APPLICATION_ID));"));
    assertTrue(edit.contains("app.initSettings(<%=Utils.toScriptString(elementId)%>, <%=applicationId%>,"));
  }

  @Test
  void onlyAnAddressedApplicationIsShownWithNoApplicationFrame() throws Exception {
    String view = read("appStandaloneViewer.jsp");
    int condition = view.indexOf("<% if (addressed) { %>");
    int frameRemoval = view.indexOf("classList?.add?.('no-layout-style')");
    int conditionEnd = view.indexOf("<% } %>");
    assertTrue(condition > 0);
    assertTrue(condition < frameRemoval && frameRemoval < conditionEnd);
    assertEquals(1, view.split("no-layout-style", -1).length - 1);
  }

  /**
   * The layout editor offers the form of a portlet that supports the EDIT mode,
   * and applies its styles to a portlet that does not opt out of them
   */
  @Test
  void theViewerIsEditableAndStyledInTheLayoutEditor() throws Exception {
    String descriptor = Files.readString(Path.of("src/main/webapp/WEB-INF/portlet.xml"), StandardCharsets.UTF_8);
    int start = descriptor.indexOf("<portlet-name>AppCenterStandaloneViewer</portlet-name>");
    String viewer = descriptor.substring(start, descriptor.indexOf("</portlet>", start));
    assertTrue(viewer.contains("<portlet-class>io.meeds.appcenter.portlet.ApplicationViewerPortlet</portlet-class>"));
    assertTrue(viewer.contains("<portlet-mode>edit</portlet-mode>"));
    assertTrue(viewer.contains("<value>" + EDIT_PATH + "</value>"));
    assertFalse(viewer.contains("no-layout-style"));
  }

  private static String read(String jspName) throws Exception {
    return Files.readString(JSP_FOLDER.resolve(jspName), StandardCharsets.UTF_8);
  }

}
