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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;

import io.meeds.appcenter.model.Application;
import io.meeds.appcenter.storage.ApplicationCenterStorage;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.model.WindowKind;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.hidden.service.HiddenApplicationService.WindowWrite;
import io.meeds.social.translation.model.TranslationField;
import io.meeds.social.translation.service.TranslationService;

/**
 * Settings of the Shortcuts portlet (AppCenterMyApplicationsPortlet): who may
 * change them, which preferences a settings write may store, and the header
 * title keyed on the portlet's CMS setting name.
 */
@Service
public class MyApplicationsSettingsService {

  public static final String  SETTING_TYPE              = "myApplicationsPortlet";

  /** Application type of the Shortcuts windows a user may hide */
  public static final String  APPLICATION_TYPE          = "myApplications";

  /** Parameter of a settings write telling whether each user may hide the window */
  public static final String  ALLOW_HIDE                = "allowHide";

  public static final String  HEADER_TITLE_FIELD        = "headerTitle";

  public static final String  MAX_APPS_TO_LIST          = "maxAppsToList";

  public static final String  SHOW_HEADER               = "showHeader";

  public static final String  LISTING_MODE              = "listingMode";

  /** Lists the apps each viewer marked as favorite, the default. */
  public static final String  LISTING_MODE_FAVORITES    = "FAVORITES";

  /** Lists the apps chosen in the settings. */
  public static final String  LISTING_MODE_SELECTED     = "SELECTED";

  public static final String  SELECTION_MODE            = "selectionMode";

  /** Lists the apps picked one by one, in applicationIds, the default. */
  public static final String  SELECTION_MODE_MANUAL     = "MANUAL";

  /** Lists the apps of the categories picked. */
  public static final String  SELECTION_MODE_CATEGORY   = "CATEGORY";

  public static final String  APPLICATION_IDS           = "applicationIds";

  public static final String  CATEGORY_IDS              = "categoryIds";

  /**
   * How the apps are displayed: ROW, CARDS or COLUMN. A window with none
   * renders the legacy layout (D3).
   */
  public static final String  TEMPLATE                  = "template";

  public static final String  TEMPLATE_ROW              = "ROW";

  public static final String  TEMPLATE_CARDS            = "CARDS";

  public static final String  TEMPLATE_COLUMN           = "COLUMN";

  public static final String  SHOW_SEE_MORE             = "showSeeMore";

  /** Whether the apps of the CARDS and ROW templates stay on one line, which scrolls, or wrap: a COLUMN has one app per line. */
  public static final String  LIST_IN_ROW               = "listInRow";

  public static final String  SHOW_ICON                 = "showIcon";

  /** The icon size, in pixels. */
  public static final String  ICON_SIZE                 = "iconSize";

  public static final String  SHOW_NAME                 = "showName";

  /** The apps' color, empty for none: the branding's icon color. */
  public static final String  COLOR                     = "color";

  /** Read for a list stored before STYLE, to which it gives its ROW tiles' one: never written anymore. */
  public static final String  OUTLINED                  = "outlined";

  /**
   * How a card, a tile of a ROW or an icon of a COLUMN is drawn: the styles of
   * social's ItemLook.js
   */
  public static final String  STYLE                     = "style";

  public static final String  STYLE_NONE                = "NONE";

  public static final String  STYLE_FILLED              = "FILLED";

  public static final String  STYLE_OUTLINE             = "OUTLINE";

  public static final List<String> STYLES               = List.of(STYLE_NONE, STYLE_FILLED, "TINT", STYLE_OUTLINE);

  public static final String  NEW_LIST_RADIUS           = "8";

  /** The corners of a card, in pixels: one value, or top left, top right, bottom right and bottom left joined by '-'. */
  public static final String  RADIUS                    = "radius";

  /** Whether each app takes its own color, COLOR being the one of an app without any */
  public static final String  APP_COLORS                = "appColors";

  public static final String  NAME_POSITION             = "namePosition";

  public static final String  NAME_INSIDE               = "INSIDE";

  public static final String  NAME_BELOW                = "BELOW";

  /** Whether a light ring surrounds each filled card. */
  public static final String  BORDER                    = "border";

  /** How a card or a ROW's tile moves under the mouse or the keyboard focus. */
  public static final String  HOVER_EFFECT              = "hoverEffect";

  public static final String  HOVER_NONE                = "NONE";

  public static final String  HOVER_SHINE               = "SHINE";

  public static final String  HOVER_LIFT                = "LIFT";

  public static final String  TRANSPARENT_COLOR         = "#00000000";

  public static final List<String> HOVER_EFFECTS        = List.of(HOVER_NONE, HOVER_LIFT, "POP", HOVER_SHINE);

  public static final String  H_ALIGN                   = "hAlign";

  public static final String  V_ALIGN                   = "vAlign";

  public static final String  ALIGN_START               = "START";

  public static final String  ALIGN_CENTER              = "CENTER";

  public static final String  ALIGN_END                 = "END";

  public static final int     MIN_ICON_SIZE             = 12;

  public static final int     MAX_ICON_SIZE             = 80;

  public static final int     MAX_RADIUS                = 120;

  /** Most categories a Shortcuts portlet lists the apps of (D6). */
  public static final int     MAX_LISTED_CATEGORIES     = 100;

  /** The metadata type of social's categories, which social keeps private */
  public static final String  CATEGORY_METADATA_TYPE    = "category";

  public static final int     MIN_APPS_TO_LIST          = 1;

  public static final int     MAX_APPS_TO_LIST_LIMIT    = 100;

  /**
   * Reference a shared-layout window's setting records in place of a page: a
   * window of a configured shared layout has no storage id, so no generated
   * name to carry its kind. It names no page.
   */
  public static final String  SHARED_LAYOUT_REFERENCE   = WindowKindService.SHARED_LAYOUT_REFERENCE;

  private static final Log    LOG                       = ExoLogger.getLogger(MyApplicationsSettingsService.class);

  private static final Pattern DIGITS                   = Pattern.compile("^\\d{1,3}$");

  private static final Pattern ID                       = Pattern.compile("^\\d{1,18}$");

  private static final Pattern RADIUS_VALUE             = Pattern.compile("^\\d{1,3}(?:-\\d{1,3}-\\d{1,3}-\\d{1,3})?$");

  private static final Pattern COLOR_VALUE              = Pattern.compile("^#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$");

  /**
   * The settings a template reads, those of myApplicationsDisplay.js
   * DISPLAY_KEYS, the template itself apart
   */
  public static final List<String> DISPLAY_SETTINGS     = List.of(SHOW_SEE_MORE,
                                                                   LIST_IN_ROW,
                                                                   SHOW_ICON,
                                                                   ICON_SIZE,
                                                                   SHOW_NAME,
                                                                   COLOR,
                                                                   STYLE,
                                                                   RADIUS,
                                                                   APP_COLORS,
                                                                   NAME_POSITION,
                                                                   BORDER,
                                                                   HOVER_EFFECT,
                                                                   H_ALIGN,
                                                                   V_ALIGN);

  private static final List<String> DISPLAY_FLAGS       = List.of(SHOW_SEE_MORE,
                                                                   LIST_IN_ROW,
                                                                   SHOW_ICON,
                                                                   SHOW_NAME,
                                                                   APP_COLORS,
                                                                   BORDER);

  /**
   * What a setting not stored, or invalid, takes: the display the template
   * had before it could be set. An empty color is none.
   */
  private static final Map<String, Map<String, Object>> TEMPLATE_DEFAULTS =
                                                                          Map.of(TEMPLATE_ROW,
                                                                                 displayDefaults(false, false, 32, ALIGN_CENTER),
                                                                                 TEMPLATE_CARDS,
                                                                                 displayDefaults(false, true, 45, ALIGN_CENTER),
                                                                                 TEMPLATE_COLUMN,
                                                                                 displayDefaults(true, true, 32, ALIGN_START));

  /** The reader of each setting that holds a text but the color and the alignments, null for an invalid one. */
  private static final Map<String, UnaryOperator<String>> TEXT_READERS =
                                                                       Map.of(RADIUS,
                                                                              MyApplicationsSettingsService::getRadius,
                                                                              STYLE,
                                                                              MyApplicationsSettingsService::getStyle,
                                                                              NAME_POSITION,
                                                                              MyApplicationsSettingsService::getNamePosition,
                                                                              HOVER_EFFECT,
                                                                              MyApplicationsSettingsService::getHoverEffect);

  @Autowired
  private CMSService          cmsService;

  @Autowired
  private TranslationService  translationService;

  @Autowired
  private UserACL             userAcl;

  @Autowired
  private ApplicationCenterStorage applicationCenterStorage;

  @Autowired
  private HiddenApplicationService hiddenApplicationService;

  @Autowired
  private MetadataService     metadataService;

  @Autowired
  private WindowKindService windowKindService;

  /**
   * Stores the option and writes the window in one transaction: a failed
   * window write rolls back the option and the choices a turn off cleared.
   *
   * @param settingName the window's CMS setting name
   * @param username user saving the option
   * @param allowed whether the window allows hiding
   * @param windowWrite writes the window's preferences
   * @throws IllegalAccessException when the user may not edit the window's
   *           settings
   * @throws E when the window write fails
   */
  public <E extends Exception> void saveHideAllowed(String settingName,
                                                    String username,
                                                    boolean allowed,
                                                    WindowWrite<E> windowWrite) throws IllegalAccessException, E {
    if (!canEditSettings(settingName, username)) {
      throw new IllegalAccessException(String.format("User %s is not allowed to edit settings %s", username, settingName));
    }
    hiddenApplicationService.setHideAllowed(APPLICATION_TYPE, settingName, allowed, windowWrite);
  }

  /**
   * @param settingName the window's CMS setting name
   * @param username user reading the window, null for a guest
   * @return true when the window allows hiding, told to a viewer of the
   *         block its setting name records only: a name written by hand may
   *         record a block the user cannot see
   */
  public boolean isHideAllowed(String settingName, String username) {
    return hiddenApplicationService.canView(APPLICATION_TYPE, settingName, username) && isHideAllowed(settingName);
  }

  /**
   * @param settingName the window's CMS setting name
   * @return true when each user may hide the window from its page
   */
  public boolean isHideAllowed(String settingName) {
    return hiddenApplicationService.isHideAllowed(APPLICATION_TYPE, settingName);
  }

  /**
   * Gives a copy of a window, at its first render, the option its source had
   *
   * @param settingName the copy's CMS setting name
   * @param allowed whether the source window allowed hiding
   */
  public void setCopyHideAllowed(String settingName, boolean allowed) {
    hiddenApplicationService.setHideAllowed(APPLICATION_TYPE, settingName, allowed);
  }

  /**
   * @param settingName the window's CMS setting name
   * @param username user reading the window
   * @return true when the window allows hiding and the user hid it
   */
  public boolean isHidden(String settingName, String username) {
    return isHideAllowed(settingName) && hiddenApplicationService.isHidden(APPLICATION_TYPE, settingName, username);
  }

  /**
   * Whether a user may change the settings of a Shortcuts portlet window,
   * header title included: the right of the window's kind, see
   * {@link WindowKindService#canEditSettings(String, String, String)}.
   *
   * @param settingName the window's CMS setting name
   * @param username the user, null or anonymous for a guest
   * @return true when the user may write the window's settings
   */
  public boolean canEditSettings(String settingName, String username) {
    return windowKindService.canEditSettings(SETTING_TYPE, settingName, username);
  }

  /**
   * @see WindowKindService#canEditPageWindowSettings(String, String)
   */
  public boolean canEditPageWindowSettings(String pageReference, String username) {
    return windowKindService.canEditPageWindowSettings(pageReference, username);
  }

  /**
   * @see WindowKindService#canEditSiteLayoutWindowSettings(SiteKey, String)
   */
  public boolean canEditSiteLayoutWindowSettings(SiteKey siteKey, String username) {
    return windowKindService.canEditSiteLayoutWindowSettings(siteKey, username);
  }

  /**
   * Whether a user may change a header title stored under a legacy numeric
   * object id, the random applicationId the portlet used before the title was
   * keyed on the setting name: administrators only.
   *
   * @param username the user, null or anonymous for a guest
   * @return true when the user is an administrator
   */
  public boolean canEditLegacyHeaderTitle(String username) {
    if (!isNamedUser(username)) {
      return false;
    }
    Identity identity = userAcl.getUserIdentity(username);
    return identity != null && userAcl.isAdministrator(identity);
  }

  /**
   * Decides a settings write of a Shortcuts portlet window: refuses a user who
   * may not edit the window's settings, before reading any parameter, then
   * keeps only the preferences the portlet owns, each with a valid value.
   *
   * @param settingName the window's CMS setting name, read from its stored
   *          preferences, never from the request
   * @param username the user, null or anonymous for a guest
   * @param parameters posted parameters
   * @return the preferences to store, by name
   * @throws IllegalAccessException when the user may not edit the settings
   * @throws IllegalArgumentException when the write selects the SELECTED
   *           listing mode with no application to list
   */
  public Map<String, String> getSettingsToStore(String settingName,
                                                String username,
                                                Map<String, String> parameters) throws IllegalAccessException {
    if (!canEditSettings(settingName, username)) {
      throw new IllegalAccessException(String.format("User %s is not allowed to edit settings %s", username, settingName));
    }
    return getWritableSettings(settingName, parameters);
  }

  /**
   * Filters the parameters of a settings write down to the preferences the
   * Shortcuts portlet owns, each with a valid value. Any other name, among
   * which name, applicationId, data.init, canEdit and settingName, and any
   * invalid value is dropped, and so is the id of an application that no
   * longer exists or that another Shortcuts portlet window created, and of a
   * category that no longer exists. The selection mode, the application ids
   * and the category ids are stored only with a listing mode, both lists
   * whatever the selection mode, so that switching modes keeps the other
   * list. A write selecting the SELECTED listing mode is refused as a whole
   * unless it selects the MANUAL mode with at least one application, or the
   * CATEGORY mode with at least one category: a SELECTED listing is never
   * stored empty.
   *
   * @param settingName the window's CMS setting name
   * @param parameters posted parameters
   * @return the preferences to store, by name
   * @throws IllegalArgumentException when the write selects the SELECTED
   *           listing mode with nothing to list
   */
  public Map<String, String> getWritableSettings(String settingName, Map<String, String> parameters) {
    Map<String, String> settings = new HashMap<>();
    if (parameters == null) {
      return settings;
    }
    String maxAppsToList = StringUtils.trim(parameters.get(MAX_APPS_TO_LIST));
    if (maxAppsToList != null && DIGITS.matcher(maxAppsToList).matches()) {
      int value = Integer.parseInt(maxAppsToList);
      if (value >= MIN_APPS_TO_LIST && value <= MAX_APPS_TO_LIST_LIMIT) {
        settings.put(MAX_APPS_TO_LIST, String.valueOf(value));
      }
    }
    String showHeader = StringUtils.trim(parameters.get(SHOW_HEADER));
    if (StringUtils.equalsAny(showHeader, "true", "false")) {
      settings.put(SHOW_HEADER, showHeader);
    }
    putDisplaySettings(parameters, settings);
    String listingMode = StringUtils.trim(parameters.get(LISTING_MODE));
    if (!StringUtils.equalsAny(listingMode, LISTING_MODE_FAVORITES, LISTING_MODE_SELECTED)) {
      // The selection is written only with its listing mode, so that the
      // stored state is always the one this write validates
      return settings;
    }
    String selectionMode = StringUtils.trim(parameters.get(SELECTION_MODE));
    if (StringUtils.equalsAny(selectionMode, SELECTION_MODE_MANUAL, SELECTION_MODE_CATEGORY)) {
      settings.put(SELECTION_MODE, selectionMode);
    }
    String applicationIds = StringUtils.deleteWhitespace(parameters.get(APPLICATION_IDS));
    List<Long> ids = applicationIds == null ? null : parseIds(applicationIds, ApplicationCenterService.MAX_LISTED_APPLICATIONS);
    if (ids != null) {
      // The id of a deleted application is dropped: no one could see or remove
      // it, and so is the id of an application another window created, which
      // only that window lists
      ids = ids.stream().filter(id -> isListable(applicationCenterStorage.getApplication(id), settingName)).toList();
      settings.put(APPLICATION_IDS, StringUtils.join(ids, ","));
    }
    String categoryIds = StringUtils.deleteWhitespace(parameters.get(CATEGORY_IDS));
    List<Long> categories = categoryIds == null ? null : parseIds(categoryIds, MAX_LISTED_CATEGORIES);
    if (categories != null) {
      // The id of a deleted category is dropped as well, and so is the id of
      // another metadata (a tag, a favorite), which social's getCategory would
      // read as a category
      categories = categories.stream().filter(this::isCategory).toList();
      settings.put(CATEGORY_IDS, StringUtils.join(categories, ","));
    }
    if (StringUtils.equals(listingMode, LISTING_MODE_SELECTED)
        && !(StringUtils.equals(selectionMode, SELECTION_MODE_MANUAL) && CollectionUtils.isNotEmpty(ids))
        && !(StringUtils.equals(selectionMode, SELECTION_MODE_CATEGORY) && CollectionUtils.isNotEmpty(categories))) {
      throw new IllegalArgumentException("A SELECTED listing needs at least one application or category");
    }
    settings.put(LISTING_MODE, listingMode);
    return settings;
  }

  /**
   * Reads a stored listing mode: FAVORITES or SELECTED, FAVORITES for any
   * other value or none.
   *
   * @param storedValue the listingMode preference
   * @return the listing mode to render
   */
  public static String getListingMode(String storedValue) {
    return StringUtils.equals(storedValue, LISTING_MODE_SELECTED) ? LISTING_MODE_SELECTED : LISTING_MODE_FAVORITES;
  }

  /**
   * Reads a stored selection mode: MANUAL or CATEGORY, MANUAL for any other
   * value or none.
   *
   * @param storedValue the selectionMode preference
   * @return the selection mode to render
   */
  public static String getSelectionMode(String storedValue) {
    return StringUtils.equals(storedValue, SELECTION_MODE_CATEGORY) ? SELECTION_MODE_CATEGORY : SELECTION_MODE_MANUAL;
  }

  /**
   * Reads stored application ids: the ordered ids, without duplicates, empty
   * for a value that is not a list of at most
   * {@link ApplicationCenterService#MAX_LISTED_APPLICATIONS} ids.
   *
   * @param storedValue the applicationIds preference, comma-separated
   * @return the ids to render, never null
   */
  public static List<Long> getApplicationIds(String storedValue) {
    List<Long> ids = parseIds(StringUtils.deleteWhitespace(storedValue), ApplicationCenterService.MAX_LISTED_APPLICATIONS);
    return ids == null ? Collections.emptyList() : ids;
  }

  /**
   * Reads stored category ids: the ordered ids, without duplicates, empty for
   * a value that is not a list of at most {@link #MAX_LISTED_CATEGORIES} ids.
   *
   * @param storedValue the categoryIds preference, comma-separated
   * @return the ids to render, never null
   */
  public static List<Long> getCategoryIds(String storedValue) {
    List<Long> ids = parseIds(StringUtils.deleteWhitespace(storedValue), MAX_LISTED_CATEGORIES);
    return ids == null ? Collections.emptyList() : ids;
  }

  /**
   * Builds the address of the list a window displays, the one its page asks,
   * ApplicationFavoriteService.js#getFavorites or
   * myApplicationsService.js#getListedApplications: the browser uses the answer
   * to an announced address only for the same address, order of the parameters
   * and their encoding included.
   *
   * @param settingName the window's CMS setting name
   * @param listingMode the listing mode to render
   * @param selectionMode the selection mode to render
   * @param maxAppsToList the most favorite apps the window lists
   * @param applicationIds the chosen application ids
   * @param categoryIds the chosen category ids
   * @return the address, null when the window lists a selection with nothing in
   *         it, which its page doesn't ask
   */
  public static String getListAddress(String settingName,
                                      String listingMode,
                                      String selectionMode,
                                      int maxAppsToList,
                                      List<Long> applicationIds,
                                      List<Long> categoryIds) {
    if (!LISTING_MODE_SELECTED.equals(listingMode)) {
      return "/app-center/rest/favorites?size=" + maxAppsToList;
    }
    boolean byCategory = SELECTION_MODE_CATEGORY.equals(selectionMode);
    List<Long> ids = byCategory ? categoryIds : applicationIds;
    if (ids.isEmpty()) {
      return null;
    }
    return "/app-center/rest/applications/list?settingName="
        + URLEncoder.encode(String.valueOf(settingName), StandardCharsets.UTF_8)
        + (byCategory ? "&categoryIds=" : "&ids=")
        + URLEncoder.encode(StringUtils.join(ids, ","), StandardCharsets.UTF_8);
  }

  /**
   * Reads a stored template: ROW, CARDS or COLUMN, null for any other value
   * or none, which renders the legacy layout.
   *
   * @param storedValue the template preference
   * @return the template to render, or null
   */
  public static String getTemplate(String storedValue) {
    return StringUtils.equalsAny(storedValue, TEMPLATE_ROW, TEMPLATE_CARDS, TEMPLATE_COLUMN) ? storedValue : null;
  }

  /**
   * Reads a stored display flag: showSeeMore, listInRow, showIcon, showName,
   * outlined, appColors or border.
   *
   * @param storedValue the preference
   * @return true or false, null for any other value or none, which the
   *         template's default replaces
   */
  public static Boolean getDisplayFlag(String storedValue) {
    if (StringUtils.equals(storedValue, "true")) {
      return Boolean.TRUE;
    } else if (StringUtils.equals(storedValue, "false")) {
      return Boolean.FALSE;
    } else {
      return null; // NOSONAR
    }
  }

  /**
   * Reads a stored icon size.
   *
   * @param storedValue the iconSize preference
   * @return the size, from {@link #MIN_ICON_SIZE} to {@link #MAX_ICON_SIZE},
   *         null for any other value or none, which the template's default
   *         replaces
   */
  public static Integer getIconSize(String storedValue) {
    if (storedValue == null || !DIGITS.matcher(storedValue).matches()) {
      return null;
    }
    int value = Integer.parseInt(storedValue);
    return value >= MIN_ICON_SIZE && value <= MAX_ICON_SIZE ? value : null;
  }

  /**
   * Reads a stored color: #RRGGBB or #RRGGBBAA.
   *
   * @param storedValue the color preference
   * @return the color, empty for any other value or none: no color
   */
  public static String getColor(String storedValue) {
    return storedValue != null && COLOR_VALUE.matcher(storedValue).matches() ? storedValue : "";
  }

  public static String getNamePosition(String storedValue) {
    return StringUtils.equalsAny(storedValue, NAME_INSIDE, NAME_BELOW) ? storedValue : null;
  }

  /**
   * Reads a stored style.
   *
   * @param storedValue the style preference
   * @return the style, null for any other value or none
   */
  public static String getStyle(String storedValue) {
    return storedValue != null && STYLES.contains(storedValue) ? storedValue : null;
  }

  /**
   * Reads a stored hover effect.
   *
   * @param storedValue the hoverEffect preference
   * @return the effect, null for any other value or none, which the
   *         template's default replaces
   */
  public static String getHoverEffect(String storedValue) {
    return storedValue != null && HOVER_EFFECTS.contains(storedValue) ? storedValue : null;
  }

  /**
   * Reads stored corners: one radius, or the four of {@link #RADIUS}.
   *
   * @param storedValue the radius preference
   * @return the corners without leading zeros, null for any other value, one
   *         over {@link #MAX_RADIUS} included, which the template's default
   *         replaces
   */
  public static String getRadius(String storedValue) {
    if (storedValue == null || !RADIUS_VALUE.matcher(storedValue).matches()) {
      return null;
    }
    List<Integer> corners = Arrays.stream(storedValue.split("-")).map(Integer::valueOf).toList();
    return corners.stream().allMatch(corner -> corner <= MAX_RADIUS) ? StringUtils.join(corners, "-") : null;
  }

  /**
   * Reads a stored alignment, horizontal or vertical: START, CENTER or END,
   * START being the left in a left-to-right page and the top vertically.
   *
   * @param storedValue the hAlign or vAlign preference
   * @return the alignment, null for any other value or none, which the
   *         template's default replaces
   */
  public static String getAlignment(String storedValue) {
    return StringUtils.equalsAny(storedValue, ALIGN_START, ALIGN_CENTER, ALIGN_END) ? storedValue : null;
  }

  /**
   * Reads the display settings as the view renders them from the stored
   * template: see {@link #getDisplaySettings(Map, String)}.
   *
   * @param preferences the window's preferences
   * @return the display settings to render, null for the legacy layout
   */
  public static Map<String, Object> getDisplaySettings(Map<String, String> preferences) {
    return getDisplaySettings(preferences, getTemplate(preferences.get(TEMPLATE)));
  }

  /**
   * Reads the display settings as the view renders them for a template: each
   * of {@link #DISPLAY_SETTINGS} is its stored value when valid, else the
   * template's default, a Boolean flag, an Integer icon size, a String color,
   * empty for none, or alignment. A list stored before {@link #STYLE} gets the
   * style it is drawn with, and its ROW one line.
   *
   * @param preferences the window's preferences
   * @param template the template read for, the stored one or one being set
   * @return the display settings to render, null without a template, which
   *         renders the legacy layout
   */
  public static Map<String, Object> getDisplaySettings(Map<String, String> preferences, String template) {
    Map<String, Object> defaults = template == null ? null : TEMPLATE_DEFAULTS.get(template);
    if (defaults == null) {
      return null; // NOSONAR
    }
    Map<String, Object> display = new LinkedHashMap<>();
    for (String setting : DISPLAY_SETTINGS) {
      Object stored = readDisplaySetting(setting, preferences.get(setting));
      display.put(setting, stored == null ? defaults.get(setting) : stored);
    }
    if (display.get(STYLE) == null) {
      String style = getFormerStyle(template, (String) display.get(COLOR), getDisplayFlag(preferences.get(OUTLINED)));
      display.put(STYLE, style);
      if (TEMPLATE_ROW.equals(template)) {
        display.put(LIST_IN_ROW, true);
      }
      // No fill, as before the styles; outlined, the skin's border and icon colors until a color is picked
      if ((STYLE_FILLED.equals(style) || STYLE_OUTLINE.equals(style)) && ((String) display.get(COLOR)).isEmpty()) {
        display.put(COLOR, TRANSPARENT_COLOR);
      }
      // A former tile cast a shadow on hover, as Lift does
      if (getHoverEffect(preferences.get(HOVER_EFFECT)) == null) {
        display.put(HOVER_EFFECT, HOVER_LIFT);
      }
    }
    return display;
  }

  /**
   * The settings a list takes when its template is picked, as the drawer does:
   * social's ItemLook.js#pickLayout, a list that had no template starting as
   * a new one but for its header and its 'see more', which it always showed.
   *
   * @param preferences the window's preferences
   * @param template the template picked
   * @return the settings to store, by name, the template included
   */
  public static Map<String, String> getPickedDisplay(Map<String, String> preferences, String template) {
    Map<String, String> picked = new LinkedHashMap<>();
    picked.put(TEMPLATE, template);
    if (getTemplate(preferences.get(TEMPLATE)) == null) {
      picked.put(SHOW_SEE_MORE, "true");
      picked.put(LIST_IN_ROW, "true");
      picked.put(RADIUS, NEW_LIST_RADIUS);
      picked.put(APP_COLORS, "true");
      picked.put(BORDER, "true");
      picked.put(H_ALIGN, ALIGN_CENTER);
      picked.put(V_ALIGN, ALIGN_CENTER);
    }
    // The drawer offers no alignment for a column
    if (TEMPLATE_COLUMN.equals(template)) {
      picked.put(H_ALIGN, ALIGN_START);
      picked.put(V_ALIGN, ALIGN_CENTER);
    }
    // The no-fill of a list saved before the styles would draw the picked display with none
    if (TRANSPARENT_COLOR.equalsIgnoreCase(preferences.get(COLOR))) {
      picked.put(COLOR, "");
    }
    boolean cards = TEMPLATE_CARDS.equals(template);
    picked.put(STYLE, cards ? STYLE_FILLED : STYLE_NONE);
    picked.put(HOVER_EFFECT, cards ? HOVER_SHINE : HOVER_NONE);
    picked.put(SHOW_ICON, "true");
    picked.put(ICON_SIZE, String.valueOf(getPickedIconSize(template)));
    picked.put(SHOW_NAME, "true");
    picked.put(NAME_POSITION, NAME_BELOW);
    return picked;
  }

  /**
   * Leaves the style and the color of a list stored before {@link #STYLE}
   * unstored while a write sends back the ones it is read with, its no-fill
   * as {@link #TRANSPARENT_COLOR}: the list keeps drawing as before the styles.
   *
   * @param stored the window's stored preferences
   * @param settings the preferences a write stores, changed in place
   */
  public static void keepFormerStyle(Map<String, String> stored, Map<String, String> settings) {
    String template = getTemplate(stored.get(TEMPLATE));
    if (template == null || readDisplaySetting(STYLE, stored.get(STYLE)) != null
        || !template.equals(settings.getOrDefault(TEMPLATE, template))) {
      return;
    }
    Map<String, Object> read = getDisplaySettings(stored, template);
    String readColor = (String) read.get(COLOR);
    String writtenColor = settings.get(COLOR);
    boolean sameColor = writtenColor == null || StringUtils.equalsIgnoreCase(writtenColor, readColor);
    // The read forces LIST_IN_ROW on a former Row list: a write turning it off needs the stored style
    Object writtenListInRow = readDisplaySetting(LIST_IN_ROW, settings.get(LIST_IN_ROW));
    boolean sameListInRow = !TEMPLATE_ROW.equals(template) || writtenListInRow == null
                            || writtenListInRow.equals(read.get(LIST_IN_ROW));
    if (StringUtils.equals(settings.getOrDefault(STYLE, (String) read.get(STYLE)), (String) read.get(STYLE)) && sameColor
        && sameListInRow) {
      settings.remove(STYLE);
      settings.remove(COLOR);
    }
  }

  public static int getPickedIconSize(String template) {
    return switch (template) {
    case TEMPLATE_CARDS -> 26;
    case TEMPLATE_ROW -> 20;
    default -> 32;
    };
  }

  /** A ROW was outlined unless told not to; CARDS and COLUMN only when told to */
  private static String getFormerStyle(String template, String color, Boolean outlined) {
    if (TEMPLATE_ROW.equals(template) ? !Boolean.FALSE.equals(outlined) : Boolean.TRUE.equals(outlined)) {
      return STYLE_OUTLINE;
    } else if (TEMPLATE_COLUMN.equals(template) && color.isEmpty()) {
      return STYLE_NONE;
    }
    return STYLE_FILLED;
  }

  /**
   * @return the ordered ids without duplicates, an empty list for an empty
   *         value, null for a value that is not a list of at most maxIds ids
   */
  private static List<Long> parseIds(String value, int maxIds) {
    if (value == null) {
      return null; // NOSONAR
    } else if (value.isEmpty()) {
      return Collections.emptyList();
    }
    // Each id is matched alone: a repeated group over the whole list recurses per id
    String[] tokens = value.split(",", -1);
    if (!Arrays.stream(tokens).allMatch(token -> ID.matcher(token).matches())) {
      return null; // NOSONAR
    }
    List<Long> ids = Arrays.stream(tokens).map(Long::valueOf).distinct().toList();
    return ids.size() > maxIds ? null : ids;
  }

  /**
   * @return the stored display setting as its type, null when unset or
   *         invalid; a color is never null, an invalid one being none
   */
  private static Object readDisplaySetting(String setting, String storedValue) {
    if (DISPLAY_FLAGS.contains(setting)) {
      return getDisplayFlag(storedValue);
    } else if (ICON_SIZE.equals(setting)) {
      return getIconSize(storedValue);
    } else if (COLOR.equals(setting)) {
      return getColor(storedValue);
    } else if (TEXT_READERS.containsKey(setting)) {
      return TEXT_READERS.get(setting).apply(storedValue);
    } else {
      return getAlignment(storedValue);
    }
  }

  private static Map<String, Object> displayDefaults(boolean showSeeMore, boolean showIcon, int iconSize, String hAlign) {
    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put(SHOW_SEE_MORE, showSeeMore);
    defaults.put(LIST_IN_ROW, true);
    defaults.put(SHOW_ICON, showIcon);
    defaults.put(ICON_SIZE, iconSize);
    defaults.put(SHOW_NAME, true);
    defaults.put(COLOR, "");
    defaults.put(RADIUS, "4");
    defaults.put(APP_COLORS, false);
    defaults.put(NAME_POSITION, NAME_INSIDE);
    defaults.put(BORDER, false);
    defaults.put(HOVER_EFFECT, HOVER_NONE);
    defaults.put(H_ALIGN, hAlign);
    defaults.put(V_ALIGN, ALIGN_CENTER);
    return Collections.unmodifiableMap(defaults);
  }

  /**
   * @param key a window's legacy applicationId preference
   * @return whether it is a key 7.2 wrote, made of digits, whose header title
   *         a window may take
   */
  public static boolean isLegacyHeaderKey(String key) {
    return StringUtils.isNumeric(key);
  }

  private static boolean isNamedUser(String username) {
    return StringUtils.isNotBlank(username) && !StringUtils.equals(username, IdentityConstants.ANONIM);
  }

  /**
   * Copies the header title, every language, from the legacy applicationId
   * key to the setting name when the latter holds none, and only from a key
   * made of digits, the one form 7.2 writes: a setting name typed there gives
   * no block's title. Reads and
   * writes go through the ACL-free translation API: the copy runs at render,
   * for any viewer.
   *
   * @param sourceKey the key the header title is stored under
   * @param settingName the window's CMS setting name
   */
  public void copyHeaderTitle(String sourceKey, String settingName) {
    if (!isLegacyHeaderKey(sourceKey) || StringUtils.isBlank(settingName)) {
      return;
    }
    try {
      TranslationField current = translationService.getTranslationField(SETTING_TYPE, settingName, HEADER_TITLE_FIELD);
      if (hasLabels(current)) {
        return;
      }
      TranslationField source = translationService.getTranslationField(SETTING_TYPE, sourceKey, HEADER_TITLE_FIELD);
      if (hasLabels(source)) {
        translationService.saveTranslationLabels(SETTING_TYPE,
                                                 settingName,
                                                 HEADER_TITLE_FIELD,
                                                 new HashMap<>(source.getLabels()),
                                                 false);
      }
    } catch (ObjectNotFoundException e) {
      LOG.debug("No header title to copy from {} to {}", sourceKey, settingName, e);
    }
  }

  /**
   * @see WindowKindService#generateSettingName(String, WindowKind)
   */
  public String generateSettingName(String storageId, WindowKind windowKind) {
    return windowKindService.generateSettingName(storageId, windowKind);
  }

  /**
   * @see WindowKindService#generateSectionTemplateDraftSettingName(String, long)
   */
  public String generateSectionTemplateDraftSettingName(String storageId, long templateId) {
    return windowKindService.generateSectionTemplateDraftSettingName(storageId, templateId);
  }

  /**
   * @see WindowKindService#getSectionTemplateId(String)
   */
  public long getSectionTemplateId(String pageReference) {
    return windowKindService.getSectionTemplateId(pageReference);
  }

  /**
   * @see WindowKindService#isSectionTemplateDraftName(String)
   */
  public boolean isSectionTemplateDraftName(String settingName) {
    return windowKindService.isSectionTemplateDraftName(settingName);
  }

  /**
   * @see WindowKindService#getSectionTemplateDraftStorageId(String, long)
   */
  public String getSectionTemplateDraftStorageId(String settingName, long templateId) {
    return windowKindService.getSectionTemplateDraftStorageId(settingName, templateId);
  }

  /**
   * @see WindowKindService#getSectionTemplateDraftNamePattern(long)
   */
  public String getSectionTemplateDraftNamePattern(long templateId) {
    return windowKindService.getSectionTemplateDraftNamePattern(templateId);
  }

  /**
   * @see WindowKindService#getContextSpaceId(String, String)
   */
  public long getContextSpaceId(String settingName, String pageReference) {
    return windowKindService.getContextSpaceId(settingName, pageReference);
  }

  /**
   * @see WindowKindService#isContextDeleted(String, String)
   */
  public boolean isContextDeleted(String settingName, String pageReference) {
    return windowKindService.isContextDeleted(settingName, pageReference);
  }

  /**
   * @see WindowKindService#getSettingPageReference(String, String, SiteKey)
   */
  public String getSettingPageReference(String settingName, String pageReference, SiteKey layoutSite) {
    return windowKindService.getSettingPageReference(settingName, pageReference, layoutSite);
  }

  /**
   * @param settingName a Shortcuts portlet window's CMS setting name
   * @return true when the window's setting exists
   */
  public boolean hasSetting(String settingName) {
    return getSetting(settingName) != null;
  }

  /**
   * @param settingName a Shortcuts portlet window's CMS setting name
   * @return the window's setting, recorded server-side when the window was
   *         first rendered, null when it does not exist
   */
  public CMSSetting getSetting(String settingName) {
    return StringUtils.isBlank(settingName) ? null : cmsService.getSetting(SETTING_TYPE, settingName);
  }

  /**
   * @see WindowKindService#isSharedLayoutWindow(String, String)
   */
  public boolean isSharedLayoutWindow(String settingName, String pageReference) {
    return windowKindService.isSharedLayoutWindow(settingName, pageReference);
  }

  /**
   * @see WindowKindService#isSiteLayoutWindow(String, String)
   */
  public boolean isSiteLayoutWindow(String settingName, String pageReference) {
    return windowKindService.isSiteLayoutWindow(settingName, pageReference);
  }

  /**
   * @see WindowKindService#canViewSiteLayoutWindow(String, Identity)
   */
  public boolean canViewSiteLayoutWindow(String pageReference, Identity identity) {
    return windowKindService.canViewSiteLayoutWindow(pageReference, identity);
  }

  /**
   * Keeps the display settings of a write that have a valid value, whatever
   * the listing mode, an empty color included.
   */
  private void putDisplaySettings(Map<String, String> parameters, Map<String, String> settings) {
    String template = getTemplate(StringUtils.trim(parameters.get(TEMPLATE)));
    if (template != null) {
      settings.put(TEMPLATE, template);
    }
    for (String flag : DISPLAY_FLAGS) {
      Boolean value = getDisplayFlag(StringUtils.trim(parameters.get(flag)));
      if (value != null) {
        settings.put(flag, value.toString());
      }
    }
    Integer iconSize = getIconSize(StringUtils.trim(parameters.get(ICON_SIZE)));
    if (iconSize != null) {
      settings.put(ICON_SIZE, iconSize.toString());
    }
    String color = StringUtils.trim(parameters.get(COLOR));
    if (color != null && (color.isEmpty() || COLOR_VALUE.matcher(color).matches())) {
      settings.put(COLOR, color);
    }
    TEXT_READERS.forEach((setting, reader) -> {
      String value = reader.apply(StringUtils.trim(parameters.get(setting)));
      if (value != null) {
        settings.put(setting, value);
      }
    });
    for (String alignmentKey : List.of(H_ALIGN, V_ALIGN)) {
      String alignment = getAlignment(StringUtils.trim(parameters.get(alignmentKey)));
      if (alignment != null) {
        settings.put(alignmentKey, alignment);
      }
    }
  }

  private boolean isListable(Application application, String settingName) {
    return application != null
           && (!application.isContextual() || StringUtils.equals(application.getContextSettingName(), settingName));
  }

  /**
   * @return true when the metadata exists and is a category
   */
  private boolean isCategory(long metadataId) {
    Metadata metadata = metadataService.getMetadataById(metadataId);
    return metadata != null && StringUtils.equals(metadata.getTypeName(), CATEGORY_METADATA_TYPE);
  }

  private boolean hasLabels(TranslationField translationField) {
    return translationField != null
           && translationField.getLabels() != null
           && translationField.getLabels().values().stream().anyMatch(StringUtils::isNotBlank);
  }

}
