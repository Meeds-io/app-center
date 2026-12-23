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

import static io.meeds.social.portlet.CMSPortlet.NAME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletContext;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.PortletRequestDispatcher;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.portal.UIPortal;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.webui.Utils;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;
import io.meeds.appcenter.service.ApplicationCenterService;
import io.meeds.appcenter.service.MyApplicationsCopyService;
import io.meeds.appcenter.service.MyApplicationsSettingsService;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.hidden.service.HiddenApplicationService.WindowWrite;

@ExtendWith(MockitoExtension.class)
class MyApplicationsPortletTest {

  private static final String                 SETTING_TYPE       = MyApplicationsSettingsService.SETTING_TYPE;

  private static final String                 VIEW_PATH          = "/html/myApplications.html";

  private static final String                 STORAGE_ID         = "12";

  private static final String                 PAGE_REFERENCE     = "portal::dw::home";

  private static final long                   SPACE_ID           = 3L;

  private static final String                 VIEWER_IDENTITY_ID = "7";

  private static final String                 USERNAME           = "john";

  private static final String                 SECTION_DRAFT_PAGE = "portal::global::section_draft_7_john";

  private static final String                 PAYLOAD            = "{\"applications\":[{\"id\":1}]}";

  /** A site rendered with its own layout, as any site that is not displayed */
  private static final SiteKey                REQUESTED_SITE     = SiteKey.portal("public");

  @Mock
  private MyApplicationsSettingsService       settingsService;

  @Mock
  private WindowKindService                   windowKindService;

  @Mock
  private CMSService                          cmsService;

  @Mock
  private MyApplicationsCopyService           copyService;

  @Mock
  private ApplicationCenterService            applicationCenterService;

  @Mock
  private LayoutService                       layoutService;

  @Mock
  private Application                         applicationModel;

  @Mock
  private ApplicationState                    applicationState;

  @Mock
  private PortletConfig                       portletConfig;

  @Mock
  private PortletContext                      portletContext;

  @Mock
  private PortletRequestDispatcher            requestDispatcher;

  @Mock
  private RenderRequest                       renderRequest;

  @Mock
  private RenderResponse                      renderResponse;

  @Mock
  private PortletPreferences                  preferences;

  @Mock
  private PortalRequestContext                portalRequestContext;

  @Mock
  private UIPortlet                           uiPortlet;

  @Mock
  private UIPage                              uiPage;

  @Mock
  private UIPortal                            uiPortal;

  /**
   * The values of the request preferences: a value set during the render is
   * the one read afterwards in that render, as the portlet container's
   * preferences of a render request do
   */
  private final Map<String, String>           preferenceValues   = new HashMap<>();

  /** The window's preferences, as stored in the layout */
  private final Portlet                       storedPreferences  = new Portlet();

  private MockedStatic<ExoContainerContext>   containerContext;

  private MockedStatic<UIPortlet>             currentPortlet;

  private MockedStatic<Util>                  portalUtil;

  private MockedStatic<SpaceUtils>            spaceUtils;

  private MockedStatic<Utils>                 socialUtils;

  private MyApplicationsPortlet               portlet;

  @BeforeEach
  void setUp() throws Exception {
    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(() -> ExoContainerContext.getService(MyApplicationsSettingsService.class)).thenReturn(settingsService);
    containerContext.when(() -> ExoContainerContext.getService(CMSService.class)).thenReturn(cmsService);
    containerContext.when(() -> ExoContainerContext.getService(WindowKindService.class)).thenReturn(windowKindService);
    containerContext.when(() -> ExoContainerContext.getService(LayoutService.class)).thenReturn(layoutService);
    containerContext.when(() -> ExoContainerContext.getService(MyApplicationsCopyService.class)).thenReturn(copyService);
    containerContext.when(() -> ExoContainerContext.getService(ApplicationCenterService.class)).thenReturn(applicationCenterService);
    lenient().when(copyService.getOrStoreSettingName(anyString(), any()))
             .thenAnswer(invocation -> invocation.<Supplier<String>> getArgument(1).get());
    currentPortlet = mockStatic(UIPortlet.class);
    currentPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(uiPortlet);
    portalUtil = mockStatic(Util.class);
    portalUtil.when(Util::getUIPage).thenReturn(uiPage);
    portalUtil.when(Util::getUIPortal).thenReturn(uiPortal);
    portalUtil.when(Util::getPortalRequestContext).thenReturn(portalRequestContext);
    Space space = new Space();
    space.setId(SPACE_ID);
    spaceUtils = mockStatic(SpaceUtils.class);
    spaceUtils.when(SpaceUtils::getSpaceByContext).thenReturn(space);
    socialUtils = mockStatic(Utils.class);
    socialUtils.when(Utils::getViewerIdentityId).thenReturn(VIEWER_IDENTITY_ID);

    lenient().when(portletConfig.getInitParameter("portlet-view-dispatched-file-path")).thenReturn(VIEW_PATH);
    lenient().when(portletConfig.getPortletContext()).thenReturn(portletContext);
    lenient().when(portletContext.getRequestDispatcher(VIEW_PATH)).thenReturn(requestDispatcher);
    lenient().when(renderRequest.getPreferences()).thenReturn(preferences);
    lenient().when(preferences.getValue(anyString(), any()))
             .thenAnswer(invocation -> preferenceValues.getOrDefault(invocation.getArgument(0), invocation.getArgument(1)));
    lenient().doAnswer(invocation -> preferenceValues.put(invocation.getArgument(0), invocation.getArgument(1)))
             .when(preferences)
             .setValue(anyString(), anyString());
    lenient().when(uiPortlet.getStorageId()).thenReturn(STORAGE_ID);
    lenient().when(uiPage.getPageId()).thenReturn(PAGE_REFERENCE);
    lenient().when(layoutService.getApplicationModel(STORAGE_ID)).thenReturn(applicationModel);
    lenient().when(applicationModel.getState()).thenReturn(applicationState);
    lenient().when(layoutService.load(applicationState)).thenReturn(storedPreferences);
    lenient().when(windowKindService.getContextSpaceId(anyString(), anyString())).thenReturn(SPACE_ID);
    lenient().when(windowKindService.getSettingPageReference(anyString(), anyString(), any()))
             .thenAnswer(invocation -> invocation.getArgument(1));
    lenient().when(portalRequestContext.getSiteKey()).thenReturn(REQUESTED_SITE);
    lenient().when(portalRequestContext.getPortalConfig()).thenReturn(new PortalConfig());
    lenient().when(portalRequestContext.getMetaPortal()).thenReturn("meeds");
    // The kind a generated name is marked with, as WindowKindServiceImpl reads it
    lenient().when(windowKindService.getWindowKind(anyString())).thenAnswer(invocation -> {
      String name = invocation.getArgument(0);
      if (name.contains("-site-")) {
        return WindowKind.SITE_LAYOUT;
      } else if (name.contains("-sdraft-")) {
        return WindowKind.SECTION_TEMPLATE_DRAFT;
      }
      return WindowKind.PAGE;
    });

    portlet = new MyApplicationsPortlet();
    portlet.init(portletConfig);
  }

  @AfterEach
  void tearDown() {
    ConversationState.setCurrent(null);
    socialUtils.close();
    spaceUtils.close();
    portalUtil.close();
    currentPortlet.close();
    containerContext.close();
  }

  /**
   * Fails the mutant marking the name of a window without a storage id, as a
   * window of a configured shared layout: CMSPortlet generates it
   */
  @Test
  void generateRandomIdOfAWindowWithoutStorageIdLeavesTheNameToCMSPortlet() {
    givenASharedLayoutWindow();
    when(uiPortlet.getStorageId()).thenReturn(null);

    String name = portlet.generateRandomId();

    verify(windowKindService, never()).generateSettingName(any(), any());
    assertTrue(name.startsWith("Untitled-"));
    assertFalse(name.contains("-shared-"));
  }

  @Test
  void generateRandomIdGeneratesANameNoSettingHolds() {
    givenASiteLayoutWindow();
    String takenName = "Untitled-12-site-" + UUID.randomUUID();
    String freeName = "Untitled-12-site-" + UUID.randomUUID();
    when(windowKindService.generateSettingName(STORAGE_ID, WindowKind.SITE_LAYOUT)).thenReturn(takenName, freeName);
    when(cmsService.isSettingNameExists(SETTING_TYPE, takenName)).thenReturn(true);

    assertEquals(freeName, portlet.generateRandomId());
  }

  @Test
  void generateRandomIdOutsideAWindowGeneratesAnUnmarkedName() {
    currentPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(null);

    assertTrue(portlet.generateRandomId().startsWith("Untitled--"));
    verify(windowKindService, never()).generateSettingName(any(), any());
  }

  /**
   * CMSPortlet names a window it renders with no name: fails the mutant
   * generating the name here, which two first renders of a copy would do
   * twice, each with its own view of the window
   */
  @Test
  void generateRandomIdNamesTheWindowFromItsCommittedPreferences() {
    givenAPageWindow();
    when(copyService.getOrStoreSettingName(eq(STORAGE_ID), any())).thenReturn("Untitled-12-other");

    assertEquals("Untitled-12-other", portlet.generateRandomId());
    verify(windowKindService, never()).generateSettingName(any(), any());
  }

  @Test
  void generateRandomIdOnASectionTemplateDraftPageMarksTheTemplate() {
    givenASectionTemplateDraftWindow();
    String name = "Untitled-12-sdraft-7-" + UUID.randomUUID();
    when(windowKindService.generateSectionTemplateDraftSettingName(STORAGE_ID, 7L)).thenReturn(name);

    assertEquals(name, portlet.generateRandomId());
    verify(windowKindService, never()).generateSettingName(any(), any());
  }

  /**
   * CMSPortlet's own write loads the window as the render first read it:
   * fails the mutant writing through it, which restores what another render
   * committed since
   */
  @Test
  void savePreferenceWritesOverTheCommittedPreferences() {
    givenAPageWindow();

    portlet.savePreference(NAME, "Untitled-12-a");

    verify(copyService).saveWindowPreference(STORAGE_ID, NAME, "Untitled-12-a");
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

  /**
   * Fails the mutant recording the page CMSPortlet hands over, cut at
   * _draft_, which names neither the template nor the administrator whose
   * earlier sessions the window cleans up
   */
  @Test
  void saveSettingNameRecordsTheSectionTemplateDraftPageUncut() throws Exception {
    givenASectionTemplateDraftWindow();
    String name = "Untitled-12-sdraft-7-" + UUID.randomUUID();
    when(windowKindService.getContextSpaceId(name, SECTION_DRAFT_PAGE)).thenReturn(0L);

    portlet.saveSettingName(name, "portal::global::section", SPACE_ID);

    verify(cmsService).saveSettingName(SETTING_TYPE, name, SECTION_DRAFT_PAGE, 0L, Long.parseLong(VIEWER_IDENTITY_ID));
  }

  @Test
  void setViewRequestAttributesConsumesTheCopyAndRendersTheListItGot() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    preferenceValues.put("data.init", PAYLOAD);
    when(copyService.consumeWindowCopy(STORAGE_ID, name)).thenReturn(Map.of(MyApplicationsSettingsService.APPLICATION_IDS,
                                                                            "41,2",
                                                                            "data.init",
                                                                            ""));

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    assertEquals("41,2", preferenceValues.get(MyApplicationsSettingsService.APPLICATION_IDS));
    assertEquals("", preferenceValues.get("data.init"));
  }

  /**
   * Consumption runs at each render until it succeeds, not at the name's
   * initialization only: fails the mutant skipping a window already named,
   * whose payload a failed first attempt would leave for good
   */
  @Test
  void setViewRequestAttributesConsumesTheCopyOfAWindowNamedBefore() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    preferenceValues.put("data.init", PAYLOAD);
    when(cmsService.isSettingNameExists(SETTING_TYPE, name)).thenReturn(true);

    portlet.doView(renderRequest, renderResponse);

    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
    verify(cmsService, never()).saveSettingName(any(), any(), any(), anyLong(), anyLong());
  }

  @Test
  void setViewRequestAttributesOfAWindowCarryingNothingConsumesNothing() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService, never()).consumeWindowCopy(any(), any());
  }

  /**
   * The site layout editor renders the draft site: fails the mutant dropping
   * the draft site test, where a window would create applications in the
   * draft
   */
  @Test
  void setViewRequestAttributesConsumesNothingOnADraftSite() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    preferenceValues.put("data.init", PAYLOAD);
    when(portalRequestContext.isDraftSite()).thenReturn(true);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService, never()).consumeWindowCopy(any(), any());
  }

  /**
   * Fails the mutant letting a failed consumption fail the render, and the
   * mutant changing the list when another render is consuming the window
   */
  @Test
  void setViewRequestAttributesRendersTheListAsItIsWhenNothingIsConsumed() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    preferenceValues.put("data.init", PAYLOAD);
    preferenceValues.put(MyApplicationsSettingsService.APPLICATION_IDS, "1,2");
    when(copyService.consumeWindowCopy(STORAGE_ID, name)).thenReturn(null)
                                                         .thenThrow(new IllegalStateException("database unreachable"));

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);
    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    assertEquals("1,2", preferenceValues.get(MyApplicationsSettingsService.APPLICATION_IDS));
    assertEquals(PAYLOAD, preferenceValues.get("data.init"));
  }

  @Test
  void postSettingInitOfASectionTemplateDraftWindowDeletesTheEarlierSessionsLeftovers() throws Exception {
    givenASectionTemplateDraftWindow();
    String name = "Untitled-12-sdraft-7-" + UUID.randomUUID();
    givenTheWindows(uiPage, window(STORAGE_ID, name), window("13", null));

    portlet.postSettingInit(preferences, name);

    verify(applicationCenterService).deleteSectionTemplateDraftLeftovers(name, SECTION_DRAFT_PAGE, List.of(STORAGE_ID, "13"));
  }

  @Test
  void postSettingInitOfAPageWindowDeletesNothing() {
    givenAPageWindow();

    portlet.postSettingInit(preferences, "Untitled-12-" + UUID.randomUUID());

    verify(applicationCenterService, never()).deleteSectionTemplateDraftLeftovers(any(), any(), any());
  }

  /**
   * Fails the mutant letting a failed cleanup fail the render, after which
   * the window's name is initialized and the cleanup never runs again
   */
  @Test
  void postSettingInitGoesOnWhenTheLeftoversCannotBeDeleted() throws Exception {
    givenASectionTemplateDraftWindow();
    String name = "Untitled-12-sdraft-7-" + UUID.randomUUID();
    givenTheWindows(uiPage, window(STORAGE_ID, name));
    doThrow(new IllegalStateException("database unreachable")).when(applicationCenterService)
                                                               .deleteSectionTemplateDraftLeftovers(any(), any(), any());

    portlet.postSettingInit(preferences, name);

    verify(applicationCenterService).deleteSectionTemplateDraftLeftovers(any(), any(), any());
  }

  /**
   * Fails the mutants recording, or taking the space of, the page CMSPortlet
   * hands over instead of the reference of the window's setting, and the
   * mutant taking a site-layout window for a shared-layout one
   */
  @Test
  void saveSettingNameRecordsTheReferenceAndTheSpaceOfTheWindowContext() throws Exception {
    givenASiteLayoutWindow();
    String name = "Untitled-12-site-" + UUID.randomUUID();
    when(windowKindService.getSettingPageReference(name, "portal::global::profile", REQUESTED_SITE)).thenReturn("portal::meeds::profile");
    when(windowKindService.getContextSpaceId(name, "portal::meeds::profile")).thenReturn(0L);

    portlet.saveSettingName(name, "portal::global::profile", SPACE_ID);

    verify(cmsService).saveSettingName(SETTING_TYPE, name, "portal::meeds::profile", 0L, Long.parseLong(VIEWER_IDENTITY_ID));
  }

  /**
   * A window of a configured shared layout has no storage id, so no generated
   * name to tell its kind: fails the mutant recording the page of its first
   * render, whose right and space its settings and applications would take
   */
  @Test
  void saveSettingNameRecordsTheSharedLayoutReferenceForAWindowOfASharedLayout() throws Exception {
    givenASharedLayoutWindow();
    String name = "shared-shortcuts";
    when(windowKindService.getContextSpaceId(name, MyApplicationsSettingsService.SHARED_LAYOUT_REFERENCE)).thenReturn(0L);

    portlet.saveSettingName(name, PAGE_REFERENCE, SPACE_ID);

    verify(cmsService).saveSettingName(SETTING_TYPE,
                                       name,
                                       MyApplicationsSettingsService.SHARED_LAYOUT_REFERENCE,
                                       0L,
                                       Long.parseLong(VIEWER_IDENTITY_ID));
  }

  /**
   * Fails the mutant dropping the draft site test of canEdit: the site layout
   * editor renders the draft site, where the settings drawer is not offered
   */
  @Test
  void canEditIsRefusedOnADraftSite() {
    Identity identity = new Identity(USERNAME);
    when(settingsService.canEditSettings("name", USERNAME)).thenReturn(true);

    assertTrue(portlet.canEdit("name", identity));
    when(portalRequestContext.isDraftSite()).thenReturn(true);
    assertFalse(portlet.canEdit("name", identity));
  }

  @Test
  void setViewRequestAttributesCopiesALegacyHeaderTitleOnce() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    preferenceValues.put("applicationId", "4242");

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(settingsService).copyHeaderTitle("4242", name);
    verify(copyService).saveWindowPreference(STORAGE_ID, "applicationId", "");
  }

  @Test
  void processActionStoresTheSettingsTheUserMayWrite() throws Exception {
    ActionRequest request = actionRequest(Map.of(MyApplicationsSettingsService.LISTING_MODE, "SELECTED"));
    PortletPreferences actionPreferences = request.getPreferences();
    when(settingsService.getSettingsToStore("Untitled-12-name", USERNAME, Map.of(MyApplicationsSettingsService.LISTING_MODE, "SELECTED")))
                                                                                                                         .thenReturn(Map.of(MyApplicationsSettingsService.LISTING_MODE,
                                                                                                                                            "SELECTED"));

    portlet.processAction(request, mock(ActionResponse.class));

    verifyTheWindowSaved(actionPreferences, Map.of(MyApplicationsSettingsService.LISTING_MODE, "SELECTED", "data.init", ""));
    verify(settingsService, never()).saveHideAllowed(any(), any(), anyBoolean(), any());
  }

  /**
   * Fails the mutant letting a window with no storage id, as one of a
   * configured shared layout, take settings the portal would never save
   */
  @Test
  void processActionIsRefusedOnAWindowNeverSaved() throws Exception {
    ActionRequest request = actionRequest(Map.of(MyApplicationsSettingsService.LISTING_MODE, "SELECTED"));
    when(uiPortlet.getStorageId()).thenReturn(" ");

    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    verify(settingsService, never()).getSettingsToStore(any(), any(), any());
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

  @Test
  void processActionRefusesTheSettingsTheServiceRefuses() throws Exception {
    ActionRequest request = actionRequest(Map.of());
    PortletPreferences actionPreferences = request.getPreferences();
    doThrow(new IllegalAccessException("not allowed")).when(settingsService).getSettingsToStore(any(), any(), any());
    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));

    doThrow(new IllegalArgumentException("refused")).when(settingsService).getSettingsToStore(any(), any(), any());
    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    verify(actionPreferences, never()).store();
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

  /**
   * Fails the mutant writing the window outside the hiding option's
   * transaction, and the mutant staging the settings on the action's
   * preferences, which the portal stores after that transaction committed
   */
  @Test
  void processActionSavesTheHidingOptionWithTheSettings() throws Exception {
    Map<String, String> parameters = Map.of(MyApplicationsSettingsService.ALLOW_HIDE, "false");
    ActionRequest request = actionRequest(parameters);
    when(settingsService.getSettingsToStore("Untitled-12-name", USERNAME, parameters)).thenReturn(Map.of(MyApplicationsSettingsService.LISTING_MODE,
                                                                                                         "ALL"));
    runTheWindowWrite();

    portlet.processAction(request, mock(ActionResponse.class));

    verify(settingsService).saveHideAllowed(eq("Untitled-12-name"), eq(USERNAME), eq(false), any());
    verifyTheWindowSaved(request.getPreferences(), Map.of(MyApplicationsSettingsService.LISTING_MODE, "ALL", "data.init", ""));
  }

  @Test
  void processActionStagesNoSettingWhenTheHidingOptionIsRefused() throws Exception {
    Map<String, String> parameters = Map.of(MyApplicationsSettingsService.ALLOW_HIDE, "true");
    ActionRequest request = actionRequest(parameters);
    PortletPreferences actionPreferences = request.getPreferences();
    when(settingsService.getSettingsToStore("Untitled-12-name", USERNAME, parameters)).thenReturn(Map.of());
    doThrow(new IllegalAccessException("not allowed")).when(settingsService).saveHideAllowed(any(), any(), anyBoolean(), any());

    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    verify(actionPreferences, never()).store();
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

  /**
   * The window is written by the hiding service, inside its transaction:
   * fails the mutant writing it before or after that call
   */
  @Test
  void processActionWritesTheWindowOnlyInsideTheHidingTransaction() throws Exception {
    Map<String, String> parameters = Map.of(MyApplicationsSettingsService.ALLOW_HIDE, "true");
    ActionRequest request = actionRequest(parameters);
    when(settingsService.getSettingsToStore("Untitled-12-name", USERNAME, parameters)).thenReturn(Map.of());

    portlet.processAction(request, mock(ActionResponse.class));

    verify(settingsService).saveHideAllowed(eq("Untitled-12-name"), eq(USERNAME), eq(true), any());
    verify(layoutService, never()).save(any(ApplicationState.class), any(Portlet.class));
  }

  /**
   * Fails the mutant swallowing a failed window write, which would leave the
   * hiding option saved without the settings drawn with it
   */
  @Test
  void processActionFailsWithTheWindowWrite() throws Exception {
    Map<String, String> parameters = Map.of(MyApplicationsSettingsService.ALLOW_HIDE, "true");
    ActionRequest request = actionRequest(parameters);
    when(settingsService.getSettingsToStore("Untitled-12-name", USERNAME, parameters)).thenReturn(Map.of());
    runTheWindowWrite();
    doThrow(new IllegalStateException("database unreachable")).when(layoutService)
                                                               .save(any(ApplicationState.class), any(Portlet.class));

    assertThrows(IllegalStateException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
  }

  /**
   * Fails the mutant dropping the draft site test of processAction
   */
  @Test
  void processActionIsRefusedOnADraftSite() throws Exception {
    ActionRequest request = actionRequest(Map.of(MyApplicationsSettingsService.LISTING_MODE, "SELECTED"));
    PortletPreferences actionPreferences = request.getPreferences();
    when(portalRequestContext.isDraftSite()).thenReturn(true);

    assertThrows(PortletException.class, () -> portlet.processAction(request, mock(ActionResponse.class)));
    verify(settingsService, never()).getSettingsToStore(any(), any(), any());
    verify(actionPreferences, never()).store();
  }

  @Test
  void canEditIsRefusedOnAWindowNeverSaved() {
    Identity identity = new Identity(USERNAME);
    lenient().when(settingsService.canEditSettings("name", USERNAME)).thenReturn(true);
    when(uiPortlet.getStorageId()).thenReturn(null);

    assertFalse(portlet.canEdit("name", identity));
    currentPortlet.when(UIPortlet::getCurrentUIPortlet).thenReturn(null);
    assertFalse(portlet.canEdit("name", identity));
  }

  /**
   * Fails the mutant telling the hiding option of a block the viewer cannot
   * see: a name written by hand may record another page's block
   */
  @Test
  void setViewRequestAttributesTellsNoHidingToAViewerWhoCannotSeeTheBlock() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    when(renderRequest.getRemoteUser()).thenReturn(USERNAME);
    when(settingsService.isHideAllowed(name, USERNAME)).thenReturn(false);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(renderRequest).setAttribute(MyApplicationsSettingsService.ALLOW_HIDE, false);
    verify(renderRequest).setAttribute("hidden", false);
    verify(settingsService, never()).isHideAllowed(name);
    verify(settingsService, never()).isHidden(any(), any());
  }

  @Test
  void setViewRequestAttributesTellsTheHidingOfAViewerWhoSeesTheBlock() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    when(renderRequest.getRemoteUser()).thenReturn(USERNAME);
    when(settingsService.isHideAllowed(name, USERNAME)).thenReturn(true);
    when(settingsService.isHidden(name, USERNAME)).thenReturn(true);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(renderRequest).setAttribute(MyApplicationsSettingsService.ALLOW_HIDE, true);
    verify(renderRequest).setAttribute("hidden", true);
  }

  /**
   * Fails the mutant importing a copy into a setting another page records:
   * a name written by hand would overwrite that page's block
   */
  @Test
  void setViewRequestAttributesImportsNoCopyIntoTheSettingOfAnotherPage() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    givenTheSettingRecords(name, "portal::dw::other");
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService, never()).consumeWindowCopy(any(), any());
    verify(copyService).saveWindowPreference(STORAGE_ID, "data.init", "");
    assertEquals("", preferenceValues.get("data.init"));
  }

  /**
   * A page's draft renders the window of its page: fails the mutant comparing
   * the draft page itself with the page its setting records
   */
  @Test
  void setViewRequestAttributesImportsTheCopyOnTheDraftOfItsPage() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    when(uiPage.getPageId()).thenReturn(PAGE_REFERENCE + "_draft_x");
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
  }

  /**
   * A site-layout window records a page of its site, any page: fails the
   * mutant comparing the pages, and the mutant comparing nothing
   */
  @Test
  void setViewRequestAttributesImportsTheCopyIntoTheSettingOfItsSiteLayoutOnly() throws Exception {
    givenASiteLayoutWindow();
    String name = givenTheWindowCarries("Untitled-12-site-" + UUID.randomUUID());
    when(windowKindService.getSettingPageReference(name, PAGE_REFERENCE, REQUESTED_SITE)).thenReturn("portal::public::home");
    givenTheSettingRecords(name, "portal::public::profile");
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);
    verify(copyService).consumeWindowCopy(STORAGE_ID, name);

    givenTheSettingRecords(name, "portal::other::profile");
    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);
    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
    assertEquals("", preferenceValues.get("data.init"));
  }

  /**
   * A site template's layout holds its own site-layout windows: fails the
   * mutant refusing a site whose type is not portal
   */
  @Test
  void setViewRequestAttributesImportsTheCopyIntoTheSettingOfATemplatesLayout() throws Exception {
    givenASiteLayoutWindow();
    SiteKey template = new SiteKey(SiteType.PORTAL_TEMPLATE, "foo");
    when(portalRequestContext.getSiteKey()).thenReturn(template);
    String name = givenTheWindowCarries("Untitled-12-site-" + UUID.randomUUID());
    when(windowKindService.getSettingPageReference(name, PAGE_REFERENCE, template)).thenReturn(new PageKey(template, "home").format());
    givenTheSettingRecords(name, new PageKey(template, "profile").format());
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
  }

  /**
   * A setting saved on a site's draft names the draft site: fails the mutant
   * comparing the draft site with the published one
   */
  @Test
  void setViewRequestAttributesImportsTheCopyIntoTheSettingOfTheDraftOfItsSite() throws Exception {
    givenASiteLayoutWindow();
    String name = givenTheWindowCarries("Untitled-12-site-" + UUID.randomUUID());
    when(windowKindService.getSettingPageReference(name, PAGE_REFERENCE, REQUESTED_SITE)).thenReturn("portal::public::home");
    givenTheSettingRecords(name, new PageKey(new SiteKey(SiteType.DRAFT, "portal_public_draft_mary"), "home").format());
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
  }

  /**
   * The former key's title is not part of the copy: a list copied on 7.2
   * keeps its source's name, which records another page, and its title.
   * Fails the mutant moving it only to a setting of the window's own place
   */
  @Test
  void setViewRequestAttributesMovesTheLegacyHeaderTitleOfAListCopiedOn72() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-" + UUID.randomUUID());
    givenTheSettingRecords(name, "portal::dw::other");
    preferenceValues.put("applicationId", "4242");

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(settingsService).copyHeaderTitle("4242", name);
    verify(copyService).saveWindowPreference(STORAGE_ID, "applicationId", "");
  }

  /**
   * A page window naming a site-layout block first rendered on that same
   * page: fails the mutant comparing the place only
   */
  @Test
  void setViewRequestAttributesImportsNoCopyIntoASettingOfAnotherKind() throws Exception {
    givenAPageWindow();
    String name = givenTheWindowCarries("Untitled-12-site-" + UUID.randomUUID());
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService, never()).consumeWindowCopy(any(), any());
    assertEquals("", preferenceValues.get("data.init"));
  }

  /**
   * A section-template draft window records its draft page itself: fails the
   * mutant comparing it with the page cut at _draft_
   */
  @Test
  void setViewRequestAttributesImportsTheCopyOfASectionTemplateDraftWindow() throws Exception {
    givenASectionTemplateDraftWindow();
    String name = givenTheWindowCarries("Untitled-12-sdraft-7-" + UUID.randomUUID());
    givenTheSettingRecords(name, SECTION_DRAFT_PAGE);
    preferenceValues.put("data.init", PAYLOAD);

    portlet.setViewRequestAttributes(name, renderRequest, renderResponse);

    verify(copyService).consumeWindowCopy(STORAGE_ID, name);
  }

  private void givenASectionTemplateDraftWindow() {
    givenAPageWindow();
    lenient().when(uiPage.getPageId()).thenReturn(SECTION_DRAFT_PAGE);
    lenient().when(windowKindService.getSectionTemplateId(SECTION_DRAFT_PAGE)).thenReturn(7L);
  }

  private void givenAPageWindow() {
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(uiPage);
    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
  }

  private void givenASiteLayoutWindow() {
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(null);
    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(uiPortal);
  }

  private void givenASharedLayoutWindow() {
    lenient().when(uiPortlet.getAncestorOfType(UIPage.class)).thenReturn(null);
    lenient().when(uiPortlet.getAncestorOfType(UIPortal.class)).thenReturn(null);
  }

  private String givenTheWindowCarries(String name) {
    preferenceValues.put(NAME, name);
    givenTheSettingRecords(name, PAGE_REFERENCE);
    return name;
  }

  private void givenTheSettingRecords(String name, String pageReference) {
    lenient().when(settingsService.getSetting(name)).thenReturn(new CMSSetting(SETTING_TYPE, name, pageReference, 0L));
  }

  private void runTheWindowWrite() throws Exception {
    doAnswer(invocation -> {
      invocation.<WindowWrite<?>> getArgument(3).write();
      return null;
    }).when(settingsService).saveHideAllowed(any(), any(), anyBoolean(), any());
  }

  private void verifyTheWindowSaved(PortletPreferences actionPreferences, Map<String, String> values) throws Exception {
    verify(layoutService).save(applicationState, storedPreferences);
    values.forEach((key, value) -> assertEquals(value, storedPreferences.getValue(key), key));
    verify(actionPreferences, never()).setValue(anyString(), anyString());
    verify(actionPreferences, never()).store();
    // The settings and Allow hiding are saved in one transaction: no preference is written on its own
    verify(copyService, never()).saveWindowPreference(any(), any(), any());
  }

  private void givenTheWindows(org.exoplatform.webui.core.UIContainer container, UIPortlet... windows) {
    doAnswer(invocation -> {
      Collections.addAll(invocation.<List<UIPortlet>> getArgument(0), windows);
      return null;
    }).when(container).findComponentOfType(any(), eq(UIPortlet.class));
  }

  private UIPortlet window(String storageId, String name) throws Exception {
    UIPortlet window = mock(UIPortlet.class);
    lenient().when(window.getStorageId()).thenReturn(storageId);
    Portlet windowPreferences = new Portlet();
    if (name != null) {
      windowPreferences.setValue(NAME, name);
    }
    lenient().when(window.getPreferences()).thenReturn(windowPreferences);
    return window;
  }

  private ActionRequest actionRequest(Map<String, String> parameters) throws Exception {
    ConversationState.setCurrent(new ConversationState(new Identity(USERNAME)));
    ActionRequest request = mock(ActionRequest.class);
    PortletPreferences actionPreferences = mock(PortletPreferences.class);
    lenient().when(request.getPreferences()).thenReturn(actionPreferences);
    lenient().when(actionPreferences.getValue(NAME, null)).thenReturn("Untitled-12-name");
    lenient().when(request.getParameterNames()).thenReturn(Collections.enumeration(parameters.keySet()));
    lenient().when(request.getParameter(anyString())).thenAnswer(invocation -> parameters.get(invocation.getArgument(0)));
    return request;
  }

}
