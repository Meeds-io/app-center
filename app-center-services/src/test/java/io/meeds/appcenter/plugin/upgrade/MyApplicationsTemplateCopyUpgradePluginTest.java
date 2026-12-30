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
package io.meeds.appcenter.plugin.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import org.exoplatform.commons.upgrade.UpgradePluginException;
import org.exoplatform.commons.upgrade.UpgradePluginExecutionContext;
import org.exoplatform.container.configuration.ConfigurationUnmarshaller;
import org.exoplatform.container.xml.ComponentPlugin;
import org.exoplatform.container.xml.Configuration;
import org.exoplatform.container.xml.ExternalComponentPlugins;
import org.exoplatform.portal.config.model.Application;
import org.exoplatform.portal.config.model.Container;
import org.exoplatform.portal.config.model.ModelObject;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.config.model.PersistentApplicationState;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteFilter;
import org.exoplatform.portal.mop.SiteType;
import org.exoplatform.portal.mop.page.PageContext;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.social.attachment.AttachmentService;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.model.ApplicationCopy;
import io.meeds.appcenter.model.ApplicationListCopy;
import io.meeds.appcenter.service.MyApplicationsCopyService;
import io.meeds.appcenter.service.MyApplicationsCopySigner;
import io.meeds.appcenter.service.MyApplicationsCopySignerTest;
import io.meeds.appcenter.storage.PortletWindow;
import io.meeds.appcenter.storage.PortletWindowStorage;
import io.meeds.layout.dao.SectionTemplateDAO;
import io.meeds.layout.entity.SectionTemplateEntity;
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.model.SectionTemplate;
import io.meeds.layout.service.ContainerLayoutService;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.layout.service.PageExtensionDataService;
import io.meeds.layout.service.PageTemplateService;
import io.meeds.layout.service.PortletInstanceService;
import io.meeds.layout.service.SectionTemplateService;
import io.meeds.layout.storage.PageTemplateStorage;
import io.meeds.layout.storage.SectionTemplateLayoutStorage;
import io.meeds.layout.storage.SectionTemplateStorage;
import io.meeds.social.translation.service.TranslationService;
import io.meeds.social.util.JsonUtils;

import jakarta.persistence.EntityManagerFactory;

/**
 * Converts the section and page templates through the layout services, the
 * storages and the repositories of layout on HSQLDB: only a real store tells
 * a template that is saved from one that is not. The Shortcuts windows of the
 * site and space templates are read through the layout service's models and
 * written through the copy service, over a window store held in memory: the
 * portal's storages need a kernel container.
 */
@SpringBootTest(classes = { SectionTemplateService.class, PageTemplateService.class, PageExtensionDataService.class,
    SectionTemplateStorage.class, PageTemplateStorage.class, MyApplicationsTemplateCopyUpgradePluginTest.JpaConfiguration.class })
class MyApplicationsTemplateCopyUpgradePluginTest {

  private static final Path        UPGRADE_CONFIGURATION =
                                                         Path.of("../app-center-webapps/src/main/webapp/WEB-INF/conf/app-center/upgrade-configuration.xml");

  private static final String      UPGRADE_SERVICE       = "org.exoplatform.commons.upgrade.UpgradeProductService";

  private static final String      CONTENT_ID            = "app-center/AppCenterMyApplicationsPortlet";

  @MockitoBean
  private LayoutAclService         layoutAclService;

  @MockitoBean
  private TranslationService       translationService;

  @MockitoBean
  private AttachmentService        attachmentService;

  @MockitoBean
  private LocaleConfigService      localeConfigService;

  @MockitoBean
  private SectionTemplateLayoutStorage sectionTemplateLayoutStorage;

  @MockitoBean
  private ContainerLayoutService   containerLayoutService;

  @MockitoBean
  private PortletInstanceService   portletInstanceService;

  @MockitoBean
  private ListenerService          listenerService;

  @Autowired
  private DataSource               dataSource;

  @Autowired
  private SectionTemplateService   sectionTemplateService;

  @Autowired
  private PageTemplateService      pageTemplateService;

  private MyApplicationsCopySigner signer;

  private MyApplicationsTemplateCopyUpgradePlugin plugin;

  private final LayoutService      layoutService         = mock(LayoutService.class);

  private final PortletWindowStorage windowStorage       = mock(PortletWindowStorage.class);

  /** The template sites the layout service lists, by type */
  private final Map<SiteType, List<PortalConfig>> templateSites = new HashMap<>();

  /** The preferences each window holds as committed, by storage id */
  private final Map<String, Map<String, String>> windows = new HashMap<>();

  /** The content id the layout service resolves for each window, by storage id */
  private final Map<String, String> windowContentIds = new HashMap<>();

  /** The preferences each write of a window was given */
  private final List<Map<String, String>> windowWrites = new ArrayList<>();

  /** The windows whose write fails, by storage id */
  private final Set<String> failingWrites = new HashSet<>();

  @BeforeEach
  void setUp() throws Exception {
    // The columns are large texts on a real database; the generated ones are 255 characters
    try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
      statement.execute("ALTER TABLE LAYOUT_SECTION_TEMPLATE ALTER COLUMN CONTENT SET DATA TYPE VARCHAR(100000)");
      statement.execute("ALTER TABLE LAYOUT_PAGE_TEMPLATES ALTER COLUMN CONTENT SET DATA TYPE VARCHAR(100000)");
    }
    signer = MyApplicationsCopySignerTest.signerWithKey("0123456789abcdef");
    ComponentPlugin declaration = getDeclaration();
    plugin = spy(new MyApplicationsTemplateCopyUpgradePlugin(declaration.getInitParams()));
    doNothing().when(plugin).awaitServerStartup();
    doReturn(sectionTemplateService).when(plugin).sectionTemplateService();
    doReturn(pageTemplateService).when(plugin).pageTemplateService();
    doReturn(signer).when(plugin).copySigner();
    MyApplicationsCopyService copyService = new MyApplicationsCopyService();
    ReflectionTestUtils.setField(copyService, "windowStorage", windowStorage);
    doReturn(layoutService).when(plugin).layoutService();
    doReturn(copyService).when(plugin).copyService();
    when(layoutService.getSites(any(SiteFilter.class))).thenAnswer(invocation -> templateSites.getOrDefault(invocation.<SiteFilter> getArgument(0)
                                                                                                                      .getSiteType(),
                                                                                                          List.of()));
    when(layoutService.getId(any())).thenAnswer(invocation -> {
      PersistentApplicationState state = invocation.getArgument(0);
      return state == null ? null : windowContentIds.get(state.getStorageId());
    });
    doAnswer(invocation -> {
      String storageId = invocation.getArgument(0);
      PortletWindow window = mock(PortletWindow.class);
      when(window.getPreferences()).thenAnswer(read -> new HashMap<>(windows.getOrDefault(storageId, Map.of())));
      doAnswer(write -> {
        if (failingWrites.contains(storageId)) {
          throw new RuntimeException("window " + storageId + " write refused"); // NOSONAR a write failing inside the window task
        }
        Map<String, String> values = write.getArgument(0);
        windowWrites.add(values);
        windows.computeIfAbsent(storageId, id -> new HashMap<>()).putAll(values);
        return null;
      }).when(window).savePreferences(any());
      return invocation.<Function<PortletWindow, ?>> getArgument(1).apply(window);
    }).when(windowStorage).callOnWindow(any(), any(), any());
    sectionTemplateService.getSectionTemplates().forEach(t -> deleteSection(t.getId()));
    pageTemplateService.getPageTemplates().forEach(t -> deletePage(t.getId()));
  }

  @Test
  void runsOnceAndAsynchronouslyWhateverTheVersion() throws Exception {
    assertTrue(plugin.isExecuteOnlyOnce());
    assertTrue(plugin.isAsyncUpgradeExecution());
    assertTrue(plugin.shouldProceedToUpgrade("7.3.0", "7.2.0", new UpgradePluginExecutionContext("7.2.0", 0)));
    assertFalse(plugin.shouldProceedToUpgrade("7.4.0", "7.3.0", new UpgradePluginExecutionContext("7.3.0", 1)));
  }

  /**
   * An unsigned copy held by a stored section template or page template is
   * signed with no creator, and verifies: fails the mutant converting none,
   * or signing for a creator
   */
  @Test
  void signsTheUnsignedCopiesOfStoredTemplatesWithNoCreator() {
    long sectionId = createSection(layout(unsignedPayload()), false);
    long pageId = createPage(layout(unsignedPayload()), false);

    plugin.processUpgrade("7.2.0", "7.3.0");

    ApplicationListCopy section = storedCopy(sectionTemplateService.getSectionTemplate(sectionId).getContent());
    ApplicationListCopy page = storedCopy(pageTemplateService.getPageTemplate(pageId).getContent());
    for (ApplicationListCopy copy : List.of(section, page)) {
      assertNotNull(copy.getSignature());
      assertNull(copy.getCreator());
      assertTrue(signer.isValid(copy));
      assertEquals(ApplicationType.PORTLET, copy.getApplications().get(0).getType());
      assertEquals("35", copy.getApplications().get(0).getUrl());
      assertEquals(List.of(3L), copy.getApplications().get(0).getCategoryIds());
    }
  }

  /**
   * A second run changes nothing: fails the mutant signing again a copy that
   * is signed already
   */
  @Test
  void aSecondRunChangesNothing() {
    long sectionId = createSection(layout(unsignedPayload()), false);
    long pageId = createPage(layout(unsignedPayload()), false);
    assertEquals(1, plugin.convertSectionTemplates(sectionTemplateService, signer));
    assertEquals(1, plugin.convertPageTemplates(pageTemplateService, signer));
    String sectionContent = sectionTemplateService.getSectionTemplate(sectionId).getContent();
    String pageContent = pageTemplateService.getPageTemplate(pageId).getContent();

    assertEquals(0, plugin.convertSectionTemplates(sectionTemplateService, signer));
    assertEquals(0, plugin.convertPageTemplates(pageTemplateService, signer));

    assertEquals(sectionContent, sectionTemplateService.getSectionTemplate(sectionId).getContent());
    assertEquals(pageContent, pageTemplateService.getPageTemplate(pageId).getContent());
  }

  /**
   * A copy signed for a user, an unreadable one, a template with no Shortcuts
   * window and another portlet's data.init are left as they are
   */
  @Test
  void leavesWhatItDoesNotConvertAsItIs() {
    ApplicationListCopy signedByUser = copy();
    signer.sign(signedByUser, "alice");
    String signedContent = layout(JsonUtils.toJsonString(signedByUser));
    String unreadableContent = layout("not json");
    String noWindowContent = "{\"children\":[{\"contentId\":\"other/Portlet\",\"preferences\":[{\"name\":\"data.init\",\"value\":\""
                             + escaped(unsignedPayload()) + "\"}]}]}";
    long signedId = createSection(signedContent, false);
    long unreadableId = createSection(unreadableContent, false);
    long otherId = createSection(noWindowContent, false);
    long emptyId = createSection(null, false);

    assertEquals(0, plugin.convertSectionTemplates(sectionTemplateService, signer));

    assertEquals(signedContent, sectionTemplateService.getSectionTemplate(signedId).getContent());
    assertEquals(unreadableContent, sectionTemplateService.getSectionTemplate(unreadableId).getContent());
    assertEquals(noWindowContent, sectionTemplateService.getSectionTemplate(otherId).getContent());
    assertNull(sectionTemplateService.getSectionTemplate(emptyId).getContent());
  }

  /**
   * A system section template or page template an administrator edited holds
   * its copy as any other template does: it is converted and stays a system
   * template. Fails the mutant skipping the system templates
   */
  @Test
  void convertsTheSystemTemplatesToo() {
    long sectionId = createSection(layout(unsignedPayload()), true);
    long pageId = createPage(layout(unsignedPayload()), true);

    plugin.processUpgrade("7.2.0", "7.3.0");

    SectionTemplate section = sectionTemplateService.getSectionTemplate(sectionId);
    PageTemplate page = pageTemplateService.getPageTemplate(pageId);
    assertTrue(section.isSystem());
    assertTrue(page.isSystem());
    assertTrue(signer.isValid(storedCopy(section.getContent())));
    assertTrue(signer.isValid(storedCopy(page.getContent())));
  }

  /**
   * The Shortcuts windows of a site template, on its pages, at any depth, and
   * in its own layout, hold their unsigned copy signed with no creator, the
   * window's other preferences left as they are. Fails the mutant dropping
   * the walk of the site templates
   */
  @Test
  void signsTheUnsignedCopiesOfTheSiteTemplateWindowsWithNoCreator() {
    givenTemplateSite(SiteType.PORTAL_TEMPLATE,
                      "customSite",
                      container(shortcutsWindow("101", unsignedPayload())),
                      page(container(shortcutsWindow("102", unsignedPayload()))),
                      page(shortcutsWindow("103", unsignedPayload())));

    plugin.processUpgrade("7.2.0", "7.3.0");

    for (String storageId : List.of("101", "102", "103")) {
      assertSignedWithNoCreator(storageId);
    }
  }

  /**
   * The same for a space template, which the layout service lists under its
   * own site type. Fails the mutants dropping the walk of the space templates
   * and listing them as site templates
   */
  @Test
  void signsTheUnsignedCopiesOfTheSpaceTemplateWindowsWithNoCreator() {
    givenTemplateSite(SiteType.GROUP_TEMPLATE,
                      "customSpace",
                      container(),
                      page(container(shortcutsWindow("201", unsignedPayload()))),
                      page(shortcutsWindow("202", unsignedPayload())));

    plugin.processUpgrade("7.2.0", "7.3.0");

    assertSignedWithNoCreator("201");
    assertSignedWithNoCreator("202");
  }

  /**
   * A copy signed for a user, an unreadable one, a window already consumed, a
   * window with no copy, a window without a storage id or without a state and
   * another portlet's data.init are left as they are, and nothing is written
   * for them
   */
  @Test
  void leavesTheWindowsItDoesNotConvertAsIs() {
    ApplicationListCopy signedByUser = copy();
    signer.sign(signedByUser, "alice");
    String signed = JsonUtils.toJsonString(signedByUser);
    givenTemplateSite(SiteType.PORTAL_TEMPLATE,
                      "customSite",
                      container(),
                      page(shortcutsWindow("111", signed),
                           shortcutsWindow("112", "not json"),
                           shortcutsWindow("113", ""),
                           shortcutsWindow("114", null),
                           window("115", "other/Portlet", unsignedPayload()),
                           shortcutsWindow(null, unsignedPayload()),
                           withoutState(shortcutsWindow("116", unsignedPayload()))));

    assertEquals(0, plugin.convertSiteTemplates(layoutService, copyService(), signer));

    assertEquals(signed, windows.get("111").get("data.init"));
    assertEquals("not json", windows.get("112").get("data.init"));
    assertEquals("", windows.get("113").get("data.init"));
    assertNull(windows.get("114"));
    assertEquals(unsignedPayload(), windows.get("115").get("data.init"));
    assertEquals(unsignedPayload(), windows.get("116").get("data.init"));
    assertTrue(windowWrites.isEmpty());
    // A window with no storage id has no preferences to read, and one with no
    // state has no portlet to name: neither is looked up
    verify(windowStorage, never()).callOnWindow(isNull(), any(), any());
    verify(layoutService, never()).getId(isNull());
  }

  /**
   * A second run changes nothing: fails the mutant signing again a copy that
   * is signed already
   */
  @Test
  void aSecondRunChangesNothingInTheTemplateSites() {
    givenTemplateSite(SiteType.PORTAL_TEMPLATE, "customSite", container(), page(shortcutsWindow("121", unsignedPayload())));
    givenTemplateSite(SiteType.GROUP_TEMPLATE, "customSpace", container(), page(shortcutsWindow("122", unsignedPayload())));
    assertEquals(1, plugin.convertSiteTemplates(layoutService, copyService(), signer));
    assertEquals(1, plugin.convertSpaceTemplates(layoutService, copyService(), signer));
    String siteCopy = windows.get("121").get("data.init");
    String spaceCopy = windows.get("122").get("data.init");
    windowWrites.clear();

    assertEquals(0, plugin.convertSiteTemplates(layoutService, copyService(), signer));
    assertEquals(0, plugin.convertSpaceTemplates(layoutService, copyService(), signer));

    assertEquals(siteCopy, windows.get("121").get("data.init"));
    assertEquals(spaceCopy, windows.get("122").get("data.init"));
    assertTrue(windowWrites.isEmpty());
  }

  /** A template whose Shortcuts window sits in a nested container is converted */
  @Test
  void convertsAWindowOfANestedContainer() {
    String content = "{\"children\":[{\"children\":[{\"contentId\":\"" + CONTENT_ID
                     + "\",\"preferences\":[{\"name\":\"data.init\",\"value\":\"" + escaped(unsignedPayload()) + "\"}]}]}]}";
    long id = createSection(content, false);

    assertEquals(1, plugin.convertSectionTemplates(sectionTemplateService, signer));

    String stored = sectionTemplateService.getSectionTemplate(id).getContent();
    Map<?, ?> window = (Map<?, ?>) ((List<?>) ((Map<?, ?>) ((List<?>) JsonUtils.fromJsonString(stored, Map.class).get("children")).get(0)).get("children")).get(0);
    String value = (String) ((Map<?, ?>) ((List<?>) window.get("preferences")).get(0)).get("value");
    assertTrue(signer.isValid(JsonUtils.fromJsonString(value, ApplicationListCopy.class)));
  }

  /**
   * A template edited after the templates were listed is converted from what
   * is stored when its turn comes, and keeps the edit: fails the mutant
   * converting the listed template, which saves its earlier content and
   * category over the edit
   */
  @Test
  void aSectionTemplateEditedAfterTheListingKeepsItsEdit() throws Exception {
    long id = createSection(layout(unsignedPayload()), false);
    List<SectionTemplate> listed = sectionTemplateService.getSectionTemplates();
    SectionTemplate edited = sectionTemplateService.getSectionTemplate(id);
    edited.setCategory("edited");
    edited.setContent(layout(JsonUtils.toJsonString(copy("Edited"))));
    sectionTemplateService.updateSectionTemplate(edited);
    SectionTemplateService staleListing = spy(sectionTemplateService);
    doReturn(listed).when(staleListing).getSectionTemplates();

    assertEquals(1, plugin.convertSectionTemplates(staleListing, signer));

    SectionTemplate stored = sectionTemplateService.getSectionTemplate(id);
    assertEquals("edited", stored.getCategory());
    ApplicationListCopy copy = storedCopy(stored.getContent());
    assertEquals("Edited", copy.getApplications().get(0).getTitle());
    assertTrue(signer.isValid(copy));
  }

  @Test
  void aPageTemplateEditedAfterTheListingKeepsItsEdit() throws Exception {
    long id = createPage(layout(unsignedPayload()), false);
    List<PageTemplate> listed = pageTemplateService.getPageTemplates();
    PageTemplate edited = pageTemplateService.getPageTemplate(id);
    edited.setCategory("edited");
    edited.setContent(layout(JsonUtils.toJsonString(copy("Edited"))));
    pageTemplateService.updatePageTemplate(edited);
    PageTemplateService staleListing = spy(pageTemplateService);
    doReturn(listed).when(staleListing).getPageTemplates();

    assertEquals(1, plugin.convertPageTemplates(staleListing, signer));

    PageTemplate stored = pageTemplateService.getPageTemplate(id);
    assertEquals("edited", stored.getCategory());
    ApplicationListCopy copy = storedCopy(stored.getContent());
    assertEquals("Edited", copy.getApplications().get(0).getTitle());
    assertTrue(signer.isValid(copy));
  }

  /**
   * A template deleted after the templates were listed is skipped and the
   * others are converted: fails the mutant converting a template the re-read
   * does not find
   */
  @Test
  void aTemplateDeletedAfterTheListingIsSkipped() {
    long deletedSection = createSection(layout(unsignedPayload()), false);
    long keptSection = createSection(layout(unsignedPayload()), false);
    long deletedPage = createPage(layout(unsignedPayload()), false);
    long keptPage = createPage(layout(unsignedPayload()), false);
    List<SectionTemplate> listedSections = sectionTemplateService.getSectionTemplates();
    List<PageTemplate> listedPages = pageTemplateService.getPageTemplates();
    deleteSection(deletedSection);
    deletePage(deletedPage);
    SectionTemplateService staleSections = spy(sectionTemplateService);
    doReturn(listedSections).when(staleSections).getSectionTemplates();
    PageTemplateService stalePages = spy(pageTemplateService);
    doReturn(listedPages).when(stalePages).getPageTemplates();

    assertEquals(1, plugin.convertSectionTemplates(staleSections, signer));
    assertEquals(1, plugin.convertPageTemplates(stalePages, signer));

    assertTrue(signer.isValid(storedCopy(sectionTemplateService.getSectionTemplate(keptSection).getContent())));
    assertTrue(signer.isValid(storedCopy(pageTemplateService.getPageTemplate(keptPage).getContent())));
    assertNull(sectionTemplateService.getSectionTemplate(deletedSection));
    assertNull(pageTemplateService.getPageTemplate(deletedPage));
  }

  /**
   * A window write that fails among passing ones fails the upgrade, which the
   * framework then does not record as done: the windows converted before it
   * stay converted, and a later run, once the write passes, converts the
   * others and writes none of the converted ones again. Fails the mutants that
   * log a failed write and carry on, in the plugin's entry point or in the
   * walk of the windows
   */
  @Test
  void aWindowWriteThatFailsFailsTheUpgradeAndKeepsTheWindowsConvertedBefore() {
    givenTemplateSite(SiteType.PORTAL_TEMPLATE,
                      "customSite",
                      container(shortcutsWindow("301", unsignedPayload())),
                      page(shortcutsWindow("302", unsignedPayload())),
                      page(shortcutsWindow("303", unsignedPayload())));
    failingWrites.add("302");

    UpgradePluginException failure = assertThrows(UpgradePluginException.class, () -> plugin.processUpgrade("7.2.0", "7.3.0"));

    assertEquals(RuntimeException.class, failure.getCause().getClass());
    assertEquals("window 302 write refused", failure.getCause().getMessage());
    assertSignedWithNoCreator("301");
    assertEquals(unsignedPayload(), windows.get("302").get("data.init"));

    failingWrites.clear();
    plugin.processUpgrade("7.2.0", "7.3.0");

    for (String storageId : List.of("301", "302", "303")) {
      assertSignedWithNoCreator(storageId);
    }
    assertEquals(3, windowWrites.size());
  }

  /**
   * A section template whose update fails among passing ones fails the
   * upgrade, and the templates saved before it stay converted: fails the
   * mutants that log the failure and carry on, in the plugin's entry point or
   * in the conversion of the section templates
   */
  @Test
  void aSectionTemplateUpdateThatFailsFailsTheUpgradeAndKeepsTheTemplatesConvertedBefore() throws Exception {
    List<Long> ids = List.of(createSection(layout(unsignedPayload()), false),
                             createSection(layout(unsignedPayload()), false),
                             createSection(layout(unsignedPayload()), false));
    List<Long> updated = new ArrayList<>();
    SectionTemplateService failing = spy(sectionTemplateService);
    doAnswer(invocation -> {
      SectionTemplate template = invocation.getArgument(0);
      if (!updated.isEmpty()) {
        throw new IllegalStateException("update of " + template.getId() + " refused");
      }
      updated.add(template.getId());
      return invocation.callRealMethod();
    }).when(failing).updateSectionTemplate(any());
    doReturn(failing).when(plugin).sectionTemplateService();

    UpgradePluginException failure = assertThrows(UpgradePluginException.class, () -> plugin.processUpgrade("7.2.0", "7.3.0"));

    assertInstanceOf(IllegalStateException.class, failure.getCause());
    assertEquals(1, updated.size());
    for (long id : ids) {
      ApplicationListCopy copy = storedCopy(sectionTemplateService.getSectionTemplate(id).getContent());
      if (updated.contains(id)) {
        assertTrue(signer.isValid(copy), "section template " + id);
      } else {
        assertNull(copy.getSignature(), "section template " + id);
      }
    }

    doReturn(sectionTemplateService).when(plugin).sectionTemplateService();
    plugin.processUpgrade("7.2.0", "7.3.0");

    for (long id : ids) {
      assertTrue(signer.isValid(storedCopy(sectionTemplateService.getSectionTemplate(id).getContent())), "section template " + id);
    }
  }

  /** The same for the page templates */
  @Test
  void aPageTemplateUpdateThatFailsFailsTheUpgradeAndKeepsTheTemplatesConvertedBefore() throws Exception {
    List<Long> ids = List.of(createPage(layout(unsignedPayload()), false),
                             createPage(layout(unsignedPayload()), false),
                             createPage(layout(unsignedPayload()), false));
    List<Long> updated = new ArrayList<>();
    PageTemplateService failing = spy(pageTemplateService);
    doAnswer(invocation -> {
      PageTemplate template = invocation.getArgument(0);
      if (!updated.isEmpty()) {
        throw new IllegalStateException("update of " + template.getId() + " refused");
      }
      updated.add(template.getId());
      return invocation.callRealMethod();
    }).when(failing).updatePageTemplate(any());
    doReturn(failing).when(plugin).pageTemplateService();

    UpgradePluginException failure = assertThrows(UpgradePluginException.class, () -> plugin.processUpgrade("7.2.0", "7.3.0"));

    assertInstanceOf(IllegalStateException.class, failure.getCause());
    assertEquals(1, updated.size());
    for (long id : ids) {
      ApplicationListCopy copy = storedCopy(pageTemplateService.getPageTemplate(id).getContent());
      if (updated.contains(id)) {
        assertTrue(signer.isValid(copy), "page template " + id);
      } else {
        assertNull(copy.getSignature(), "page template " + id);
      }
    }

    doReturn(pageTemplateService).when(plugin).pageTemplateService();
    plugin.processUpgrade("7.2.0", "7.3.0");

    for (long id : ids) {
      assertTrue(signer.isValid(storedCopy(pageTemplateService.getPageTemplate(id).getContent())), "page template " + id);
    }
  }

  /**
   * With the platform's signing key unavailable, a copy that needs signing
   * fails the upgrade, in each place the upgrade looks for one, and nothing is
   * written: the upgrade is not recorded as done over copies it left unsigned.
   * Fails the mutant that reads a copy still unsigned after signing as nothing
   * to sign
   */
  @Test
  void anUnavailableSigningKeyFailsTheUpgradeAndWritesNothing() {
    long sectionId = createSection(layout(unsignedPayload()), false);
    long pageId = createPage(layout(unsignedPayload()), false);
    givenTemplateSite(SiteType.PORTAL_TEMPLATE, "customSite", container(), page(shortcutsWindow("401", unsignedPayload())));
    givenTemplateSite(SiteType.GROUP_TEMPLATE, "customSpace", container(), page(shortcutsWindow("402", unsignedPayload())));
    String sectionContent = sectionTemplateService.getSectionTemplate(sectionId).getContent();
    String pageContent = pageTemplateService.getPageTemplate(pageId).getContent();
    MyApplicationsCopySigner noKey = new MyApplicationsCopySigner();
    doReturn(noKey).when(plugin).copySigner();

    UpgradePluginException failure = assertThrows(UpgradePluginException.class, () -> plugin.processUpgrade("7.2.0", "7.3.0"));

    assertInstanceOf(IllegalStateException.class, failure.getCause());
    assertTrue(failure.getCause().getMessage().contains("signing key"));
    // A run stops at the first copy it cannot sign: each place is tried on its own
    assertThrows(IllegalStateException.class, () -> plugin.convertSectionTemplates(sectionTemplateService, noKey));
    assertThrows(IllegalStateException.class, () -> plugin.convertPageTemplates(pageTemplateService, noKey));
    assertThrows(IllegalStateException.class, () -> plugin.convertSiteTemplates(layoutService, copyService(), noKey));
    assertThrows(IllegalStateException.class, () -> plugin.convertSpaceTemplates(layoutService, copyService(), noKey));
    assertEquals(sectionContent, sectionTemplateService.getSectionTemplate(sectionId).getContent());
    assertEquals(pageContent, pageTemplateService.getPageTemplate(pageId).getContent());
    assertEquals(unsignedPayload(), windows.get("401").get("data.init"));
    assertEquals(unsignedPayload(), windows.get("402").get("data.init"));
    assertTrue(windowWrites.isEmpty());
  }

  /**
   * The key is needed only by a copy that needs signing: with it unavailable,
   * a signed copy, an unreadable one and a window with no copy fail nothing
   */
  @Test
  void anUnavailableSigningKeyFailsNothingWhenNoCopyNeedsSigning() {
    ApplicationListCopy signedByUser = copy();
    signer.sign(signedByUser, "alice");
    String signed = JsonUtils.toJsonString(signedByUser);
    createSection(layout(signed), false);
    createPage(layout("not json"), false);
    givenTemplateSite(SiteType.PORTAL_TEMPLATE,
                      "customSite",
                      container(),
                      page(shortcutsWindow("411", signed), shortcutsWindow("412", "not json"), shortcutsWindow("413", null)));
    doReturn(new MyApplicationsCopySigner()).when(plugin).copySigner();

    plugin.processUpgrade("7.2.0", "7.3.0");

    assertEquals(signed, windows.get("411").get("data.init"));
    assertTrue(windowWrites.isEmpty());
  }

  private void assertSignedWithNoCreator(String storageId) {
    String window = "window " + storageId;
    Map<String, String> preferences = windows.get(storageId);
    ApplicationListCopy copy = JsonUtils.fromJsonString(preferences.get("data.init"), ApplicationListCopy.class);
    assertNotNull(copy.getSignature(), window + " holds an unsigned copy");
    assertNull(copy.getCreator(), window);
    assertTrue(signer.isValid(copy), window);
    assertEquals(ApplicationType.PORTLET, copy.getApplications().get(0).getType(), window);
    assertEquals("35", copy.getApplications().get(0).getUrl(), window);
    assertEquals(List.of(3L), copy.getApplications().get(0).getCategoryIds(), window);
    assertEquals("Untitled-" + storageId, preferences.get("name"), window);
    assertEquals(2, preferences.size(), window);
  }

  private MyApplicationsCopyService copyService() {
    return plugin.copyService();
  }

  private Application shortcutsWindow(String storageId, String payload) {
    return window(storageId, CONTENT_ID, payload);
  }

  private Application window(String storageId, String contentId, String payload) {
    Application application = Application.createPortletApplication(storageId);
    application.setState(new PersistentApplicationState(storageId));
    windowContentIds.put(storageId, contentId);
    if (storageId != null && payload != null) {
      windows.put(storageId, new HashMap<>(Map.of("name", "Untitled-" + storageId, "data.init", payload)));
    }
    return application;
  }

  private Application withoutState(Application application) {
    application.setState(null);
    return application;
  }

  private Container container(ModelObject... children) {
    Container container = new Container();
    container.getChildren().addAll(List.of(children));
    return container;
  }

  private Page page(ModelObject... children) {
    Page page = new Page();
    page.getChildren().addAll(List.of(children));
    return page;
  }

  private void givenTemplateSite(SiteType type, String name, Container layout, Page... pages) {
    PortalConfig site = new PortalConfig(type.getName(), name);
    site.setPortalLayout(layout);
    templateSites.computeIfAbsent(type, t -> new ArrayList<>()).add(site);
    List<PageContext> pageContexts = new ArrayList<>();
    for (int i = 0; i < pages.length; i++) {
      PageKey pageKey = new PageKey(type, name, "page" + i);
      pageContexts.add(new PageContext(pageKey, null));
      when(layoutService.getPage(pageKey)).thenReturn(pages[i]);
    }
    when(layoutService.findPages(type.key(name))).thenReturn(pageContexts);
  }

  private ApplicationListCopy storedCopy(String content) {
    Map<?, ?> window = (Map<?, ?>) ((List<?>) JsonUtils.fromJsonString(content, Map.class).get("children")).get(0);
    String value = (String) ((Map<?, ?>) ((List<?>) window.get("preferences")).get(0)).get("value");
    return JsonUtils.fromJsonString(value, ApplicationListCopy.class);
  }

  private ApplicationListCopy copy() {
    return copy("Portlet");
  }

  private ApplicationListCopy copy(String title) {
    ApplicationCopy application = new ApplicationCopy();
    application.setId(1L);
    application.setTitle(title);
    application.setType(ApplicationType.PORTLET);
    application.setUrl("35");
    application.setCategoryIds(List.of(3L));
    return new ApplicationListCopy(Map.of(), List.of(application));
  }

  private String unsignedPayload() {
    return JsonUtils.toJsonString(copy());
  }

  private String layout(String payload) {
    return "{\"children\":[{\"contentId\":\"" + CONTENT_ID + "\",\"preferences\":[{\"name\":\"data.init\",\"value\":\""
           + escaped(payload) + "\"}]}]}";
  }

  private String escaped(String value) {
    return value.replace("\\", "\\\\").replace("\"", "\\\"");
  }

  private long createSection(String content, boolean system) {
    SectionTemplate template = new SectionTemplate();
    template.setCategory("custom");
    template.setContent(content);
    template.setSystem(system);
    return sectionTemplateService.createSectionTemplate(template).getId();
  }

  private long createPage(String content, boolean system) {
    PageTemplate template = new PageTemplate();
    template.setCategory("custom");
    template.setContent(content);
    template.setSystem(system);
    return pageTemplateService.createPageTemplate(template).getId();
  }

  private void deleteSection(long id) {
    try {
      sectionTemplateService.deleteSectionTemplate(id);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private void deletePage(long id) {
    try {
      pageTemplateService.deletePageTemplate(id);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private ComponentPlugin getDeclaration() throws Exception {
    Configuration configuration = new ConfigurationUnmarshaller().unmarshall(UPGRADE_CONFIGURATION.toUri().toURL());
    ExternalComponentPlugins upgradePlugins = configuration.getExternalComponentPlugins(UPGRADE_SERVICE);
    assertNotNull(upgradePlugins);
    return upgradePlugins.getComponentPlugins()
                         .stream()
                         .filter(p -> MyApplicationsTemplateCopyUpgradePlugin.class.getName().equals(p.getType()))
                         .findFirst()
                         .orElseThrow();
  }

  @org.springframework.context.annotation.Configuration
  @EnableJpaRepositories(basePackageClasses = SectionTemplateDAO.class)
  @EnableTransactionManagement
  static class JpaConfiguration {

    @Bean
    DataSource dataSource() {
      return new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.HSQL)
                                          .setName("app-center-template-upgrade")
                                          .build();
    }

    @Bean
    LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
      LocalContainerEntityManagerFactoryBean entityManagerFactory = new LocalContainerEntityManagerFactoryBean();
      entityManagerFactory.setDataSource(dataSource);
      entityManagerFactory.setPackagesToScan(SectionTemplateEntity.class.getPackageName());
      entityManagerFactory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
      entityManagerFactory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "create-drop"));
      return entityManagerFactory;
    }

    @Bean
    PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
      return new JpaTransactionManager(entityManagerFactory);
    }

  }

}
