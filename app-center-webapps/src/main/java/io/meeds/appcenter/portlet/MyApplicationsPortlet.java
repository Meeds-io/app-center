/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2025 Meeds Association contact@meeds.io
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

import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.portlet.ActionRequest;
import javax.portlet.ActionResponse;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.ReadOnlyException;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.portal.config.model.ApplicationState;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.page.PageKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.portal.pom.spi.portlet.Portlet;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.page.UIPage;
import org.exoplatform.portal.webui.util.Util;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;
import io.meeds.appcenter.service.ApplicationCenterService;
import io.meeds.appcenter.service.MyApplicationsCopyService;
import io.meeds.appcenter.service.MyApplicationsSettingsService;
import io.meeds.social.hidden.service.HiddenApplicationService.WindowWrite;
import io.meeds.social.portlet.CMSPortlet;

public class MyApplicationsPortlet extends CMSPortlet {

  private static final String           APPLICATION_ID = "applicationId";

  private static final String           DRAFT_MARKER   = "_draft_";

  private static final Log              LOG            = ExoLogger.getLogger(MyApplicationsPortlet.class);

  private MyApplicationsSettingsService settingsService;

  private MyApplicationsCopyService     copyService;

  private ApplicationCenterService      applicationCenterService;

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    this.contentType = MyApplicationsSettingsService.SETTING_TYPE;
  }

  @Override
  public void processAction(ActionRequest request, ActionResponse response) throws PortletException, IOException {
    if (isDraftSite()) {
      throw new PortletException("Settings are not written on a draft site");
    }
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    String storageId = uiPortlet == null ? null : uiPortlet.getStorageId();
    if (StringUtils.isBlank(storageId)) {
      throw new PortletException("Settings are written on a saved window only");
    }
    PortletPreferences preferences = request.getPreferences();
    Map<String, String> parameters = new HashMap<>();
    Enumeration<String> parameterNames = request.getParameterNames();
    while (parameterNames.hasMoreElements()) {
      String parameterName = parameterNames.nextElement();
      parameters.put(parameterName, request.getParameter(parameterName));
    }
    String settingName = preferences.getValue(NAME, null);
    try {
      Map<String, String> settings = new LinkedHashMap<>(getSettingsService().getSettingsToStore(settingName,
                                                                                                  getCurrentUsername(),
                                                                                                  parameters));
      MyApplicationsSettingsService.keepFormerStyle(getStoredValues(preferences), settings);
      // Blanked with the settings: a copy the window still carries would be imported over them
      settings.put(DATA_INIT_PREFERENCE_NAME, "");
      WindowWrite<RuntimeException> windowWrite = () -> writeWindowPreferences(storageId, settings);
      if (parameters.containsKey(MyApplicationsSettingsService.ALLOW_HIDE)) {
        getSettingsService().saveHideAllowed(settingName,
                                             getCurrentUsername(),
                                             Boolean.parseBoolean(parameters.get(MyApplicationsSettingsService.ALLOW_HIDE)),
                                             windowWrite);
      } else {
        windowWrite.write();
      }
    } catch (IllegalAccessException e) {
      throw new PortletException("User is not allowed to edit settings", e);
    } catch (IllegalArgumentException e) {
      throw new PortletException("Settings refused: " + e.getMessage(), e);
    }
  }

  /**
   * Writes the window through the portal's layout service on the action's
   * thread, so that it joins the hiding service's transaction: the portal's
   * store after the action would commit on its own
   */
  private void writeWindowPreferences(String storageId, Map<String, String> values) {
    LayoutService layoutService = ExoContainerContext.getService(LayoutService.class);
    ApplicationState state = layoutService.getApplicationModel(storageId).getState();
    Portlet stored = layoutService.load(state);
    Portlet written = stored == null ? new Portlet() : stored;
    values.forEach((name, value) -> written.setValue(name, value));
    layoutService.save(state, written);
  }

  @Override
  protected boolean canEdit(String name, Identity userAclIdentity) {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    // A window with no storage id, as one of a configured shared layout, is never saved
    return !isDraftSite()
           && uiPortlet != null
           && StringUtils.isNotBlank(uiPortlet.getStorageId())
           && getSettingsService().canEditSettings(name, userAclIdentity == null ? null : userAclIdentity.getUserId());
  }

  /**
   * Names a window rendered with no name, a new window or a copy: the name
   * another render stored meanwhile is adopted, so that two first renders of
   * a copy initialize it once, under one name.
   */
  @Override
  protected String generateRandomId() {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    if (uiPortlet == null || StringUtils.isBlank(uiPortlet.getStorageId())) {
      return super.generateRandomId();
    }
    return getCopyService().getOrStoreSettingName(uiPortlet.getStorageId(), () -> generateKindSettingName(uiPortlet));
  }

  @Override
  protected void saveSettingName(String name, String pageReference, long spaceId) {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    String settingPageReference = getKindPageReference(name, pageReference, uiPortlet);
    super.saveSettingName(name, settingPageReference, getWindowKindService().getContextSpaceId(name, settingPageReference));
  }

  /**
   * Deletes, for a window of a section-template draft page named by this
   * render, what the template's earlier editing sessions left. A failure
   * leaves them, and does not fail the render.
   */
  @Override
  protected void postSettingInit(PortletPreferences preferences, String name) {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    if (uiPortlet == null || getWindowKind(uiPortlet) != WindowKind.SECTION_TEMPLATE_DRAFT) {
      return;
    }
    UIPage uiPage = uiPortlet.getAncestorOfType(UIPage.class);
    try {
      getApplicationCenterService().deleteSectionTemplateDraftLeftovers(name, uiPage.getPageId(), getWindowStorageIds(uiPage));
    } catch (RuntimeException e) {
      LOG.warn("Unable to delete the applications earlier sessions of section template draft {} left", uiPage.getPageId(), e);
    }
  }

  /**
   * Writes a preference of the rendered window over its committed
   * preferences: the render's own view of them, read when it started, would
   * restore what another render changed since.
   */
  @Override
  protected void savePreference(String name, String value) {
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    if (uiPortlet == null || StringUtils.isBlank(uiPortlet.getStorageId())) {
      super.savePreference(name, value);
      return;
    }
    getCopyService().saveWindowPreference(uiPortlet.getStorageId(), name, value);
  }

  /**
   * Moves a legacy header title to the window's setting name, then consumes
   * what a copy of a window carries, at the first render that finds it, and
   * at each render until it is consumed: the applications it carries are
   * created in the copy's own context, its list names them, and data.init is
   * blanked. Nothing is created on a draft site, whose windows keep their own
   * setting. A failure is logged and the render goes on with the window's
   * list as it is.
   */
  @Override
  protected void setViewRequestAttributes(String name, RenderRequest request, RenderResponse response) {
    // Read by every render, before the copy of a window's data, which returns early
    String username = request.getRemoteUser();
    boolean allowHide = getSettingsService().isHideAllowed(name, username);
    request.setAttribute(MyApplicationsSettingsService.ALLOW_HIDE, allowHide);
    request.setAttribute("hidden", allowHide && getSettingsService().isHidden(name, username));
    PortletPreferences preferences = request.getPreferences();
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    String legacyApplicationId = preferences.getValue(APPLICATION_ID, null);
    if (StringUtils.isNotBlank(legacyApplicationId)) {
      // Not part of the copy: a list copied on 7.2 keeps its source's name and its title
      getSettingsService().copyHeaderTitle(legacyApplicationId, name);
      savePreference(APPLICATION_ID, "");
    }
    if (StringUtils.isBlank(preferences.getValue(DATA_INIT_PREFERENCE_NAME, null))
        || isDraftSite()
        || uiPortlet == null
        || StringUtils.isBlank(uiPortlet.getStorageId())) {
      return;
    }
    if (!isSettingOfWindow(name, uiPortlet)) {
      // A name recording another page or layout keeps that block as it is
      savePreference(DATA_INIT_PREFERENCE_NAME, "");
      setRequestPreference(preferences, DATA_INIT_PREFERENCE_NAME, "");
      return;
    }
    try {
      Map<String, String> window = getCopyService().consumeWindowCopy(uiPortlet.getStorageId(), name);
      if (window != null) {
        setRequestPreference(preferences,
                             MyApplicationsSettingsService.APPLICATION_IDS,
                             window.get(MyApplicationsSettingsService.APPLICATION_IDS));
        setRequestPreference(preferences, DATA_INIT_PREFERENCE_NAME, window.get(DATA_INIT_PREFERENCE_NAME));
      }
    } catch (RuntimeException e) {
      LOG.warn("Unable to create the applications the copy {} carries", name, e);
    }
  }

  /**
   * @return whether the setting a window's name records is one of the
   *         window's own kind and place: for a page window, the rendered page,
   *         a draft counting as its page; for a section-template draft window,
   *         its draft page itself; for a site-layout window, a page of the
   *         site whose layout holds it, a draft site counting as its live site
   */
  private boolean isSettingOfWindow(String name, UIPortlet uiPortlet) {
    CMSSetting setting = uiPortlet == null ? null : getSettingsService().getSetting(name);
    UIPage uiPage = Util.getUIPage();
    if (setting == null || uiPage == null) {
      return false;
    }
    WindowKind windowKind = getWindowKind(uiPortlet);
    // A page window could name a site-layout block first rendered on the same page
    if (getWindowKindService().getWindowKind(name) != windowKind) {
      return false;
    }
    String pageReference = getKindPageReference(name, StringUtils.substringBefore(uiPage.getPageId(), DRAFT_MARKER), uiPortlet);
    if (windowKind == WindowKind.SITE_LAYOUT) {
      SiteKey site = getSiteKey(pageReference);
      return site != null && site.equals(getLiveSiteKey(getSiteKey(setting.getPageReference())));
    }
    return StringUtils.equals(setting.getPageReference(), pageReference);
  }

  private static SiteKey getSiteKey(String pageReference) {
    try {
      return StringUtils.isBlank(pageReference) ? null : PageKey.parse(pageReference).getSite();
    } catch (RuntimeException e) {
      // The shared-layout reference names no page
      return null;
    }
  }

  /**
   * @return the storage ids of the windows of a page
   */
  private List<String> getWindowStorageIds(UIPage uiPage) {
    List<UIPortlet> windows = new ArrayList<>();
    uiPage.findComponentOfType(windows, UIPortlet.class);
    return windows.stream().map(UIPortlet::getStorageId).filter(Objects::nonNull).toList();
  }

  private Map<String, String> getStoredValues(PortletPreferences preferences) {
    Map<String, String> stored = new HashMap<>();
    preferences.getMap().forEach((name, values) -> {
      if (values != null && values.length > 0) {
        stored.put(name, values[0]);
      }
    });
    return stored;
  }

  private void setRequestPreference(PortletPreferences preferences, String name, String value) {
    try {
      preferences.setValue(name, value);
    } catch (ReadOnlyException e) {
      LOG.debug("Unable to set preference {} on the rendered window", name, e);
    }
  }

  private String getCurrentUsername() {
    ConversationState conversationState = ConversationState.getCurrent();
    return conversationState == null ? null : conversationState.getIdentity().getUserId();
  }

  private MyApplicationsSettingsService getSettingsService() {
    if (settingsService == null) {
      settingsService = ExoContainerContext.getService(MyApplicationsSettingsService.class);
    }
    return settingsService;
  }

  private MyApplicationsCopyService getCopyService() {
    if (copyService == null) {
      copyService = ExoContainerContext.getService(MyApplicationsCopyService.class);
    }
    return copyService;
  }

  private ApplicationCenterService getApplicationCenterService() {
    if (applicationCenterService == null) {
      applicationCenterService = ExoContainerContext.getService(ApplicationCenterService.class);
    }
    return applicationCenterService;
  }

}
