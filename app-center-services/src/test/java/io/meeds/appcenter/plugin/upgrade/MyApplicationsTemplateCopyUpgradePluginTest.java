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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import org.exoplatform.commons.upgrade.UpgradePluginExecutionContext;
import org.exoplatform.container.configuration.ConfigurationUnmarshaller;
import org.exoplatform.container.xml.ComponentPlugin;
import org.exoplatform.container.xml.Configuration;
import org.exoplatform.container.xml.ExternalComponentPlugins;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.social.attachment.AttachmentService;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.model.ApplicationCopy;
import io.meeds.appcenter.model.ApplicationListCopy;
import io.meeds.appcenter.service.MyApplicationsCopySigner;
import io.meeds.appcenter.service.MyApplicationsCopySignerTest;
import io.meeds.layout.dao.SectionTemplateDAO;
import io.meeds.layout.entity.SectionTemplateEntity;
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.model.SectionTemplate;
import io.meeds.layout.service.ContainerLayoutService;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.layout.service.PageTemplateService;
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
 * a template that is saved from one that is not.
 */
@SpringBootTest(classes = { SectionTemplateService.class, PageTemplateService.class, SectionTemplateStorage.class,
    PageTemplateStorage.class, MyApplicationsTemplateCopyUpgradePluginTest.JpaConfiguration.class })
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
  private ListenerService          listenerService;

  @Autowired
  private DataSource               dataSource;

  @Autowired
  private SectionTemplateService   sectionTemplateService;

  @Autowired
  private PageTemplateService      pageTemplateService;

  private MyApplicationsCopySigner signer;

  private MyApplicationsTemplateCopyUpgradePlugin plugin;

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
   * window, a system template and another portlet's data.init are left as
   * they are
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
    long systemId = createSection(layout(unsignedPayload()), true);
    long emptyId = createSection(null, false);

    assertEquals(0, plugin.convertSectionTemplates(sectionTemplateService, signer));

    assertEquals(signedContent, sectionTemplateService.getSectionTemplate(signedId).getContent());
    assertEquals(unreadableContent, sectionTemplateService.getSectionTemplate(unreadableId).getContent());
    assertEquals(noWindowContent, sectionTemplateService.getSectionTemplate(otherId).getContent());
    assertEquals(layout(unsignedPayload()), sectionTemplateService.getSectionTemplate(systemId).getContent());
    assertNull(sectionTemplateService.getSectionTemplate(emptyId).getContent());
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
