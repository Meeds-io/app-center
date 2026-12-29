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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.upgrade.UpgradePluginException;
import org.exoplatform.container.configuration.ConfigurationUnmarshaller;
import org.exoplatform.container.xml.ComponentPlugin;
import org.exoplatform.container.xml.Configuration;
import org.exoplatform.container.xml.ExternalComponentPlugins;

import io.meeds.layout.model.PortletInstance;
import io.meeds.layout.model.PortletInstanceDescriptor;
import io.meeds.layout.model.PortletInstanceDescriptorList;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.service.PortletInstanceService;
import io.meeds.layout.util.JsonUtils;

@ExtendWith(MockitoExtension.class)
class MyApplicationsGalleryLookUpgradePluginTest {

  private static final Path      UPGRADE_CONFIGURATION =
                                                       Path.of("../app-center-webapps/src/main/webapp/WEB-INF/conf/app-center/upgrade-configuration.xml");

  private static final Path      PORTLET_INSTANCES     = Path.of("src/main/resources/portlet-instances.json");

  private static final String    UPGRADE_SERVICE       = "org.exoplatform.commons.upgrade.UpgradeProductService";

  @Mock
  private SettingService         settingService;

  @Mock
  private PortletInstanceService portletInstanceService;

  private ComponentPlugin        declaration;

  private MyApplicationsGalleryLookUpgradePlugin plugin;

  @BeforeEach
  void setUp() throws Exception {
    declaration = getDeclaration();
    plugin = new MyApplicationsGalleryLookUpgradePlugin(declaration.getInitParams());
  }

  /** A fresh database imports the entry, an existing one gets the upgrade: both end with the same preferences */
  @Test
  void shipTheUpgradedPreferencesInTheCatalog() throws Exception {
    PortletInstanceDescriptorList catalog = JsonUtils.fromJsonString(Files.readString(PORTLET_INSTANCES),
                                                                     PortletInstanceDescriptorList.class);
    PortletInstanceDescriptor shortcuts = catalog.getDescriptors()
                                                 .stream()
                                                 .filter(d -> MyApplicationsGalleryLookUpgradePlugin.IMPORT_NAME.equals(d.getNameId()))
                                                 .findFirst()
                                                 .orElseThrow();
    assertEquals(toMap(MyApplicationsGalleryLookUpgradePlugin.getGalleryPreferences()), toMap(shortcuts.getPreferences()));
    assertEquals("CARDS", toMap(shortcuts.getPreferences()).get("template"));
  }

  /** A list added from the gallery is new: no header and no See All, which a list with no template keeps on its first pick */
  @Test
  void theGalleryEntryStartsWithNoHeaderAndNoSeeAll() {
    Map<String, String> preferences = toMap(MyApplicationsGalleryLookUpgradePlugin.getGalleryPreferences());
    assertEquals("false", preferences.get("showHeader"));
    assertEquals("false", preferences.get("showSeeMore"));
  }

  @Test
  void upgradeTheImportedEntryWithItsShippedPreferences() throws Exception {
    PortletInstance withEmptyList = shortcutsEntry(7, new ArrayList<>());
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(withEmptyList);

    assertTrue(plugin.upgradeGalleryEntry(settingService, portletInstanceService));

    verify(portletInstanceService).updatePortletInstance(withEmptyList);
    assertEquals(toMap(MyApplicationsGalleryLookUpgradePlugin.getGalleryPreferences()), toMap(withEmptyList.getPreferences()));

    PortletInstance withNoList = shortcutsEntry(8, null);
    recordImport("8");
    when(portletInstanceService.getPortletInstance(8)).thenReturn(withNoList);
    assertTrue(plugin.upgradeGalleryEntry(settingService, portletInstanceService));
    verify(portletInstanceService).updatePortletInstance(withNoList);
  }

  /** The permission upgrade saves the same entry on another thread: neither may read it before the other has saved it */
  @Test
  void readAndSaveTheEntryUnderTheLockOfThePermissionUpgrade() throws Exception {
    PortletInstance entry = shortcutsEntry(7, new ArrayList<>());
    recordImport("7");
    boolean[] held = new boolean[2];
    when(portletInstanceService.getPortletInstance(7)).thenAnswer(invocation -> {
      held[0] = Thread.holdsLock(MyApplicationsPortletInstancePermissionUpgradePlugin.GALLERY_ENTRY_LOCK);
      return entry;
    });
    doAnswer(invocation -> {
      held[1] = Thread.holdsLock(MyApplicationsPortletInstancePermissionUpgradePlugin.GALLERY_ENTRY_LOCK);
      return null;
    }).when(portletInstanceService).updatePortletInstance(entry);

    assertTrue(plugin.upgradeGalleryEntry(settingService, portletInstanceService));

    assertTrue(held[0]);
    assertTrue(held[1]);
  }

  @Test
  void keepAnEntryAnAdministratorChanged() throws Exception {
    List<PortletInstancePreference> changed = new ArrayList<>(List.of(new PortletInstancePreference("template", "ROW")));
    PortletInstance entry = shortcutsEntry(7, changed);
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(entry);

    assertFalse(plugin.upgradeGalleryEntry(settingService, portletInstanceService));

    assertEquals(changed, entry.getPreferences());
    verify(portletInstanceService, never()).updatePortletInstance(any());
  }

  @Test
  void touchNoOtherEntry() throws Exception {
    PortletInstance other = shortcutsEntry(7, new ArrayList<>());
    other.setContentId("app-center/AppCenterAppLauncherPortlet");
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(other);

    assertFalse(plugin.upgradeGalleryEntry(settingService, portletInstanceService));

    assertEquals(List.of(), other.getPreferences());
    verify(portletInstanceService, never()).updatePortletInstance(any());
  }

  @Test
  void doNothingWithoutAnImportedEntry() throws Exception {
    for (String recorded : new String[] { null, "", "0", "abc" }) {
      recordImport(recorded);
      assertFalse(plugin.upgradeGalleryEntry(settingService, portletInstanceService), recorded);
    }
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(null);
    assertFalse(plugin.upgradeGalleryEntry(settingService, portletInstanceService));

    verify(portletInstanceService, never()).updatePortletInstance(any());
  }

  @Test
  void skipAnEntryDeletedBeforeItsSave() throws Exception {
    PortletInstance entry = shortcutsEntry(7, new ArrayList<>());
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(entry);
    when(portletInstanceService.updatePortletInstance(entry)).thenThrow(new ObjectNotFoundException("deleted"));

    assertFalse(plugin.upgradeGalleryEntry(settingService, portletInstanceService));
  }

  @Test
  void upgradeOnceTheServerHasStartedAndReportAFailure() throws Exception {
    PortletInstance entry = shortcutsEntry(7, new ArrayList<>());
    recordImport("7");
    when(portletInstanceService.getPortletInstance(7)).thenReturn(entry);
    MyApplicationsGalleryLookUpgradePlugin upgradePlugin = spy(plugin);
    doNothing().when(upgradePlugin).awaitServerStartup();
    doReturn(settingService).when(upgradePlugin).settingService();
    doReturn(portletInstanceService).when(upgradePlugin).portletInstanceService();

    upgradePlugin.processUpgrade("7.2.0", "7.3.0");

    InOrder inOrder = inOrder(upgradePlugin, portletInstanceService);
    inOrder.verify(upgradePlugin).awaitServerStartup();
    inOrder.verify(portletInstanceService).updatePortletInstance(entry);

    IllegalStateException failure = new IllegalStateException("database unavailable");
    entry.setPreferences(new ArrayList<>());
    when(portletInstanceService.updatePortletInstance(entry)).thenThrow(failure);
    UpgradePluginException exception = assertThrows(UpgradePluginException.class,
                                                    () -> upgradePlugin.processUpgrade("7.2.0", "7.3.0"));
    assertEquals(failure, exception.getCause());
  }

  @Test
  void runOnceAsynchronously() {
    assertEquals("org.exoplatform.social", plugin.getProductGroupId());
    assertTrue(plugin.isExecuteOnlyOnce());
    assertNull(plugin.getTargetVersion());
    assertTrue(plugin.isAsyncUpgradeExecution());
  }

  private void recordImport(String id) {
    doReturn(id == null ? null : SettingValue.create(id)).when(settingService)
                                                         .get(MyApplicationsGalleryLookUpgradePlugin.IMPORT_CONTEXT,
                                                              MyApplicationsGalleryLookUpgradePlugin.IMPORT_SCOPE,
                                                              MyApplicationsGalleryLookUpgradePlugin.IMPORT_NAME);
  }

  private static Map<String, String> toMap(List<PortletInstancePreference> preferences) {
    return preferences.stream().collect(Collectors.toMap(PortletInstancePreference::getName, PortletInstancePreference::getValue));
  }

  private ComponentPlugin getDeclaration() throws Exception {
    Configuration configuration = new ConfigurationUnmarshaller().unmarshall(UPGRADE_CONFIGURATION.toUri().toURL());
    ExternalComponentPlugins upgradePlugins = configuration.getExternalComponentPlugins(UPGRADE_SERVICE);
    assertNotNull(upgradePlugins);
    return upgradePlugins.getComponentPlugins()
                         .stream()
                         .filter(p -> MyApplicationsGalleryLookUpgradePlugin.class.getName().equals(p.getType()))
                         .findFirst()
                         .orElseThrow();
  }

  private PortletInstance shortcutsEntry(long id, List<PortletInstancePreference> preferences) {
    PortletInstance portletInstance = new PortletInstance();
    portletInstance.setId(id);
    portletInstance.setContentId(MyApplicationsPortletInstancePermissionUpgradePlugin.PORTLET_CONTENT_ID);
    portletInstance.setPreferences(preferences);
    return portletInstance;
  }

}
