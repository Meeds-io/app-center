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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.upgrade.UpgradePluginException;
import org.exoplatform.commons.upgrade.UpgradeProductPlugin;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.monitor.jvm.ServerStartupWaiter;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.appcenter.service.MyApplicationsSettingsService;
import io.meeds.layout.model.PortletInstance;
import io.meeds.layout.model.PortletInstancePreference;
import io.meeds.layout.service.PortletInstanceService;

/**
 * Gives the Shortcuts entry of the app gallery of an existing database the
 * look options a fresh database imports from portlet-instances.json, so that a
 * list added from the gallery starts as a new list of cards. Only the entry
 * the gallery import recorded is changed, and only while it still has the
 * empty preferences it was shipped with: an entry an administrator changed is
 * kept. Asynchronous and run after the server startup, as
 * {@link MyApplicationsPortletInstancePermissionUpgradePlugin}, whose
 * comment gives the reasons.
 */
public class MyApplicationsGalleryLookUpgradePlugin extends UpgradeProductPlugin {

  public static final String  IMPORT_NAME    = "AppCenterMyApplicationsPortlet";

  // Where layout's PortletInstanceImportService records the id of the entry it imported
  static final Context        IMPORT_CONTEXT = Context.GLOBAL.id("PORTLET_INSTANCE");

  static final Scope          IMPORT_SCOPE   = Scope.APPLICATION.id("PORTLET_INSTANCE_IMPORT");

  private static final Log    LOG            = ExoLogger.getLogger(MyApplicationsGalleryLookUpgradePlugin.class);

  private static final String DESCRIPTION    = "Shortcuts gallery entry look upgrade";

  public MyApplicationsGalleryLookUpgradePlugin(InitParams initParams) {
    super(initParams);
  }

  /**
   * @return the preferences of the gallery entry: a new list of cards, with no
   *         header
   */
  public static List<PortletInstancePreference> getGalleryPreferences() {
    Map<String, String> picked = new LinkedHashMap<>(MyApplicationsSettingsService.getPickedDisplay(Map.of(),
                                                                                                    MyApplicationsSettingsService.TEMPLATE_CARDS));
    // A list with no template keeps its 'see more' on its first pick, a new one starts without
    picked.put(MyApplicationsSettingsService.SHOW_SEE_MORE, "false");
    picked.put(MyApplicationsSettingsService.SHOW_HEADER, "false");
    List<PortletInstancePreference> preferences = new ArrayList<>();
    picked.forEach((name, value) -> preferences.add(new PortletInstancePreference(name, value)));
    return preferences;
  }

  @Override
  public void processUpgrade(String oldVersion, String newVersion) {
    try {
      awaitServerStartup();
      boolean upgraded = upgradeGalleryEntry(settingService(), portletInstanceService());
      LOG.info("{}: the Shortcuts gallery entry was {}", DESCRIPTION, upgraded ? "given the new look options" : "left as it was");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new UpgradePluginException(DESCRIPTION + " was interrupted, " + retryMessage(oldVersion), e);
    } catch (Exception e) {
      throw new UpgradePluginException(DESCRIPTION + " did not complete, " + retryMessage(oldVersion), e);
    }
  }

  boolean upgradeGalleryEntry(SettingService settingService, PortletInstanceService portletInstanceService) {
    synchronized (MyApplicationsPortletInstancePermissionUpgradePlugin.GALLERY_ENTRY_LOCK) {
      return upgradeGalleryEntry(portletInstanceService, getImportedId(settingService));
    }
  }

  private boolean upgradeGalleryEntry(PortletInstanceService portletInstanceService, long id) {
    PortletInstance portletInstance = id > 0 ? portletInstanceService.getPortletInstance(id) : null;
    if (!isShippedEntry(portletInstance)) {
      return false;
    }
    portletInstance.setPreferences(getGalleryPreferences());
    try {
      portletInstanceService.updatePortletInstance(portletInstance);
      return true;
    } catch (ObjectNotFoundException e) {
      LOG.debug("{}: portlet instance {} deleted before its upgrade", DESCRIPTION, id, e);
      return false;
    }
  }

  private long getImportedId(SettingService settingService) {
    SettingValue<?> value = settingService.get(IMPORT_CONTEXT, IMPORT_SCOPE, IMPORT_NAME);
    String id = value == null || value.getValue() == null ? null : value.getValue().toString();
    return StringUtils.isNumeric(id) ? Long.parseLong(id) : 0;
  }

  private boolean isShippedEntry(PortletInstance portletInstance) {
    return portletInstance != null
           && StringUtils.equals(MyApplicationsPortletInstancePermissionUpgradePlugin.PORTLET_CONTENT_ID,
                                 portletInstance.getContentId())
           && (portletInstance.getPreferences() == null || portletInstance.getPreferences().isEmpty());
  }

  private String retryMessage(String oldVersion) {
    return "it will be attempted again at a startup on a version later than " + oldVersion;
  }

  void awaitServerStartup() throws InterruptedException {
    ServerStartupWaiter.awaitServerStartup(PortalContainer.getInstance(), DESCRIPTION);
  }

  SettingService settingService() {
    return ExoContainerContext.getService(SettingService.class);
  }

  PortletInstanceService portletInstanceService() {
    return ExoContainerContext.getService(PortletInstanceService.class);
  }

}
