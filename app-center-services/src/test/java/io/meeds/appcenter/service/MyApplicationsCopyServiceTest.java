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
package io.meeds.appcenter.service;

import static io.meeds.appcenter.service.MyApplicationsCopyService.APPLICATION_ID_PREFERENCE;
import static io.meeds.appcenter.service.MyApplicationsCopyService.DATA_INIT_PREFERENCE;
import static io.meeds.appcenter.service.MyApplicationsCopyService.NAME_PREFERENCE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.LongStream;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.services.FileStorageException;

import org.apache.commons.lang3.StringUtils;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.model.Application;
import io.meeds.appcenter.model.ApplicationCopy;
import io.meeds.appcenter.model.ApplicationForm;
import io.meeds.appcenter.model.ApplicationListCopy;
import io.meeds.appcenter.model.exception.WindowPreferencesTimeoutException;
import io.meeds.appcenter.plugin.ApplicationTranslationPlugin;
import io.meeds.appcenter.storage.PortletWindow;
import io.meeds.appcenter.storage.PortletWindowStorage;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.WindowKindServiceImpl;
import io.meeds.social.translation.model.TranslationField;
import io.meeds.social.translation.service.TranslationService;
import io.meeds.social.util.JsonUtils;

@SpringBootTest(classes = { MyApplicationsCopyService.class })
@ExtendWith(MockitoExtension.class)
class MyApplicationsCopyServiceTest {

  private static final String      SETTING_NAME = "Untitled-12-1b4e28ba";

  private static final String      COPY_NAME    = "Untitled-34-2c5f39cb";

  private static final String      OTHER_NAME   = "Untitled-56-3d6a4adc";

  private static final String      USERNAME     = "john";

  private static final String      PAGE_REFERENCE = "portal::classic::homepage";

  private static final String      SITE_LAYOUT_NAME = "Untitled-34-site-2c5f39cb";

  private static final String      SHARED_LAYOUT_NAME = "Untitled-34-shared-2c5f39cb";

  private static final String      STORAGE_ID   = "34";

  private static final String      APP_TYPE     = ApplicationTranslationPlugin.APPLICATION_OBJECT_TYPE;

  private static final String      HEADER_TYPE  = MyApplicationsSettingsService.SETTING_TYPE;

  private static final String      HEADER_FIELD = MyApplicationsSettingsService.HEADER_TITLE_FIELD;

  private static final byte[]      PNG          = new byte[] { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0 };

  private static final List<String> SPACE_AUDIENCE = List.of("*:/spaces/team");

  private static final List<String> USERS_AUDIENCE = List.of("*:/platform/users");

  @MockitoBean
  private ApplicationCenterService      applicationCenterService;

  @MockitoBean
  private MyApplicationsSettingsService myApplicationsSettingsService;

  @MockitoBean
  private TranslationService            translationService;

  @MockitoBean
  private PortletWindowStorage          windowStorage;

  @MockitoBean
  private MyApplicationsCopySigner      copySigner;

  /** The window's preferences as committed, which the storage reads and writes */
  private final Map<String, String> committed = new HashMap<>();

  /** The window a task of the storage is given */
  private final PortletWindow       window    = mock(PortletWindow.class);

  /** The end of the last window task, run by the storage once the task ended */
  private Runnable                  taskEnd;

  /** What the copy service writes in its log, from the INFO level */
  private final ListAppender<ILoggingEvent> logEvents = new ListAppender<>();

  private Level                             logLevel;

  @Autowired
  private MyApplicationsCopyService copyService;

  @BeforeEach
  void setUp() throws Exception {
    Logger serviceLogger = (Logger) LoggerFactory.getLogger(MyApplicationsCopyService.class);
    logLevel = serviceLogger.getLevel();
    serviceLogger.setLevel(Level.INFO);
    logEvents.start();
    serviceLogger.addAppender(logEvents);
    lenient().when(translationService.getTranslationField(anyString(), anyString(), anyString()))
             .thenThrow(new ObjectNotFoundException("no labels"));
    lenient().when(applicationCenterService.canAccess(any(), anyString())).thenReturn(true);
    lenient().when(copySigner.isValid(any())).thenReturn(true);
    // The rule itself, which reads the application only
    lenient().when(applicationCenterService.isShown(any(), any(), any(), anyBoolean())).thenCallRealMethod();
    // The settings service's own way to tell a shared-layout window and a
    // site-layout window, which read the setting name and its page only
    ReflectionTestUtils.setField(myApplicationsSettingsService, "windowKindService", new WindowKindServiceImpl(null, null, null, null, null));
    lenient().when(myApplicationsSettingsService.isSharedLayoutWindow(any(), any())).thenCallRealMethod();
    lenient().when(myApplicationsSettingsService.isSiteLayoutWindow(any(), any())).thenCallRealMethod();
    // The service is the Spring context's, shared by the tests: no claim
    // outlives the test that took it
    ((Set<?>) ReflectionTestUtils.getField(copyService, "consumingWindows")).clear();
    lenient().when(windowStorage.getPreferences(STORAGE_ID)).thenAnswer(invocation -> new HashMap<>(committed));
    lenient().doAnswer(invocation -> {
      committed.putAll(invocation.getArgument(1));
      return null;
    }).when(windowStorage).savePreferences(eq(STORAGE_ID), any());
    lenient().when(window.getPreferences()).thenAnswer(invocation -> new HashMap<>(committed));
    lenient().doAnswer(invocation -> {
      committed.putAll(invocation.getArgument(0));
      return null;
    }).when(window).savePreferences(any());
    lenient().when(windowStorage.callOnWindow(eq(STORAGE_ID), any(), any())).thenAnswer(invocation -> {
      taskEnd = invocation.getArgument(2);
      try {
        return invocation.<Function<PortletWindow, ?>> getArgument(1).apply(window);
      } finally {
        if (taskEnd != null) {
          taskEnd.run();
        }
      }
    });
    lenient().when(windowStorage.getOrSetPreference(eq(STORAGE_ID), anyString(), anyString())).thenAnswer(invocation -> {
      String name = invocation.getArgument(1);
      return StringUtils.isNotBlank(committed.get(name)) ? committed.get(name)
                                                         : committed.merge(name, invocation.getArgument(2), (a, b) -> b);
    });
  }

  @AfterEach
  void tearDown() {
    Logger serviceLogger = (Logger) LoggerFactory.getLogger(MyApplicationsCopyService.class);
    serviceLogger.detachAppender(logEvents);
    serviceLogger.setLevel(logLevel);
    logEvents.stop();
    logEvents.list.clear();
  }

  @Test
  void getCopyPreferencesCarriesTheWindowApplicationsAndHeaderTitleInPlaceOfItsSetting() throws Exception {
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setImageFileId(9L);
    owned.setColor("#7257FF");
    when(applicationCenterService.getApplicationImageInputStream(1L)).thenReturn(new ByteArrayInputStream(PNG));
    givenLabels(APP_TYPE, "1", "title", Map.of(Locale.FRENCH, "Wiki fr", Locale.ENGLISH, "Wiki"));
    givenLabels(APP_TYPE, "1", "description", Map.of(Locale.ENGLISH, "<b>Wiki</b>"));
    givenLabels(HEADER_TYPE, SETTING_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Shortcuts"));
    appCenterApplication(2L);
    contextApplication(3L, OTHER_NAME);

    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2,3", null), false, USERNAME);

    assertFalse(copyPreferences.containsKey(NAME_PREFERENCE));
    assertFalse(copyPreferences.containsKey(APPLICATION_ID_PREFERENCE));
    assertEquals("SELECTED", copyPreferences.get(MyApplicationsSettingsService.LISTING_MODE));
    assertEquals("1,2,3", copyPreferences.get(MyApplicationsSettingsService.APPLICATION_IDS));
    ApplicationListCopy listCopy = JsonUtils.fromJsonString(copyPreferences.get(DATA_INIT_PREFERENCE), ApplicationListCopy.class);
    assertEquals(Map.of("en", "Shortcuts"), listCopy.getHeaderTitles());
    assertEquals(1, listCopy.getApplications().size());
    ApplicationCopy copy = listCopy.getApplications().get(0);
    assertEquals(1L, copy.getId());
    assertEquals("Wiki 1", copy.getTitle());
    assertEquals(ApplicationType.LINK, copy.getType());
    assertEquals("https://wiki.example.org/1", copy.getUrl());
    assertTrue(copy.isSameTab());
    assertEquals(Map.of("fr", "Wiki fr", "en", "Wiki"), copy.getTitles());
    assertEquals(Map.of("en", "<b>Wiki</b>"), copy.getDescriptions());
    assertArrayEquals(PNG, Base64.getDecoder().decode(copy.getIllustration()));
    assertEquals("#7257FF", copy.getColor());
    // Every application is in the user's audience: no settings right to read
    verify(myApplicationsSettingsService, never()).canEditSettings(any(), any());
  }

  /**
   * A viewer's read, such as layout's impersonated page read, carries no
   * application outside the viewer's audience, even one the window manages:
   * fails the mutant dropping the access filter, and the one carrying the
   * window's managed applications without the settings right
   */
  @Test
  void getCopyPreferencesForAViewerCarriesOnlyTheActiveApplicationsTheViewerAccesses() throws Exception {
    Application hidden = contextApplication(1L, SETTING_NAME);
    hidden.setPermissions(SPACE_AUDIENCE);
    when(applicationCenterService.canAccess(hidden, USERNAME)).thenReturn(false);
    Application inactive = contextApplication(2L, SETTING_NAME);
    inactive.setActive(false);
    contextApplication(3L, SETTING_NAME);
    when(myApplicationsSettingsService.canEditSettings(SETTING_NAME, USERNAME)).thenReturn(false);

    assertEquals(List.of(3L), copiedIds(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2,3", null), false, USERNAME)));
  }

  /**
   * A user who may edit the window's settings gets a copy carrying what the
   * drawer lists them, the window's applications outside their audience
   * included (PO, 2026-10-15): fails the mutant dropping the editor's
   * branch
   */
  @Test
  void getCopyPreferencesForAnEditorCarriesTheApplicationsTheWindowManagesOutsideTheirAudience() throws Exception {
    Application outsideAudience = contextApplication(1L, SETTING_NAME);
    outsideAudience.setPermissions(SPACE_AUDIENCE);
    when(applicationCenterService.canAccess(outsideAudience, USERNAME)).thenReturn(false);
    contextApplication(3L, SETTING_NAME);
    when(myApplicationsSettingsService.canEditSettings(SETTING_NAME, USERNAME)).thenReturn(true);

    assertEquals(List.of(1L, 3L),
                 copiedIds(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,3", null), false, USERNAME)));
  }

  /**
   * An application whose audience an administrator emptied is never copied,
   * whoever makes the copy, an administrator, who accesses it, or no user:
   * its content would reach whoever reads the copy, a template's content
   * being readable by any user. Fails the mutant carrying it to an
   * administrator's copy, and the one carrying it when no user makes the
   * copy
   */
  @Test
  void getCopyPreferencesNeverCarriesAnApplicationWhoseAudienceAnAdministratorEmptied() throws Exception {
    Application emptiedAudience = contextApplication(1L, SETTING_NAME);
    emptiedAudience.setPermissions(List.of());
    Application noAudience = contextApplication(2L, SETTING_NAME);
    noAudience.setPermissions(null);
    contextApplication(3L, SETTING_NAME);

    // canAccess grants every application, as it does to an administrator
    assertEquals(List.of(3L),
                 copiedIds(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2,3", null), false, USERNAME)));
    assertEquals(List.of(3L), copiedIds(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2,3", null), false, null)));
  }

  /**
   * With no user, as at startup or in a job, every application with an
   * audience is copied: fails the mutant checking access for a null user
   */
  @Test
  void getCopyPreferencesWithNoUserCarriesEveryApplication() throws Exception {
    contextApplication(1L, SETTING_NAME);
    contextApplication(2L, SETTING_NAME);

    assertEquals(List.of(1L, 2L), copiedIds(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2", null), false, null)));
    verify(applicationCenterService, never()).canAccess(any(), any());
    verify(myApplicationsSettingsService, never()).canEditSettings(any(), any());
  }

  /**
   * A copy not rendered yet is copied again with the payload it carries:
   * fails the mutant reading the window's applications again, which a window
   * not rendered yet has none of
   */
  @Test
  void getCopyPreferencesPassesAnUnconsumedPayloadThroughWhateverTheName() {
    Map<String, String> preferences = preferences(SETTING_NAME, "1", carriedPayload("alice", "sig"));

    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences, false, USERNAME);

    assertEquals(1, listCopy(copyPreferences).getApplications().size());
    assertFalse(copyPreferences.containsKey(NAME_PREFERENCE));
    verifyNoInteractions(applicationCenterService);
  }

  /**
   * A carried copy that verifies is signed again for the user making the
   * copy: fails the mutant carrying the earlier signer's creator and signature
   */
  @Test
  void getCopyPreferencesSignsAgainForTheUserACarriedCopyThatVerifies() {
    when(copySigner.isValid(any())).thenReturn(true);

    copyService.getCopyPreferences(preferences(SETTING_NAME, "1", carriedPayload("alice", "sig")), false, USERNAME);

    verify(copySigner).sign(any(ApplicationListCopy.class), eq(USERNAME));
  }

  /**
   * A carried copy that does not verify, or a copy made with no user, is
   * carried with no creator and no signature: fails the mutant keeping them
   */
  @Test
  void getCopyPreferencesCarriesAnUnverifiedCopyWithNoCreatorAndNoSignature() {
    when(copySigner.isValid(any())).thenReturn(false);

    ApplicationListCopy carried = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                      "1",
                                                                                      carriedPayload("alice", "forged")),
                                                                          false,
                                                                          USERNAME));

    assertNull(carried.getCreator());
    assertNull(carried.getSignature());
    verify(copySigner, never()).sign(any(), anyString());
  }

  /**
   * A copy signed for a user and carried with no user loses its creator and
   * its signature: fails the mutant keeping every verified copy signed
   */
  @Test
  void getCopyPreferencesWithNoUserCarriesAVerifiedCopyWithNoCreatorAndNoSignature() {
    when(copySigner.isValid(any())).thenReturn(true);

    ApplicationListCopy carried = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                      "1",
                                                                                      carriedPayload("alice", "sig")),
                                                                          false,
                                                                          null));

    assertNull(carried.getCreator());
    assertNull(carried.getSignature());
    verify(copySigner, never()).sign(any(), any());
  }

  /**
   * A copy signed with no creator and carried with no user, as a template's
   * copy when no user creates a site or a space from the template, keeps its
   * signature: fails the mutant dropping it
   */
  @Test
  void getCopyPreferencesWithNoUserKeepsTheSignatureOfAVerifiedCopyWithNoCreator() {
    when(copySigner.isValid(any())).thenReturn(true);

    ApplicationListCopy carried = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                      "1",
                                                                                      carriedPayload(null, "sig")),
                                                                          false,
                                                                          null));

    assertNull(carried.getCreator());
    assertEquals("sig", carried.getSignature());
    verify(copySigner, never()).sign(any(), any());
  }

  /**
   * A copy with no creator that does not verify, carried with no user, loses
   * its signature: fails the mutant keeping the signature of any copy with no
   * creator
   */
  @Test
  void getCopyPreferencesWithNoUserCarriesAnUnverifiedCopyWithNoCreatorWithNoSignature() {
    when(copySigner.isValid(any())).thenReturn(false);

    ApplicationListCopy carried = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                      "1",
                                                                                      carriedPayload(null, "forged")),
                                                                          false,
                                                                          null));

    assertNull(carried.getCreator());
    assertNull(carried.getSignature());
  }

  @Test
  void getCopyPreferencesCarriesAnUnreadablePayloadAsItIs() {
    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences(SETTING_NAME, "1", "not json"), false, USERNAME);

    assertEquals("not json", copyPreferences.get(DATA_INIT_PREFERENCE));
  }

  /**
   * A copy made by a user and carried by another is consumed under the second
   * user's rights, through the signer itself
   */
  @Test
  void aCopyCarriedByAnotherUserIsConsumedBoundToThatUser() throws Exception {
    MyApplicationsCopyService realCopyService = realSignerCopyService();
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setType(ApplicationType.PORTLET);
    owned.setUrl("35");
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    String byAlice = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, "alice")
                                    .get(DATA_INIT_PREFERENCE);

    Map<String, String> byBob = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1", byAlice), false, "bob");
    realCopyService.consumeCopy(COPY_NAME, byBob.get(DATA_INIT_PREFERENCE), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), eq("bob"), eq(true));
    verify(applicationCenterService, never()).createCopiedContextApplication(any(), any(), any(), eq("alice"), anyBoolean());
  }

  /** A copy carried with no user is consumed as one that is not signed */
  @Test
  void aCopyCarriedWithNoUserIsConsumedAsNotSigned() throws Exception {
    MyApplicationsCopyService realCopyService = realSignerCopyService();
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setType(ApplicationType.PORTLET);
    owned.setUrl("35");
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    String byAlice = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, "alice")
                                    .get(DATA_INIT_PREFERENCE);

    Map<String, String> carried = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1", byAlice), false, null);
    realCopyService.consumeCopy(COPY_NAME, carried.get(DATA_INIT_PREFERENCE), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), isNull(), eq(false));
  }

  /**
   * A copy signed with no creator, which the copy step carries for a user
   * before the window displays it, is signed again for that user and consumed
   * under that user's rights
   */
  @Test
  void aCopySignedWithNoCreatorIsConsumedBoundToTheUserWhoCarriesIt() throws Exception {
    MyApplicationsCopyService realCopyService = realSignerCopyService();
    MyApplicationsCopySigner templateSigner = MyApplicationsCopySignerTest.signerWithKey("0123456789abcdef");
    ApplicationCopy portlet = copy(1L);
    portlet.setType(ApplicationType.PORTLET);
    portlet.setUrl("35");
    ApplicationListCopy templateCopy = new ApplicationListCopy(Map.of(), List.of(portlet));
    templateSigner.sign(templateCopy, null);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<String, String> carried = realCopyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                 "1",
                                                                                 JsonUtils.toJsonString(templateCopy)),
                                                                     false,
                                                                     "bob");
    realCopyService.consumeCopy(COPY_NAME, carried.get(DATA_INIT_PREFERENCE), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), eq("bob"), eq(true));
  }

  /**
   * A copy signed with no creator and carried with no user, as a template's
   * copy when no user creates a site or a space from the template, is
   * consumed signed with no creator, through the signer itself
   */
  @Test
  void aCopySignedWithNoCreatorAndCarriedWithNoUserIsConsumedSignedWithNoCreator() throws Exception {
    MyApplicationsCopyService realCopyService = realSignerCopyService();
    MyApplicationsCopySigner templateSigner = MyApplicationsCopySignerTest.signerWithKey("0123456789abcdef");
    ApplicationCopy portlet = copy(1L);
    portlet.setType(ApplicationType.PORTLET);
    portlet.setUrl("35");
    ApplicationListCopy templateCopy = new ApplicationListCopy(Map.of(), List.of(portlet));
    templateSigner.sign(templateCopy, null);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<String, String> carried = realCopyService.getCopyPreferences(preferences(SETTING_NAME,
                                                                                 "1",
                                                                                 JsonUtils.toJsonString(templateCopy)),
                                                                     false,
                                                                     null);
    realCopyService.consumeCopy(COPY_NAME, carried.get(DATA_INIT_PREFERENCE), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), isNull(), eq(true));
  }

  private String carriedPayload(String creator, String signature) {
    ApplicationListCopy carried = new ApplicationListCopy(Map.of(), List.of(copy(1L)));
    carried.setCreator(creator);
    carried.setSignature(signature);
    return JsonUtils.toJsonString(carried);
  }

  private MyApplicationsCopyService realSignerCopyService() throws Exception {
    MyApplicationsCopyService realCopyService = new MyApplicationsCopyService();
    ReflectionTestUtils.setField(realCopyService, "applicationCenterService", applicationCenterService);
    ReflectionTestUtils.setField(realCopyService, "myApplicationsSettingsService", myApplicationsSettingsService);
    ReflectionTestUtils.setField(realCopyService, "translationService", translationService);
    ReflectionTestUtils.setField(realCopyService, "windowStorage", windowStorage);
    ReflectionTestUtils.setField(realCopyService, "copySigner", MyApplicationsCopySignerTest.signerWithKey("0123456789abcdef"));
    return realCopyService;
  }

  @Test
  void getCopyPreferencesOfADraftKeepsThemUnchanged() {
    Map<String, String> preferences = preferences(SETTING_NAME, "1", null);

    assertEquals(preferences, copyService.getCopyPreferences(preferences, true, USERNAME));
    verifyNoInteractions(applicationCenterService, translationService);
  }

  @Test
  void getCopyPreferencesOfNoPreferencesIsEmpty() {
    assertTrue(copyService.getCopyPreferences(null, false, USERNAME).isEmpty());
  }

  @Test
  void getCopyPreferencesWithNothingToCarryCarriesNoPayload() {
    appCenterApplication(2L);

    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences(SETTING_NAME, "2", null), false, USERNAME);

    assertFalse(copyPreferences.containsKey(DATA_INIT_PREFERENCE));
    assertEquals("2", copyPreferences.get(MyApplicationsSettingsService.APPLICATION_IDS));
  }

  @Test
  void getCopyPreferencesOfAWindowNeverRenderedCarriesNoPayload() {
    Map<String, String> preferences = preferences(null, "1", null);

    assertFalse(copyService.getCopyPreferences(preferences, false, USERNAME).containsKey(DATA_INIT_PREFERENCE));
    verifyNoInteractions(applicationCenterService);
  }

  @Test
  void getCopyPreferencesCarriesTheLegacyHeaderTitleOfAWindowWithNoOther() throws Exception {
    givenLabels(HEADER_TYPE, "4242", HEADER_FIELD, Map.of(Locale.ENGLISH, "Legacy"));
    Map<String, String> preferences = preferences(SETTING_NAME, "", null);
    preferences.put(APPLICATION_ID_PREFERENCE, "4242");

    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences, false, USERNAME);

    assertFalse(copyPreferences.containsKey(APPLICATION_ID_PREFERENCE));
    assertEquals(Map.of("en", "Legacy"),
                 JsonUtils.fromJsonString(copyPreferences.get(DATA_INIT_PREFERENCE), ApplicationListCopy.class).getHeaderTitles());
  }

  /**
   * Fails the mutant carrying the title of a block whose setting name was
   * typed under the former key
   */
  @Test
  void getCopyPreferencesCarriesNoTitleFromAFormerKeyNotMadeOfDigits() throws Exception {
    givenLabels(HEADER_TYPE, "Untitled-12-other", HEADER_FIELD, Map.of(Locale.ENGLISH, "Other block"));
    Map<String, String> preferences = preferences(SETTING_NAME, "", null);
    preferences.put(APPLICATION_ID_PREFERENCE, "Untitled-12-other");

    Map<String, String> copyPreferences = copyService.getCopyPreferences(preferences, false, USERNAME);

    assertFalse(copyPreferences.containsKey(APPLICATION_ID_PREFERENCE));
    assertFalse(copyPreferences.containsKey(DATA_INIT_PREFERENCE));
  }

  @Test
  void getCopyPreferencesOmitsAnIllustrationLargerThanAnIllustrationMayBe() throws Exception {
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setImageFileId(9L);
    when(applicationCenterService.getApplicationImageInputStream(1L))
                                                             .thenReturn(new ByteArrayInputStream(new byte[ApplicationCenterService.MAX_ILLUSTRATION_SIZE
                                                                                                           + 1]));

    ApplicationListCopy listCopy = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, USERNAME));

    assertNull(listCopy.getApplications().get(0).getIllustration());
  }

  /**
   * The file storage's checked exception reaches the copy unchecked, the
   * storage throwing it sneakily: the application is copied without its
   * illustration, and the layout operation asking for the copy does not
   * fail. Fails the mutant catching only the declared exceptions
   */
  @Test
  void getCopyPreferencesCarriesAnApplicationWithoutTheIllustrationItCannotRead() throws Exception {
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setImageFileId(9L);
    when(applicationCenterService.getApplicationImageInputStream(1L)).thenAnswer(invocation -> {
      throw new FileStorageException("Binary of file 9 not found");
    });

    ApplicationListCopy listCopy = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, USERNAME));

    assertEquals(1L, listCopy.getApplications().get(0).getId());
    assertNull(listCopy.getApplications().get(0).getIllustration());
  }

  @Test
  void consumeCopyCreatesTheCarriedApplicationsInTheCopyAndRewritesItsList() throws Exception {
    ApplicationCopy copiedApplication = copy(1L);
    copiedApplication.setTitles(Map.of("fr", "Wiki fr"));
    copiedApplication.setDescriptions(Map.of("en", "<b>Wiki</b>"));
    copiedApplication.setIllustration(Base64.getEncoder().encodeToString(PNG));
    copiedApplication.setColor("#7257FF");
    appCenterApplication(2L);
    contextApplication(3L, OTHER_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    String applicationIds = copyService.consumeCopy(COPY_NAME,
                                                    payload(Map.of("en", "Shortcuts"), copiedApplication),
                                                    "1,2,3,4");

    assertEquals("41,2", applicationIds);
    ArgumentCaptor<ApplicationForm> form = ArgumentCaptor.forClass(ApplicationForm.class);
    ArgumentCaptor<byte[]> illustration = ArgumentCaptor.forClass(byte[].class);
    verify(applicationCenterService).createCopiedContextApplication(form.capture(), illustration.capture(), eq(COPY_NAME), any(), anyBoolean());
    assertEquals("Wiki 1", form.getValue().getTitle());
    assertEquals(ApplicationType.LINK, form.getValue().getType());
    assertEquals("https://wiki.example.org/1", form.getValue().getUrl());
    assertTrue(form.getValue().isSameTab());
    assertEquals("#7257FF", form.getValue().getColor());
    assertArrayEquals(PNG, illustration.getValue());
    verify(translationService).saveTranslationLabels(APP_TYPE, "41", "title", Map.of(Locale.FRENCH, "Wiki fr"), false);
    verify(translationService).saveTranslationLabels(APP_TYPE, "41", "description", Map.of(Locale.ENGLISH, "<b>Wiki</b>"), true);
    verify(translationService).saveTranslationLabels(HEADER_TYPE, COPY_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Shortcuts"), false);
  }

  /**
   * Only what the copy's list names is created: fails the mutant creating
   * every carried application, which an edited payload could inflate with
   * applications listed nowhere
   */
  @Test
  void consumeCopyCreatesOnlyTheCarriedApplicationsTheListNames() throws Exception {
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    assertEquals("41", copyService.consumeCopy(COPY_NAME, payload(null, copy(1L), copy(9L)), "1"));
    verify(applicationCenterService, times(1)).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
  }

  @Test
  void consumeCopyDropsACarriedApplicationWhoseFieldsAreRefused() throws Exception {
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean()))
                                                                                         .thenThrow(new IllegalArgumentException("appCenter.contextual.invalidUrl"))
                                                                                         .thenReturn(created(42L));

    assertEquals("42", copyService.consumeCopy(COPY_NAME, payload(null, copy(1L), copy(2L)), "1,2"));
  }

  @Test
  void consumeCopyCreatesAnApplicationWithoutAnIllustrationThatIsNotBase64OrTooLong() throws Exception {
    ApplicationCopy notBase64 = copy(1L);
    notBase64.setIllustration("not base64 !");
    ApplicationCopy tooLong = copy(2L);
    tooLong.setIllustration("A".repeat(4 * ((ApplicationCenterService.MAX_ILLUSTRATION_SIZE + 2) / 3) + 4));
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L),
                                                                                                         created(42L));

    assertEquals("41,42", copyService.consumeCopy(COPY_NAME, payload(null, notBase64, tooLong), "1,2"));
    verify(applicationCenterService, times(2)).createCopiedContextApplication(any(), isNull(), eq(COPY_NAME), any(), anyBoolean());
  }

  @Test
  void consumeCopyOfAnUnreadablePayloadKeepsTheApplicationCenterApplicationsOnly() throws Exception {
    appCenterApplication(2L);
    contextApplication(3L, OTHER_NAME);
    contextApplication(5L, COPY_NAME);

    assertEquals("2,5", copyService.consumeCopy(COPY_NAME, "not json", "1,2,3,5"));
    verify(applicationCenterService, never()).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
    verify(translationService, never()).saveTranslationLabels(anyString(), anyString(), anyString(), any(), anyBoolean());
  }

  @Test
  void consumeCopyKeepsTheHeaderTitleTheCopyHasAlready() throws Exception {
    givenLabels(HEADER_TYPE, COPY_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Mine"));

    copyService.consumeCopy(COPY_NAME, payload(Map.of("en", "Shortcuts")), "");

    verify(translationService, never()).saveTranslationLabels(eq(HEADER_TYPE), anyString(), anyString(), any(), anyBoolean());
  }

  @Test
  void consumeCopyDropsALabelUnderATagNamingNoLanguage() throws Exception {
    copyService.consumeCopy(COPY_NAME, payload(Map.of("", "Nobody's", "en", "Shortcuts")), "");

    verify(translationService).saveTranslationLabels(HEADER_TYPE, COPY_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Shortcuts"), false);
  }

  @Test
  void copyListToSettingCopiesTheHeaderAndTheWindowApplicationsToTheNewSetting() throws Exception {
    contextApplication(1L, SETTING_NAME);
    appCenterApplication(2L);
    contextApplication(3L, OTHER_NAME);
    givenLabels(HEADER_TYPE, SETTING_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Shortcuts"));
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<Long, Long> created = copyService.copyListToSetting(preferences(SETTING_NAME, "1,2,3", null), COPY_NAME, USERNAME);

    assertEquals(Map.of(1L, 41L), created);
    ArgumentCaptor<ApplicationForm> form = ArgumentCaptor.forClass(ApplicationForm.class);
    verify(applicationCenterService).createCopiedContextApplication(form.capture(), isNull(), eq(COPY_NAME), any(), anyBoolean());
    assertEquals("Wiki 1", form.getValue().getTitle());
    verify(translationService).saveTranslationLabels(HEADER_TYPE, COPY_NAME, HEADER_FIELD, Map.of(Locale.ENGLISH, "Shortcuts"), false);
  }

  /**
   * An unconsumed copy names the source's applications, which the window's
   * setting never created: the payload the copy step carries for the user is
   * the source, not the window's setting
   */
  @Test
  void copyListToSettingReadsThePayloadTheCopyStepCarries() throws Exception {
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<Long, Long> created = copyService.copyListToSetting(preferences(null, "1,2", payload(Map.of("fr", "Raccourcis"), copy(1L), copy(9L))),
                                                            COPY_NAME,
                                                            USERNAME);

    assertEquals(Map.of(1L, 41L), created);
    verify(applicationCenterService, times(1)).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
    verify(applicationCenterService, never()).getApplication(anyLong());
    verify(translationService).saveTranslationLabels(HEADER_TYPE, COPY_NAME, HEADER_FIELD, Map.of(Locale.FRENCH, "Raccourcis"), false);
  }

  @Test
  void copyListToSettingMapsARefusedCopyToNull() throws Exception {
    contextApplication(1L, SETTING_NAME);
    contextApplication(2L, SETTING_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean()))
                                                                                         .thenThrow(new IllegalArgumentException("appCenter.contextual.invalidUrl"))
                                                                                         .thenReturn(created(42L));

    Map<Long, Long> created = copyService.copyListToSetting(preferences(SETTING_NAME, "1,2", null), COPY_NAME, USERNAME);

    assertEquals(2, created.size());
    assertTrue(created.containsKey(1L));
    assertNull(created.get(1L));
    assertEquals(42L, created.get(2L));
  }

  @Test
  void copyListToSettingWithNothingToCopyCreatesNothing() throws Exception {
    appCenterApplication(2L);

    assertEquals(Map.of(), copyService.copyListToSetting(preferences(SETTING_NAME, "2", null), COPY_NAME, USERNAME));
    assertEquals(Map.of(), copyService.copyListToSetting(preferences(null, "2", null), COPY_NAME, USERNAME));
    verify(applicationCenterService, never()).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
    verify(translationService, never()).saveTranslationLabels(anyString(), anyString(), anyString(), any(), anyBoolean());
  }

  /** A copy carries its source's Allow hiding, even with nothing else to carry */
  @Test
  void getCopyPreferencesCarriesTheAllowHidingOfItsSource() {
    appCenterApplication(2L);
    when(myApplicationsSettingsService.isHideAllowed(SETTING_NAME)).thenReturn(true);

    ApplicationListCopy listCopy = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME, "2", null), false, USERNAME));

    assertEquals(Boolean.TRUE, listCopy.getHideAllowed());
    assertTrue(listCopy.getApplications().isEmpty());
  }

  @Test
  void consumeCopyAllowsHidingTheCopyOnlyWhenItsSourceDid() throws Exception {
    ApplicationListCopy hideable = new ApplicationListCopy(null, List.of());
    hideable.setHideAllowed(true);

    copyService.consumeCopy(OTHER_NAME, payload(null), "");
    copyService.consumeCopy(COPY_NAME, JsonUtils.toJsonString(hideable), "");

    verify(myApplicationsSettingsService).setCopyHideAllowed(COPY_NAME, true);
    verify(myApplicationsSettingsService, never()).setCopyHideAllowed(eq(OTHER_NAME), anyBoolean());
  }

  @Test
  void copyListToSettingAllowsHidingTheNewSettingWhenTheSourceDoes() {
    appCenterApplication(2L);
    when(myApplicationsSettingsService.isHideAllowed(SETTING_NAME)).thenReturn(true);

    copyService.copyListToSetting(preferences(SETTING_NAME, "2", null), COPY_NAME, USERNAME);

    verify(myApplicationsSettingsService).setCopyHideAllowed(COPY_NAME, true);
  }

  /**
   * Fails the mutant writing the generated name whatever the window holds
   */
  @Test
  void getOrStoreSettingNameKeepsTheNameTheWindowHolds() {
    committed.put(NAME_PREFERENCE, COPY_NAME);

    assertEquals(COPY_NAME, copyService.getOrStoreSettingName(STORAGE_ID, () -> OTHER_NAME));
    verify(windowStorage).getOrSetPreference(STORAGE_ID, NAME_PREFERENCE, OTHER_NAME);
    verify(windowStorage, never()).savePreferences(any(), any());
  }

  @Test
  void saveWindowPreferenceWritesOverTheCommittedPreferences() {
    copyService.saveWindowPreference(STORAGE_ID, APPLICATION_ID_PREFERENCE, "");

    verify(windowStorage).savePreferences(STORAGE_ID, Map.of(APPLICATION_ID_PREFERENCE, ""));
  }

  /**
   * The copy a window holds is replaced by what the converter returns, read
   * and written in one task on the window, and only its data.init is written:
   * fails the mutants reading the window outside its lock, writing more than
   * the copy, and not writing the replacement
   */
  @Test
  void replaceWindowCopyWritesTheReplacementOverTheCopyOnly() {
    givenACommittedCopy(COPY_NAME);
    String held = committed.get(DATA_INIT_PREFERENCE);

    assertTrue(copyService.replaceWindowCopy(STORAGE_ID, payload -> "replaced:" + payload));

    assertEquals("replaced:" + held, committed.get(DATA_INIT_PREFERENCE));
    assertEquals(COPY_NAME, committed.get(NAME_PREFERENCE));
    verify(window).savePreferences(Map.of(DATA_INIT_PREFERENCE, "replaced:" + held));
    verify(windowStorage).callOnWindow(eq(STORAGE_ID), any(), isNull());
    verify(windowStorage, never()).getPreferences(any());
  }

  /**
   * A converter that keeps the copy, a window whose copy is consumed or
   * absent: nothing is written, and the converter is not asked about a copy
   * the window does not hold. Fails the mutants writing a null replacement
   * and converting a blank copy
   */
  @Test
  void replaceWindowCopyLeavesAWindowWithNothingToReplace() {
    givenACommittedCopy(COPY_NAME);
    String held = committed.get(DATA_INIT_PREFERENCE);
    assertFalse(copyService.replaceWindowCopy(STORAGE_ID, payload -> null));
    assertEquals(held, committed.get(DATA_INIT_PREFERENCE));

    committed.put(DATA_INIT_PREFERENCE, "");
    assertFalse(copyService.replaceWindowCopy(STORAGE_ID, payload -> {
      throw new IllegalStateException("a consumed copy is not converted");
    }));
    committed.remove(DATA_INIT_PREFERENCE);
    assertFalse(copyService.replaceWindowCopy(STORAGE_ID, payload -> {
      throw new IllegalStateException("a window with no copy is not converted");
    }));

    verify(window, never()).savePreferences(any());
  }

  @Test
  void consumeWindowCopyCreatesTheCarriedApplicationsAndStoresTheList() throws Exception {
    givenACommittedCopy(COPY_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<String, String> window = copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME);

    assertEquals("41", window.get(MyApplicationsSettingsService.APPLICATION_IDS));
    assertEquals("", window.get(DATA_INIT_PREFERENCE));
    assertEquals("41", committed.get(MyApplicationsSettingsService.APPLICATION_IDS));
    assertEquals("", committed.get(DATA_INIT_PREFERENCE));
    assertEquals(COPY_NAME, committed.get(NAME_PREFERENCE));
  }

  /**
   * Fails the mutant consuming under a name the window no longer holds
   */
  @Test
  void consumeWindowCopyOfAnotherNameCreatesNothing() throws Exception {
    givenACommittedCopy(OTHER_NAME);

    assertEquals(OTHER_NAME, copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME).get(NAME_PREFERENCE));
    verify(applicationCenterService, never()).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
    verify(window, never()).savePreferences(any());
  }

  /**
   * The render's view carried a payload another render consumed: fails the
   * mutant consuming it again, and the mutant leaving the stale cache entry
   * the view came from, which every later render would read
   */
  @Test
  void consumeWindowCopyOfAConsumedPayloadCreatesNothingAndEmptiesTheStaleCacheEntry() throws Exception {
    givenACommittedCopy(COPY_NAME);
    committed.put(DATA_INIT_PREFERENCE, "");

    assertEquals("1", copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME).get(MyApplicationsSettingsService.APPLICATION_IDS));
    verify(applicationCenterService, never()).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
    verify(windowStorage).savePreferences(STORAGE_ID, Map.of(DATA_INIT_PREFERENCE, ""));
  }

  /**
   * The applications are created before the window is read again under its
   * lock: fails the mutant writing the list of a window another node or a
   * settings write changed meanwhile, and the mutant keeping the applications
   * it then does not list
   */
  @Test
  void consumeWindowCopyOfAWindowChangedMeanwhileDeletesWhatItCreated() throws Exception {
    givenACommittedCopy(COPY_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenAnswer(invocation -> {
      committed.put(DATA_INIT_PREFERENCE, "");
      committed.put(MyApplicationsSettingsService.APPLICATION_IDS, "2");
      return created(41L);
    });

    Map<String, String> window = copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME);

    assertEquals("2", window.get(MyApplicationsSettingsService.APPLICATION_IDS));
    assertEquals("2", committed.get(MyApplicationsSettingsService.APPLICATION_IDS));
    verify(applicationCenterService).deleteApplication(41L);
  }

  /**
   * The applications exist when the window is read again: fails the mutant
   * keeping them when that read fails, which a later render would duplicate
   */
  @Test
  void consumeWindowCopyDeletesWhatItCreatedWhenTheWindowCannotBeReadAgain() throws Exception {
    givenACommittedCopy(COPY_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    when(window.getPreferences()).thenThrow(new IllegalStateException("database unreachable"));

    assertThrows(IllegalStateException.class, () -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
    verify(applicationCenterService).deleteApplication(41L);
  }

  /**
   * A render that stopped waiting leaves the consumption running: fails the
   * mutant releasing the claim with the render, after which another render
   * of this node would consume the copy again, and the mutant never
   * releasing it once the consumption ended
   */
  @Test
  void consumeWindowCopyThatARenderStoppedWaitingForKeepsItsClaimUntilItEnds() throws Exception {
    givenACommittedCopy(COPY_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    AtomicReference<Runnable> runningTaskEnd = new AtomicReference<>();
    when(windowStorage.callOnWindow(eq(STORAGE_ID), any(), any())).thenAnswer(invocation -> {
      runningTaskEnd.set(invocation.getArgument(2));
      throw new WindowPreferencesTimeoutException("not in time", null);
    });

    assertThrows(WindowPreferencesTimeoutException.class, () -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
    assertNull(copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
    verify(windowStorage, times(1)).callOnWindow(any(), any(), any());

    runningTaskEnd.get().run();
    assertThrows(WindowPreferencesTimeoutException.class, () -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
    verify(windowStorage, times(2)).callOnWindow(any(), any(), any());
  }

  /**
   * Fails the mutants letting a read that fails between two creations, or
   * the header title's copy, stop the consumption, which would leave the
   * applications created before it listed nowhere
   */
  @Test
  void consumeCopyGoesOnWhenAListedApplicationOrTheHeaderTitleCannotBeRead() throws Exception {
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    when(applicationCenterService.getApplication(7L)).thenThrow(new IllegalStateException("database unreachable"));
    doThrow(new IllegalStateException("database unreachable")).when(translationService)
                                                               .getTranslationField(HEADER_TYPE, COPY_NAME, HEADER_FIELD);

    assertEquals("41,7", copyService.consumeCopy(COPY_NAME, payload(Map.of("en", "Shortcuts"), copy(1L)), "1,7"));
  }

  /**
   * Fails the mutant letting one application's failure stop the
   * consumption, which would leave the ones created before it listed nowhere
   */
  @Test
  void consumeCopyGoesOnWhenACopiedApplicationFails() throws Exception {
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean()))
                                                                                         .thenReturn(created(41L))
                                                                                         .thenThrow(new IllegalStateException("database unreachable"))
                                                                                         .thenReturn(created(43L));
    ApplicationCopy labelled = copy(1L);
    labelled.setTitles(Map.of("fr", "Wiki fr"));
    doThrow(new IllegalStateException("database unreachable")).when(translationService)
                                                               .saveTranslationLabels(anyString(), anyString(), anyString(), any(), anyBoolean());

    assertEquals("41,43", copyService.consumeCopy(COPY_NAME, payload(null, labelled, copy(2L), copy(3L)), "1,2,3"));
  }

  /**
   * A render meeting another render's consumption of the same window, here
   * from within it: fails the mutant consuming again, whose list would name
   * a second set
   */
  @Test
  void consumeWindowCopyMeetingAnotherConsumptionOfTheWindowConsumesNothing() throws Exception {
    givenACommittedCopy(COPY_NAME);
    AtomicReference<Map<String, String>> concurrentRender = new AtomicReference<>(Map.of());
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenAnswer(invocation -> {
      concurrentRender.set(copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
      return created(41L);
    });

    copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME);

    assertNull(concurrentRender.get());
    verify(applicationCenterService, times(1)).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
  }

  @Test
  void consumeWindowCopyByTwoRendersAtOnceCreatesOneSet() throws Exception {
    givenACommittedCopy(COPY_NAME);
    CountDownLatch creating = new CountDownLatch(1);
    CountDownLatch otherRenderDone = new CountDownLatch(1);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenAnswer(invocation -> {
      creating.countDown();
      otherRenderDone.await(10, TimeUnit.SECONDS);
      return created(41L);
    });
    ExecutorService renders = Executors.newFixedThreadPool(2);
    try {
      Future<Map<String, String>> first = renders.submit(() -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
      assertTrue(creating.await(10, TimeUnit.SECONDS));
      Future<Map<String, String>> second = renders.submit(() -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));
      assertNull(second.get(10, TimeUnit.SECONDS));
      otherRenderDone.countDown();
      assertEquals("41", first.get(10, TimeUnit.SECONDS).get(MyApplicationsSettingsService.APPLICATION_IDS));
    } finally {
      renders.shutdownNow();
    }
    verify(applicationCenterService, times(1)).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
  }

  /**
   * Fails the mutant keeping the applications of a consumption whose list
   * could not be stored: the next render consumes again, and would leave a
   * set listed nowhere at each attempt
   */
  @Test
  void consumeWindowCopyDeletesWhatItCreatedWhenItsListCannotBeStored() throws Exception {
    givenACommittedCopy(COPY_NAME);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    doThrow(new IllegalStateException("database unreachable")).when(window).savePreferences(any());

    assertThrows(IllegalStateException.class, () -> copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME));

    verify(applicationCenterService).deleteApplication(41L);
    verify(applicationCenterService, never()).deleteApplication(1L);
    // The claim is released: a later render consumes again
    doAnswer(invocation -> {
      committed.putAll(invocation.getArgument(0));
      return null;
    }).when(window).savePreferences(any());
    copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME);
    verify(applicationCenterService, times(2)).createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean());
  }

  /**
   * Two first renders of one copy, each with the view of the window it read
   * when it started: the second adopts the name the first committed, and
   * finds the payload consumed, so that the copy gets one set, owned by the
   * name it keeps
   */
  @Test
  void twoFirstRendersOfACopyCreateOneSetOwnedByTheNameItKeeps() throws Exception {
    committed.put(DATA_INIT_PREFERENCE, payload(null, copy(1L)));
    committed.put(MyApplicationsSettingsService.APPLICATION_IDS, "1");
    when(applicationCenterService.createCopiedContextApplication(any(), any(), any(), any(), anyBoolean())).thenReturn(created(41L));

    String firstName = copyService.getOrStoreSettingName(STORAGE_ID, () -> COPY_NAME);
    String secondName = copyService.getOrStoreSettingName(STORAGE_ID, () -> OTHER_NAME);
    copyService.consumeWindowCopy(STORAGE_ID, firstName);
    copyService.consumeWindowCopy(STORAGE_ID, secondName);

    assertEquals(COPY_NAME, secondName);
    assertEquals(COPY_NAME, committed.get(NAME_PREFERENCE));
    assertEquals("41", committed.get(MyApplicationsSettingsService.APPLICATION_IDS));
    verify(applicationCenterService, times(1)).createCopiedContextApplication(any(), any(), any(), any(), anyBoolean());
  }

  private void givenACommittedCopy(String name) {
    committed.put(NAME_PREFERENCE, name);
    committed.put(DATA_INIT_PREFERENCE, payload(null, copy(1L)));
    committed.put(MyApplicationsSettingsService.APPLICATION_IDS, "1");
  }

  /**
   * A copy keeps its source's categories: fails the mutants dropping them
   * from the payload or from the creation
   */
  @Test
  void copiesCarryTheSourceCategories() throws Exception {
    contextApplication(1L, SETTING_NAME);
    when(applicationCenterService.getApplicationCategoryIds(List.of(1L))).thenReturn(Map.of(1L, List.of(3L, 4L)));

    ApplicationCopy copy = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, null)).getApplications()
                                                                                                                      .get(0);
    assertEquals(List.of(3L, 4L), copy.getCategoryIds());

    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    copyService.consumeCopy(COPY_NAME, payload(null, copy), "1");
    ArgumentCaptor<ApplicationForm> form = ArgumentCaptor.forClass(ApplicationForm.class);
    verify(applicationCenterService).createCopiedContextApplication(form.capture(), any(), eq(COPY_NAME), any(), anyBoolean());
    assertEquals(List.of(3L, 4L), form.getValue().getCategoryIds());
  }

  /**
   * Fails the mutant reading the categories application by application, a
   * query per app on a read any page viewer can make
   */
  @Test
  void getCopyPreferencesReadsTheCarriedApplicationsCategoriesAtOnce() {
    contextApplication(1L, SETTING_NAME);
    contextApplication(2L, SETTING_NAME);
    when(applicationCenterService.getApplicationCategoryIds(List.of(1L, 2L))).thenReturn(Map.of(2L, List.of(5L)));

    List<ApplicationCopy> copies = listCopy(copyService.getCopyPreferences(preferences(SETTING_NAME, "1,2", null), false, null))
                                                                                                                       .getApplications();

    assertNull(copies.get(0).getCategoryIds());
    assertEquals(List.of(5L), copies.get(1).getCategoryIds());
    verify(applicationCenterService, times(1)).getApplicationCategoryIds(any());
  }

  /**
   * A copy made for a user is signed for that user: fails the mutant signing
   * for another user or leaving the copy unsigned
   */
  @Test
  void getCopyPreferencesSignsTheCopyForTheUserWhoMakesIt() {
    contextApplication(1L, SETTING_NAME);

    copyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, USERNAME);

    verify(copySigner).sign(any(ApplicationListCopy.class), eq(USERNAME));
  }

  @Test
  void getCopyPreferencesWithNoUserSignsTheCopyForNoCreator() {
    contextApplication(1L, SETTING_NAME);

    copyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, null);

    verify(copySigner).sign(any(ApplicationListCopy.class), isNull());
  }

  /**
   * The rights checked at the first render are those of the creator a
   * verified copy names, and a copy that does not verify names none: fails
   * the mutant passing the creator of an unverified copy
   */
  @Test
  void consumeCopyBindsTheCopyToItsSignedCreator() throws Exception {
    ApplicationListCopy listCopy = new ApplicationListCopy(Map.of(), List.of(copy(1L)));
    listCopy.setCreator(USERNAME);
    listCopy.setSignature("signed");
    when(copySigner.isValid(any())).thenReturn(true);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, JsonUtils.toJsonString(listCopy), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), eq(USERNAME), eq(true));
  }

  @Test
  void consumeCopyOfAnUnverifiedPayloadNamesNoCreatorAndIsNotSigned() throws Exception {
    ApplicationListCopy listCopy = new ApplicationListCopy(Map.of(), List.of(copy(1L)));
    listCopy.setCreator("admin");
    listCopy.setSignature("forged");
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, JsonUtils.toJsonString(listCopy), "1");

    verify(applicationCenterService).createCopiedContextApplication(any(), any(), eq(COPY_NAME), isNull(), eq(false));
  }

  /**
   * The copy a user makes is consumed under that user's rights, through the
   * signer itself and the serialization between the two steps: fails a
   * change that signs another object than the one carried, or that drops the
   * creator from the carried copy
   */
  @Test
  void aCopyMadeByAUserIsConsumedBoundToThatUserThroughTheRealSigner() throws Exception {
    MyApplicationsCopyService realCopyService = new MyApplicationsCopyService();
    ReflectionTestUtils.setField(realCopyService, "applicationCenterService", applicationCenterService);
    ReflectionTestUtils.setField(realCopyService, "myApplicationsSettingsService", myApplicationsSettingsService);
    ReflectionTestUtils.setField(realCopyService, "translationService", translationService);
    ReflectionTestUtils.setField(realCopyService, "windowStorage", windowStorage);
    ReflectionTestUtils.setField(realCopyService, "copySigner", MyApplicationsCopySignerTest.signerWithKey("0123456789abcdef"));
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setType(ApplicationType.PORTLET);
    owned.setUrl("35");
    when(applicationCenterService.getApplicationCategoryIds(List.of(1L))).thenReturn(Map.of(1L, List.of(3L)));
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    Map<String, String> copyPreferences = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1", null), false, USERNAME);
    String applicationIds = realCopyService.consumeCopy(COPY_NAME, copyPreferences.get(DATA_INIT_PREFERENCE), "1");

    assertEquals("41", applicationIds);
    ArgumentCaptor<ApplicationForm> form = ArgumentCaptor.forClass(ApplicationForm.class);
    verify(applicationCenterService).createCopiedContextApplication(form.capture(), any(), eq(COPY_NAME), eq(USERNAME), eq(true));
    assertEquals("35", form.getValue().getUrl());
    assertEquals(List.of(3L), form.getValue().getCategoryIds());
  }

  /**
   * A copy not signed by this platform leaves out its portlet shortcuts and
   * its category links: the one INFO line names the page its window is on and
   * the number of each, a portlet shortcut's category links counted with it:
   * fails the mutants dropping the page, either count or the level, and the
   * one writing a copied string
   */
  @Test
  void anUnsignedCopyLogsThePageOfItsWindowAndWhatIsLeftOut() throws Exception {
    givenTheWindowOnPage(COPY_NAME, PAGE_REFERENCE);
    when(copySigner.isValid(any())).thenReturn(false);
    ApplicationCopy portletWithCategories = portlet(1L, 5L, 6L);
    ApplicationCopy secondPortlet = portlet(2L);
    ApplicationCopy linkWithCategory = copy(3L);
    linkWithCategory.setCategoryIds(List.of(7L, 7L));
    ApplicationCopy plainLink = copy(4L);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, payload(Map.of("en", "Header title"), portletWithCategories, secondPortlet, linkWithCategory, plainLink),
                            "1,2,3,4");

    assertEquals(1, logEvents.list.size());
    ILoggingEvent event = logEvents.list.get(0);
    assertEquals(Level.INFO, event.getLevel());
    assertEquals("The copy carried by " + COPY_NAME + " on page " + PAGE_REFERENCE + " is not signed by this platform: "
                 + "2 portlet shortcut(s) and 3 category link(s) are not created",
                 event.getFormattedMessage());
    assertNull(event.getThrowableProxy());
    assertFalse(event.getFormattedMessage().contains("Wiki"), "No title of the copy");
    assertFalse(event.getFormattedMessage().contains("wiki.example.org"), "No URL of the copy");
    assertFalse(event.getFormattedMessage().contains("Header title"), "No header title of the copy");
  }

  /**
   * A copy consumed on the draft page of a section template names the
   * template, by its id, and neither the page nor the administrator its name
   * holds: fails the mutant naming the page reference
   */
  @Test
  void anUnsignedCopyOnASectionTemplateDraftPageLogsTheTemplate() throws Exception {
    String draftPage = "portal::global::section_draft_12_root";
    givenTheWindowOnPage(COPY_NAME, draftPage);
    when(myApplicationsSettingsService.getSectionTemplateId(draftPage)).thenReturn(12L);
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, payload(null, portlet(1L)), "1");

    assertEquals(List.of(unsignedLine(COPY_NAME, "section template 12", 1, 0)), loggedLines());
  }

  /**
   * A window of a shared layout is on no page: the line says so, as the
   * settings service tells such a window, by the name generated for it or by
   * the shared-layout reference a configured shared layout's window records
   * under a name of its own. Fails the mutants naming the page, and telling a
   * shared-layout window by its name only or by its reference only
   */
  @Test
  void anUnsignedCopyOnTheSharedLayoutLogsTheSharedLayout() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), anyString(), any(), anyBoolean())).thenReturn(created(41L));
    givenTheWindowOnPage(SHARED_LAYOUT_NAME, PAGE_REFERENCE);
    givenTheWindowOnPage(COPY_NAME, MyApplicationsSettingsService.SHARED_LAYOUT_REFERENCE);

    copyService.consumeCopy(SHARED_LAYOUT_NAME, payload(null, portlet(1L)), "1");
    copyService.consumeCopy(COPY_NAME, payload(null, portlet(1L)), "1");

    assertEquals(List.of(unsignedLine(SHARED_LAYOUT_NAME, "the shared layout", 1, 0), unsignedLine(COPY_NAME, "the shared layout", 1, 0)),
                 loggedLines());
  }

  /**
   * The setting of a window of a site layout records a page of the layout's
   * site, which does not hold the window: the line names the site, by its
   * type and its name. A window of a page keeps the page it records. Fails
   * the mutants naming the page for a site-layout window, dropping the site's
   * type or its name, and naming the site for a page window
   */
  @Test
  void anUnsignedCopyOnASiteLayoutLogsTheLayoutOfItsSite() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), anyString(), any(), anyBoolean())).thenReturn(created(41L));
    givenTheWindowOnPage(SITE_LAYOUT_NAME, "group::/spaces/team::SpaceHomePage");
    givenTheWindowOnPage(COPY_NAME, "group::/spaces/team::SpaceHomePage");

    copyService.consumeCopy(SITE_LAYOUT_NAME, payload(null, portlet(1L, 3L)), "1");
    copyService.consumeCopy(COPY_NAME, payload(null, portlet(1L)), "1");

    assertEquals(List.of(unsignedLine(SITE_LAYOUT_NAME, "the layout of site group::/spaces/team", 1, 1),
                         unsignedLine(COPY_NAME, "page group::/spaces/team::SpaceHomePage", 1, 0)),
                 loggedLines());
  }

  /**
   * The category links counted are those a creation reads: the first
   * MAX_LISTED_CATEGORIES ids a shortcut lists. Fails the mutant counting
   * every id the shortcut lists
   */
  @Test
  void anUnsignedCopyCountsNoMoreCategoryLinksThanACreationLinks() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), anyString(), any(), anyBoolean())).thenReturn(created(41L));
    ApplicationCopy listingMore = copy(1L);
    listingMore.setCategoryIds(LongStream.rangeClosed(1, MyApplicationsSettingsService.MAX_LISTED_CATEGORIES + 2L).boxed().toList());

    copyService.consumeCopy(COPY_NAME, payload(null, listingMore), "1");

    assertEquals(List.of(unsignedLine(COPY_NAME, "an unknown page", 0, MyApplicationsSettingsService.MAX_LISTED_CATEGORIES)),
                 loggedLines());
  }

  /**
   * The prefix is cut before the ids are told apart, as the creation cuts it:
   * a duplicate and a null inside the first MAX_LISTED_CATEGORIES ids take
   * their place, and the ids past the cut are not counted. The list has
   * MAX_LISTED_CATEGORIES + 2 entries: a null, the id 1 twice and the ids 2 to
   * MAX_LISTED_CATEGORIES, so its prefix holds MAX_LISTED_CATEGORIES - 2
   * distinct ids. Fails the mutants that cut after the ids are told apart,
   * and that cut after the nulls are dropped
   */
  @Test
  void anUnsignedCopyCutsTheCategoriesBeforeTellingThemApart() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), anyString(), any(), anyBoolean())).thenReturn(created(41L));
    List<Long> categoryIds = new ArrayList<>();
    categoryIds.add(null);
    categoryIds.add(1L);
    categoryIds.addAll(LongStream.rangeClosed(1, MyApplicationsSettingsService.MAX_LISTED_CATEGORIES).boxed().toList());
    ApplicationCopy listingMore = copy(1L);
    listingMore.setCategoryIds(categoryIds);

    copyService.consumeCopy(COPY_NAME, payload(null, listingMore), "1");

    assertEquals(MyApplicationsSettingsService.MAX_LISTED_CATEGORIES + 2, categoryIds.size());
    assertEquals(List.of(unsignedLine(COPY_NAME, "an unknown page", 0, MyApplicationsSettingsService.MAX_LISTED_CATEGORIES - 2)),
                 loggedLines());
  }

  /**
   * The line is written whether or not the window's page can be told: fails
   * the mutant that lets a setting that is not read, or recorded with no
   * page, fail the consumption or silence the line
   */
  @Test
  void anUnsignedCopyWhoseWindowPageIsUnknownIsStillLogged() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    when(myApplicationsSettingsService.getSetting(COPY_NAME)).thenReturn(null);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), anyString(), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, payload(null, portlet(1L)), "1");

    givenTheWindowOnPage(COPY_NAME, null);
    copyService.consumeCopy(COPY_NAME, payload(null, portlet(1L)), "1");

    when(myApplicationsSettingsService.getSetting(OTHER_NAME)).thenThrow(new IllegalStateException("store down"));
    copyService.consumeCopy(OTHER_NAME, payload(null, portlet(1L)), "1");

    assertEquals(List.of(unsignedLine(COPY_NAME, "an unknown page", 1, 0),
                         unsignedLine(COPY_NAME, "an unknown page", 1, 0),
                         unsignedLine(OTHER_NAME, "an unknown page", 1, 0)),
                 loggedLines());
  }

  /**
   * A copy signed for a user and copied again with no user is carried with no
   * creator and no signature: its first display writes the line, through the
   * signer itself
   */
  @Test
  void aCopySignedForAUserAndCarriedWithNoUserLogsWhatIsLeftOut() throws Exception {
    MyApplicationsCopyService realCopyService = realSignerCopyService();
    givenTheWindowOnPage(COPY_NAME, PAGE_REFERENCE);
    Application owned = contextApplication(1L, SETTING_NAME);
    owned.setType(ApplicationType.PORTLET);
    owned.setUrl("35");
    contextApplication(2L, SETTING_NAME);
    when(applicationCenterService.getApplicationCategoryIds(List.of(1L, 2L))).thenReturn(Map.of(2L, List.of(3L)));
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));
    String byAlice = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1,2", null), false, "alice")
                                    .get(DATA_INIT_PREFERENCE);

    Map<String, String> carried = realCopyService.getCopyPreferences(preferences(SETTING_NAME, "1,2", byAlice), false, null);
    realCopyService.consumeCopy(COPY_NAME, carried.get(DATA_INIT_PREFERENCE), "1,2");

    assertEquals(List.of(unsignedLine(COPY_NAME, "page " + PAGE_REFERENCE, 1, 1)), loggedLines());
  }

  /**
   * A copy whose signature does not verify is carried by the window the same
   * way, through the window's first display: the line names the window's page
   */
  @Test
  void consumeWindowCopyOfAnUnsignedCopyLogsThePageOfTheWindow() throws Exception {
    givenTheWindowOnPage(COPY_NAME, PAGE_REFERENCE);
    when(copySigner.isValid(any())).thenReturn(false);
    committed.put(NAME_PREFERENCE, COPY_NAME);
    committed.put(DATA_INIT_PREFERENCE, payload(null, portlet(1L, 3L)));
    committed.put(MyApplicationsSettingsService.APPLICATION_IDS, "1");
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeWindowCopy(STORAGE_ID, COPY_NAME);

    assertEquals(List.of(unsignedLine(COPY_NAME, "page " + PAGE_REFERENCE, 1, 1)), loggedLines());
  }

  /**
   * The layout tools' copy to a new setting consumes the copy the same way:
   * fails the mutant that logs on the window's render only
   */
  @Test
  void copyListToSettingOfAnUnsignedCopyLogsThePageOfTheNewSetting() throws Exception {
    givenTheWindowOnPage(COPY_NAME, PAGE_REFERENCE);
    when(copySigner.isValid(any())).thenReturn(false);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.copyListToSetting(preferences(null, "1,2", payload(null, portlet(1L), copy(2L))), COPY_NAME, USERNAME);

    assertEquals(List.of(unsignedLine(COPY_NAME, "page " + PAGE_REFERENCE, 1, 0)), loggedLines());
  }

  /**
   * A copy signed by this platform writes no line, whether or not a portlet
   * shortcut fails the rights of the user it is signed for: that is not a
   * copy that is not signed. Fails the mutant writing the line for every copy
   */
  @Test
  void aSignedCopyLogsNothingWhateverItsShortcutsAndEvenWhenOneFailsTheRightsOfItsUser() throws Exception {
    ApplicationListCopy signedCopy = new ApplicationListCopy(Map.of(), List.of(portlet(1L, 3L), copy(2L)));
    signedCopy.setCreator(USERNAME);
    signedCopy.setSignature("signed");
    when(copySigner.isValid(any())).thenReturn(true);
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), eq(USERNAME), eq(true)))
                                                                                         .thenThrow(new IllegalArgumentException("appCenter.contextual.invalidUrl"))
                                                                                         .thenReturn(created(42L));

    assertEquals("42", copyService.consumeCopy(COPY_NAME, JsonUtils.toJsonString(signedCopy), "1,2"));

    assertEquals(0, logEvents.list.size());
    verify(myApplicationsSettingsService, never()).getSetting(anyString());
  }

  /**
   * Nothing to leave out, nothing logged: a copy not signed by this platform
   * with no portlet shortcut and no category link among the shortcuts it
   * creates, and one whose portlet shortcut or category link its list does
   * not name, which is created by none. Fails the mutants writing the line
   * whatever the counts, or counting what the list does not name
   */
  @Test
  void anUnsignedCopyWithNothingToLeaveOutLogsNothing() throws Exception {
    when(copySigner.isValid(any())).thenReturn(false);
    ApplicationCopy noCategories = copy(2L);
    noCategories.setCategoryIds(List.of());
    ApplicationCopy nullCategory = copy(3L);
    nullCategory.setCategoryIds(Arrays.asList((Long) null));
    when(applicationCenterService.createCopiedContextApplication(any(), any(), eq(COPY_NAME), any(), anyBoolean())).thenReturn(created(41L));

    copyService.consumeCopy(COPY_NAME, payload(null, copy(1L), noCategories, nullCategory, portlet(8L, 3L), copy(9L)), "1,2,3");
    copyService.consumeCopy(COPY_NAME, "not json", "1,2,3");
    copyService.consumeCopy(COPY_NAME, JsonUtils.toJsonString(new ApplicationListCopy(Map.of("en", "Header"), null)), "1");

    assertEquals(0, logEvents.list.size());
    verify(myApplicationsSettingsService, never()).getSetting(anyString());
  }

  private static String unsignedLine(String settingName, String where, int portletShortcuts, int categoryLinks) {
    return "The copy carried by " + settingName + " on " + where + " is not signed by this platform: " + portletShortcuts
           + " portlet shortcut(s) and " + categoryLinks + " category link(s) are not created";
  }

  private List<String> loggedLines() {
    return logEvents.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
  }

  private void givenTheWindowOnPage(String settingName, String pageReference) {
    when(myApplicationsSettingsService.getSetting(settingName)).thenReturn(new CMSSetting(MyApplicationsSettingsService.SETTING_TYPE,
                                                                                         settingName,
                                                                                         pageReference,
                                                                                         0));
  }

  private ApplicationCopy portlet(long id, Long... categoryIds) {
    ApplicationCopy portlet = copy(id);
    portlet.setType(ApplicationType.PORTLET);
    portlet.setUrl("35");
    portlet.setCategoryIds(categoryIds.length == 0 ? null : List.of(categoryIds));
    return portlet;
  }

  private Map<String, String> preferences(String name, String applicationIds, String payload) {
    Map<String, String> preferences = new LinkedHashMap<>();
    if (name != null) {
      preferences.put(NAME_PREFERENCE, name);
    }
    preferences.put(MyApplicationsSettingsService.LISTING_MODE, "SELECTED");
    preferences.put(MyApplicationsSettingsService.APPLICATION_IDS, applicationIds);
    if (payload != null) {
      preferences.put(DATA_INIT_PREFERENCE, payload);
    }
    return preferences;
  }

  private Application contextApplication(long id, String owner) {
    Application application = appCenterApplication(id);
    application.setContextSettingName(owner);
    application.setContextSpaceId(0L);
    return application;
  }

  private Application appCenterApplication(long id) {
    Application application = new Application();
    application.setId(id);
    application.setTitle("Wiki " + id);
    application.setType(ApplicationType.LINK);
    application.setUrl("https://wiki.example.org/" + id);
    application.setSameTab(true);
    application.setActive(true);
    application.setPermissions(USERS_AUDIENCE);
    lenient().when(applicationCenterService.getApplication(id)).thenReturn(application);
    return application;
  }

  private Application created(long id) {
    Application application = new Application();
    application.setId(id);
    application.setContextSettingName(COPY_NAME);
    return application;
  }

  private ApplicationCopy copy(long id) {
    ApplicationCopy copy = new ApplicationCopy();
    copy.setId(id);
    copy.setTitle("Wiki " + id);
    copy.setType(ApplicationType.LINK);
    copy.setUrl("https://wiki.example.org/" + id);
    copy.setSameTab(true);
    return copy;
  }

  private String payload(Map<String, String> headerTitles, ApplicationCopy... applications) {
    return JsonUtils.toJsonString(new ApplicationListCopy(headerTitles, List.of(applications)));
  }

  private void givenLabels(String objectType, String objectId, String fieldName, Map<Locale, String> labels) throws Exception {
    TranslationField translationField = new TranslationField();
    translationField.setLabels(new HashMap<>(labels));
    lenient().doReturn(translationField).when(translationService).getTranslationField(objectType, objectId, fieldName);
  }

  private ApplicationListCopy listCopy(Map<String, String> copyPreferences) {
    return JsonUtils.fromJsonString(copyPreferences.get(DATA_INIT_PREFERENCE), ApplicationListCopy.class);
  }

  private List<Long> copiedIds(Map<String, String> copyPreferences) {
    return listCopy(copyPreferences).getApplications().stream().map(ApplicationCopy::getId).toList();
  }

}
