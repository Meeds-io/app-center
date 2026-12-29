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

import static io.meeds.appcenter.service.MyApplicationsSettingsService.APPLICATION_IDS;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.APP_COLORS;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.BORDER;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.HOVER_EFFECT;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.CATEGORY_IDS;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.COLOR;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.H_ALIGN;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.HEADER_TITLE_FIELD;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.ICON_SIZE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.LIST_IN_ROW;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.NAME_POSITION;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.OUTLINED;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.RADIUS;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SHOW_ICON;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SHOW_NAME;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SHOW_SEE_MORE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.TEMPLATE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.STYLE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.V_ALIGN;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.LISTING_MODE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.LISTING_MODE_FAVORITES;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.LISTING_MODE_SELECTED;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.MAX_APPS_TO_LIST;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SELECTION_MODE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SELECTION_MODE_CATEGORY;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SELECTION_MODE_MANUAL;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SHARED_LAYOUT_REFERENCE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SETTING_TYPE;
import static io.meeds.appcenter.service.MyApplicationsSettingsService.SHOW_HEADER;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.config.model.PortalConfig;
import org.exoplatform.portal.mop.SiteKey;
import org.exoplatform.portal.mop.service.LayoutService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.IdentityConstants;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataType;

import io.meeds.social.cms.model.WindowKind;
import io.meeds.appcenter.model.Application;
import io.meeds.appcenter.storage.ApplicationCenterStorage;
import io.meeds.layout.service.LayoutAclService;
import io.meeds.social.cms.model.CMSSetting;
import io.meeds.social.cms.service.WindowKindService;
import io.meeds.social.cms.service.CMSService;
import io.meeds.social.hidden.service.HiddenApplicationService;
import io.meeds.social.translation.model.TranslationField;
import io.meeds.social.translation.service.TranslationService;

import lombok.SneakyThrows;

@SpringBootTest(classes = { MyApplicationsSettingsService.class })
@ExtendWith(MockitoExtension.class)
class MyApplicationsSettingsServiceTest {

  private static final Map<String, String> FAVORITES_ONLY = Map.of(LISTING_MODE, LISTING_MODE_FAVORITES);

  private static final String           USERNAME            = "testuser";

  private static final String           PAGE_REFERENCE      = "group::/spaces/space1::home";

  private static final String           PAGE_NAME           = "Untitled-12-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String           SHARED_NAME         = "Untitled-12-shared-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String           SECTION_DRAFT_NAME  = "Untitled-12-sdraft-7-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String           SITE_NAME           = "Untitled-12-site-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

  private static final String           SECTION_DRAFT_PAGE  = "portal::global::section_draft_7_testuser";

  private static final String           LEGACY_ID           = "4528710563";

  @MockitoBean
  private CMSService                    cmsService;

  @MockitoBean
  private TranslationService            translationService;

  @MockitoBean
  private UserACL                       userAcl;

  @MockitoBean
  private ApplicationCenterStorage      applicationCenterStorage;

  @MockitoBean
  private MetadataService               metadataService;

  @MockitoBean
  private WindowKindService             windowKindService;

  @MockitoBean
  private HiddenApplicationService      hiddenApplicationService;

  @Autowired
  private MyApplicationsSettingsService settingsService;

  @BeforeEach
  void existingApplications() {
    lenient().when(applicationCenterStorage.getApplication(anyLong())).thenReturn(new Application());
    lenient().when(metadataService.getMetadataById(anyLong())).thenAnswer(invocation -> metadata(invocation.getArgument(0), "category"));
  }

  @Test
  void getSettingsToStoreRefusesBeforeFiltering() {
    Map<String, String> parameters = Map.of(MAX_APPS_TO_LIST, "8", "name", "Untitled-1-forged");

    assertThrows(IllegalAccessException.class, () -> settingsService.getSettingsToStore(PAGE_NAME, USERNAME, parameters));
    assertThrows(IllegalAccessException.class, () -> settingsService.getSettingsToStore(null, USERNAME, parameters));
    when(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME)).thenReturn(true);
    assertThrows(IllegalAccessException.class, () -> settingsService.getSettingsToStore(PAGE_NAME, null, parameters));
    assertEquals(Map.of(MAX_APPS_TO_LIST, "8"), assertDoesNotThrow(() -> settingsService.getSettingsToStore(PAGE_NAME,
                                                                                                         USERNAME,
                                                                                                         parameters)));
  }

  @Test
  void hasSettingChecksTheCmsSetting() {
    when(cmsService.getSetting(SETTING_TYPE, PAGE_NAME)).thenReturn(setting(PAGE_NAME, PAGE_REFERENCE, 0));

    assertTrue(settingsService.hasSetting(PAGE_NAME));
    assertFalse(settingsService.hasSetting("Untitled-404"));
    assertFalse(settingsService.hasSetting(null));
  }

  @Test
  void canEditLegacyHeaderTitleIsAdministratorOnly() {
    Identity identity = mockUser(false);

    assertFalse(settingsService.canEditLegacyHeaderTitle(null));
    assertFalse(settingsService.canEditLegacyHeaderTitle(IdentityConstants.ANONIM));
    assertFalse(settingsService.canEditLegacyHeaderTitle(USERNAME));
    when(userAcl.isAdministrator(identity)).thenReturn(true);
    assertTrue(settingsService.canEditLegacyHeaderTitle(USERNAME));
  }

  @Test
  void getWritableSettingsKeepsOnlyOwnedValidPreferences() {
    Map<String, String> parameters = new HashMap<>();
    parameters.put(MAX_APPS_TO_LIST, " 12 ");
    parameters.put(SHOW_HEADER, "false");
    parameters.put("name", "Untitled-1-forged");
    parameters.put("applicationId", "15");
    parameters.put("data.init", "{}");
    parameters.put("canEdit", "true");
    parameters.put("settingName", "other");
    parameters.put("action", "save");

    assertEquals(Map.of(MAX_APPS_TO_LIST, "12", SHOW_HEADER, "false"), settingsService.getWritableSettings(PAGE_NAME, parameters));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, null));
  }

  @Test
  void getWritableSettingsValidatesMaxAppsToListRange() {
    assertEquals(Map.of(MAX_APPS_TO_LIST, "1"), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "1")));
    assertEquals(Map.of(MAX_APPS_TO_LIST, "100"), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "100")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "0")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "101")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "-1")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "1e2")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(MAX_APPS_TO_LIST, "99999999999")));
  }

  @Test
  void getWritableSettingsValidatesShowHeader() {
    assertEquals(Map.of(SHOW_HEADER, "true"), settingsService.getWritableSettings(PAGE_NAME, Map.of(SHOW_HEADER, "true")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(SHOW_HEADER, "yes")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(SHOW_HEADER, "<script>")));
  }

  @Test
  void getWritableSettingsKeepsTheDisplaySettingsWithoutAListingMode() {
    Map<String, String> parameters = new HashMap<>();
    parameters.put(TEMPLATE, " CARDS ");
    parameters.put(SHOW_SEE_MORE, "false");
    parameters.put(LIST_IN_ROW, "true");
    parameters.put(SHOW_ICON, "true");
    parameters.put(ICON_SIZE, " 45 ");
    parameters.put(SHOW_NAME, "true");
    parameters.put(COLOR, "#E1E8EE");
    parameters.put(STYLE, " TINT ");
    parameters.put(OUTLINED, "false");
    parameters.put(H_ALIGN, "CENTER");
    parameters.put(V_ALIGN, "END");

    Map<String, String> expected = new HashMap<>();
    expected.put(TEMPLATE, "CARDS");
    expected.put(SHOW_SEE_MORE, "false");
    expected.put(LIST_IN_ROW, "true");
    expected.put(SHOW_ICON, "true");
    expected.put(ICON_SIZE, "45");
    expected.put(SHOW_NAME, "true");
    expected.put(COLOR, "#E1E8EE");
    expected.put(STYLE, "TINT");
    expected.put(H_ALIGN, "CENTER");
    expected.put(V_ALIGN, "END");
    assertEquals(expected, settingsService.getWritableSettings(PAGE_NAME, parameters));
  }

  @Test
  void getWritableSettingsKeepsTheDisplaySettingsWithAListingMode() {
    // A drawer save posts its listing mode with the display settings: they are kept in either mode
    Map<String, String> display = new HashMap<>();
    display.put(TEMPLATE, "ROW");
    display.put(SHOW_SEE_MORE, "false");
    display.put(LIST_IN_ROW, "true");
    display.put(SHOW_ICON, "false");
    display.put(ICON_SIZE, "32");
    display.put(SHOW_NAME, "true");
    display.put(COLOR, "");
    display.put(STYLE, "OUTLINE");
    display.put(H_ALIGN, "CENTER");
    display.put(V_ALIGN, "CENTER");

    Map<String, String> favorites = new HashMap<>(display);
    favorites.put(LISTING_MODE, LISTING_MODE_FAVORITES);
    assertEquals(favorites, settingsService.getWritableSettings(PAGE_NAME, favorites));

    Map<String, String> selected = new HashMap<>(display);
    selected.put(LISTING_MODE, LISTING_MODE_SELECTED);
    selected.put(SELECTION_MODE, SELECTION_MODE_MANUAL);
    selected.put(APPLICATION_IDS, "5");
    assertEquals(selected, settingsService.getWritableSettings(PAGE_NAME, selected));
  }

  @Test
  void getWritableSettingsValidatesTheTemplate() {
    for (String template : List.of("ROW", "CARDS", "COLUMN")) {
      assertEquals(Map.of(TEMPLATE, template), settingsService.getWritableSettings(PAGE_NAME, Map.of(TEMPLATE, template)));
    }
    for (String template : List.of("row", "LEGACY", "", "ROW,CARDS", "'ROW'")) {
      assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(TEMPLATE, template)), template);
    }
  }

  @Test
  void getWritableSettingsValidatesTheDisplayFlags() {
    for (String flag : List.of(SHOW_SEE_MORE, LIST_IN_ROW, SHOW_ICON, SHOW_NAME, APP_COLORS, BORDER)) {
      assertEquals(Map.of(flag, "true"), settingsService.getWritableSettings(PAGE_NAME, Map.of(flag, " true ")), flag);
      assertEquals(Map.of(flag, "false"), settingsService.getWritableSettings(PAGE_NAME, Map.of(flag, "false")), flag);
      for (String value : List.of("TRUE", "yes", "1", "", "true,")) {
        assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(flag, value)), flag + "=" + value);
      }
    }
  }

  @Test
  void getWritableSettingsValidatesTheCardsLook() {
    Map<String, List<String>> accepted = Map.of(NAME_POSITION, List.of("INSIDE", "BELOW"),
                                                HOVER_EFFECT, List.of("NONE", "LIFT", "POP", "SHINE"),
                                                STYLE, List.of("NONE", "FILLED", "TINT", "OUTLINE"),
                                                RADIUS, List.of("0", "56", "120", "8-0-120-56"));
    accepted.forEach((setting, values) -> {
      values.forEach(value -> assertEquals(Map.of(setting, value),
                                           settingsService.getWritableSettings(PAGE_NAME, Map.of(setting, " " + value + " "))));
      for (String value : List.of("", "tiles", "CUSTOM", "-1", "121", "8-8", "8-8-8-121", "8-8-8-8-8", "8px", "8,8,8,8", "'8'")) {
        assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(setting, value)), setting + "=" + value);
      }
    });
    assertEquals(Map.of(RADIUS, "8-0-8-8"), settingsService.getWritableSettings(PAGE_NAME, Map.of(RADIUS, "08-000-8-8")));
  }

  @Test
  void getDisplaySettingsReadsTheStoredCardsLook() {
    Map<String, Object> display = MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "CARDS",
                                                                                          RADIUS, "32",
                                                                                          APP_COLORS, "true",
                                                                                          NAME_POSITION, "BELOW",
                                                                                          STYLE, "TINT",
                                                                                          BORDER, "true",
                                                                                          HOVER_EFFECT, "POP"));
    assertEquals("32", display.get(RADIUS));
    assertEquals(true, display.get(APP_COLORS));
    assertEquals("BELOW", display.get(NAME_POSITION));
    assertEquals("TINT", display.get(STYLE));
    assertEquals(true, display.get(BORDER));
    assertEquals("POP", display.get(HOVER_EFFECT));
  }

  @Test
  void getWritableSettingsValidatesTheIconSizeRange() {
    assertEquals(Map.of(ICON_SIZE, "12"), settingsService.getWritableSettings(PAGE_NAME, Map.of(ICON_SIZE, "12")));
    assertEquals(Map.of(ICON_SIZE, "80"), settingsService.getWritableSettings(PAGE_NAME, Map.of(ICON_SIZE, "80")));
    assertEquals(Map.of(ICON_SIZE, "32"), settingsService.getWritableSettings(PAGE_NAME, Map.of(ICON_SIZE, "032")));
    for (String value : List.of("11", "81", "0", "-1", "1e1", "45px", "45.5", "", "4500")) {
      assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(ICON_SIZE, value)), value);
    }
  }

  @Test
  void getWritableSettingsValidatesTheColor() {
    assertEquals(Map.of(COLOR, "#e1e8ee"), settingsService.getWritableSettings(PAGE_NAME, Map.of(COLOR, "#e1e8ee")));
    assertEquals(Map.of(COLOR, "#E1E8EE80"), settingsService.getWritableSettings(PAGE_NAME, Map.of(COLOR, " #E1E8EE80 ")));
    // Empty: back to no color
    assertEquals(Map.of(COLOR, ""), settingsService.getWritableSettings(PAGE_NAME, Map.of(COLOR, "")));
    for (String value : List.of("#FFF", "#FFFF", "#GGGGGG", "E1E8EE", "#E1E8EE8", "red", "#E1E8EE</script>", "#E1E8EE';alert(1)//")) {
      assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(COLOR, value)), value);
    }
  }

  @Test
  void getWritableSettingsValidatesTheAlignments() {
    for (String key : List.of(H_ALIGN, V_ALIGN)) {
      for (String alignment : List.of("START", "CENTER", "END")) {
        assertEquals(Map.of(key, alignment), settingsService.getWritableSettings(PAGE_NAME, Map.of(key, alignment)), key);
      }
      for (String alignment : List.of("LEFT", "MIDDLE", "start", "")) {
        assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(key, alignment)), key + "=" + alignment);
      }
    }
  }

  @Test
  void readsStoredDisplaySettingsAsTheirTypeOrNull() {
    assertEquals("COLUMN", MyApplicationsSettingsService.getTemplate("COLUMN"));
    assertNull(MyApplicationsSettingsService.getTemplate(" COLUMN"));
    assertNull(MyApplicationsSettingsService.getTemplate("'+alert(1)+'"));
    assertNull(MyApplicationsSettingsService.getTemplate(null));

    assertEquals(Boolean.TRUE, MyApplicationsSettingsService.getDisplayFlag("true"));
    assertEquals(Boolean.FALSE, MyApplicationsSettingsService.getDisplayFlag("false"));
    assertNull(MyApplicationsSettingsService.getDisplayFlag("alert(1)"));
    assertNull(MyApplicationsSettingsService.getDisplayFlag(null));

    assertEquals(Integer.valueOf(45), MyApplicationsSettingsService.getIconSize("45"));
    assertEquals(Integer.valueOf(12), MyApplicationsSettingsService.getIconSize("12"));
    assertEquals(Integer.valueOf(80), MyApplicationsSettingsService.getIconSize("80"));
    assertNull(MyApplicationsSettingsService.getIconSize("11"));
    assertNull(MyApplicationsSettingsService.getIconSize("81"));
    assertNull(MyApplicationsSettingsService.getIconSize("45);alert(1"));
    assertNull(MyApplicationsSettingsService.getIconSize(null));

    assertEquals("#E1E8EE", MyApplicationsSettingsService.getColor("#E1E8EE"));
    assertEquals("", MyApplicationsSettingsService.getColor("#E1E8EE'</script>"));
    assertEquals("", MyApplicationsSettingsService.getColor(null));

    assertEquals("END", MyApplicationsSettingsService.getAlignment("END"));
    assertNull(MyApplicationsSettingsService.getAlignment("RIGHT"));
    assertNull(MyApplicationsSettingsService.getAlignment(null));
  }

  @Test
  void listAddressOfTheFavoritesCarriesTheNumberOfAppsToList() {
    assertEquals("/app-center/rest/favorites?size=7",
                 MyApplicationsSettingsService.getListAddress(PAGE_NAME,
                                                              LISTING_MODE_FAVORITES,
                                                              SELECTION_MODE_CATEGORY,
                                                              7,
                                                              List.of(3L),
                                                              List.of(5L)));
  }

  @Test
  void listAddressOfChosenApplicationsNamesTheirIds() {
    assertEquals("/app-center/rest/applications/list?settingName=" + PAGE_NAME + "&ids=3%2C12",
                 MyApplicationsSettingsService.getListAddress(PAGE_NAME,
                                                              LISTING_MODE_SELECTED,
                                                              SELECTION_MODE_MANUAL,
                                                              7,
                                                              List.of(3L, 12L),
                                                              List.of(5L)));
  }

  @Test
  void listAddressOfChosenCategoriesNamesTheirIds() {
    assertEquals("/app-center/rest/applications/list?settingName=" + PAGE_NAME + "&categoryIds=5%2C6",
                 MyApplicationsSettingsService.getListAddress(PAGE_NAME,
                                                              LISTING_MODE_SELECTED,
                                                              SELECTION_MODE_CATEGORY,
                                                              7,
                                                              List.of(3L),
                                                              List.of(5L, 6L)));
  }

  @Test
  void listAddressEncodesTheSettingNameAsThePageDoes() {
    assertEquals("/app-center/rest/applications/list?settingName=a+b%26c%3Dd%7E&ids=3",
                 MyApplicationsSettingsService.getListAddress("a b&c=d~",
                                                              LISTING_MODE_SELECTED,
                                                              SELECTION_MODE_MANUAL,
                                                              7,
                                                              List.of(3L),
                                                              List.of()));
  }

  @Test
  void listAddressIsNullForASelectionWithNothingInIt() {
    assertNull(MyApplicationsSettingsService.getListAddress(PAGE_NAME,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE_MANUAL,
                                                            7,
                                                            List.of(),
                                                            List.of(5L)));
    assertNull(MyApplicationsSettingsService.getListAddress(PAGE_NAME,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE_CATEGORY,
                                                            7,
                                                            List.of(3L),
                                                            List.of()));
  }

  @Test
  void getWritableSettingsKeepsFavoritesListingMode() {
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_FAVORITES),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE, " FAVORITES ")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE, "favorites")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE, "MANUAL")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE, "")));
  }

  @Test
  void getWritableSettingsRefusesAnEmptySelectedListingWhole() {
    Map<String, String> parameters1 = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, MAX_APPS_TO_LIST, "8");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, parameters1));
    Map<String, String> parameters2 = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, parameters2));
    Map<String, String> parameters3 = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "1,x");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, parameters3));
  }

  @Test
  void getWritableSettingsRefusesACategoryListingWithApplicationsOnly() {
    Map<String, String> parameters4 = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, APPLICATION_IDS, "3");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, parameters4));
  }

  @Test
  void getWritableSettingsStoresASelectedManualListing() {
    assertEquals(Map.of(LISTING_MODE,
                        LISTING_MODE_SELECTED,
                        SELECTION_MODE,
                        SELECTION_MODE_MANUAL,
                        APPLICATION_IDS,
                        "5,3,9"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_MANUAL,
                                                            APPLICATION_IDS,
                                                            " 5, 3,9,3 ")));
  }

  @Test
  void getWritableSettingsRefusesASelectedListingWithoutItsSelectionMode() {
    Map<String, String> parameters5 = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, APPLICATION_IDS, "4");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, parameters5));
  }

  @Test
  void getWritableSettingsIgnoresASelectionWrittenWithoutItsListingMode() {
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(APPLICATION_IDS, "")));
    assertEquals(Map.of(), settingsService.getWritableSettings(PAGE_NAME, Map.of(APPLICATION_IDS, "4", SELECTION_MODE, SELECTION_MODE_MANUAL)));
    assertEquals(Map.of(MAX_APPS_TO_LIST, "8"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(APPLICATION_IDS, "4", MAX_APPS_TO_LIST, "8")));
  }

  @Test
  void getWritableSettingsKeepsTheApplicationIdsInFavoritesMode() {
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_FAVORITES, SELECTION_MODE, SELECTION_MODE_CATEGORY, APPLICATION_IDS, "5"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_FAVORITES,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_CATEGORY,
                                                            APPLICATION_IDS,
                                                            "5")));
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_FAVORITES, APPLICATION_IDS, ""),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE, LISTING_MODE_FAVORITES, APPLICATION_IDS, "")));
  }

  @Test
  void getWritableSettingsDropsInvalidSelectionValues() {
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(SELECTION_MODE, "manual")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, "1;2")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, "-1")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, "1,,2")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, "1234567890123456789")));
    String overCap = LongStream.rangeClosed(1, ApplicationCenterService.MAX_LISTED_APPLICATIONS + 1L)
                               .mapToObj(String::valueOf)
                               .collect(Collectors.joining(","));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, overCap)));
    String atCapWithDuplicate = LongStream.rangeClosed(1, ApplicationCenterService.MAX_LISTED_APPLICATIONS)
                                          .mapToObj(String::valueOf)
                                          .collect(Collectors.joining(","))
        + ",1";
    assertEquals(ApplicationCenterService.MAX_LISTED_APPLICATIONS,
                 settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, atCapWithDuplicate)).get(APPLICATION_IDS).split(",").length);
  }

  private static Map<String, String> withFavorites(String name, String value) {
    return Map.of(LISTING_MODE, LISTING_MODE_FAVORITES, name, value);
  }

  @Test
  void getWritableSettingsDropsAVeryLongIdListWithoutOverflowing() {
    String veryLong = LongStream.rangeClosed(1, 200_000).mapToObj(String::valueOf).collect(Collectors.joining(","));

    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(APPLICATION_IDS, veryLong)));
    assertEquals(List.of(), MyApplicationsSettingsService.getApplicationIds(veryLong));
  }

  @Test
  void getWritableSettingsDropsTheIdsOfDeletedApplications() {
    when(applicationCenterStorage.getApplication(3L)).thenReturn(null);

    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "5,9"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_MANUAL,
                                                            APPLICATION_IDS,
                                                            "5,3,9")));
    Map<String, String> onlyDeleted = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "3");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, onlyDeleted));
  }

  @Test
  void getWritableSettingsDropsTheIdsOfApplicationsAnotherWindowCreated() {
    Application owned = new Application();
    owned.setContextSettingName(PAGE_NAME);
    Application other = new Application();
    other.setContextSettingName(SITE_NAME);
    when(applicationCenterStorage.getApplication(4L)).thenReturn(owned);
    when(applicationCenterStorage.getApplication(6L)).thenReturn(other);

    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "5,4"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                                       LISTING_MODE_SELECTED,
                                                                       SELECTION_MODE,
                                                                       SELECTION_MODE_MANUAL,
                                                                       APPLICATION_IDS,
                                                                       "5,6,4")));
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_MANUAL, APPLICATION_IDS, "5,6"),
                 settingsService.getWritableSettings(SITE_NAME, Map.of(LISTING_MODE,
                                                                       LISTING_MODE_SELECTED,
                                                                       SELECTION_MODE,
                                                                       SELECTION_MODE_MANUAL,
                                                                       APPLICATION_IDS,
                                                                       "5,6,4")));
  }

  @Test
  void getWritableSettingsStoresASelectedCategoryListing() {
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, CATEGORY_IDS, "7,4"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_CATEGORY,
                                                            CATEGORY_IDS,
                                                            " 7, 4,7")));
  }

  @Test
  void getWritableSettingsRefusesAnEmptySelectedCategoryListing() {
    Map<String, String> noCategory = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY);
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, noCategory));
    Map<String, String> emptyCategories = Map.of(LISTING_MODE,
                                                 LISTING_MODE_SELECTED,
                                                 SELECTION_MODE,
                                                 SELECTION_MODE_CATEGORY,
                                                 CATEGORY_IDS,
                                                 "",
                                                 APPLICATION_IDS,
                                                 "3");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, emptyCategories));
    Map<String, String> invalidCategories = Map.of(LISTING_MODE,
                                                   LISTING_MODE_SELECTED,
                                                   SELECTION_MODE,
                                                   SELECTION_MODE_CATEGORY,
                                                   CATEGORY_IDS,
                                                   "1,x");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, invalidCategories));
    // The categories of a MANUAL listing do not make it listable
    Map<String, String> manualWithCategories = Map.of(LISTING_MODE,
                                                      LISTING_MODE_SELECTED,
                                                      SELECTION_MODE,
                                                      SELECTION_MODE_MANUAL,
                                                      CATEGORY_IDS,
                                                      "7");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, manualWithCategories));
  }

  @Test
  void getWritableSettingsKeepsTheOtherModeList() {
    assertEquals(Map.of(LISTING_MODE,
                        LISTING_MODE_SELECTED,
                        SELECTION_MODE,
                        SELECTION_MODE_CATEGORY,
                        APPLICATION_IDS,
                        "5,9",
                        CATEGORY_IDS,
                        "7"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_CATEGORY,
                                                            APPLICATION_IDS,
                                                            "5,9",
                                                            CATEGORY_IDS,
                                                            "7")));
    assertEquals(Map.of(LISTING_MODE,
                        LISTING_MODE_SELECTED,
                        SELECTION_MODE,
                        SELECTION_MODE_MANUAL,
                        APPLICATION_IDS,
                        "5",
                        CATEGORY_IDS,
                        "7,8"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_MANUAL,
                                                            APPLICATION_IDS,
                                                            "5",
                                                            CATEGORY_IDS,
                                                            "7,8")));
  }

  @Test
  void getWritableSettingsDropsInvalidCategoryIds() {
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(CATEGORY_IDS, "1;2")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(CATEGORY_IDS, "-1")));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(CATEGORY_IDS, "1,,2")));
    String overCap = IntStream.rangeClosed(1, 101).mapToObj(String::valueOf).collect(Collectors.joining(","));
    assertEquals(FAVORITES_ONLY, settingsService.getWritableSettings(PAGE_NAME, withFavorites(CATEGORY_IDS, overCap)));
    String atCap = IntStream.rangeClosed(1, 100).mapToObj(String::valueOf).collect(Collectors.joining(","));
    assertEquals(atCap, settingsService.getWritableSettings(PAGE_NAME, withFavorites(CATEGORY_IDS, atCap)).get(CATEGORY_IDS));
  }

  @Test
  void getWritableSettingsDropsTheIdsOfDeletedCategories() {
    when(metadataService.getMetadataById(4l)).thenReturn(null);
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, CATEGORY_IDS, "7"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_CATEGORY,
                                                            CATEGORY_IDS,
                                                            "4,7")));
    Map<String, String> onlyDeleted = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, CATEGORY_IDS, "4");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, onlyDeleted));
  }

  @Test
  void getWritableSettingsDropsTheIdsOfOtherMetadata() {
    when(metadataService.getMetadataById(5l)).thenReturn(metadata(5l, "tags"));
    assertEquals(Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, CATEGORY_IDS, "7"),
                 settingsService.getWritableSettings(PAGE_NAME, Map.of(LISTING_MODE,
                                                            LISTING_MODE_SELECTED,
                                                            SELECTION_MODE,
                                                            SELECTION_MODE_CATEGORY,
                                                            CATEGORY_IDS,
                                                            "5,7")));
    Map<String, String> onlyTag = Map.of(LISTING_MODE, LISTING_MODE_SELECTED, SELECTION_MODE, SELECTION_MODE_CATEGORY, CATEGORY_IDS, "5");
    assertThrows(IllegalArgumentException.class, () -> settingsService.getWritableSettings(PAGE_NAME, onlyTag));
  }

  @Test
  void getCategoryIdsReadsAValidStoredListOnly() {
    assertEquals(List.of(7l, 4l), MyApplicationsSettingsService.getCategoryIds("7,4,7"));
    assertEquals(List.of(), MyApplicationsSettingsService.getCategoryIds("7,x"));
    assertEquals(List.of(), MyApplicationsSettingsService.getCategoryIds(null));
    String overCap = IntStream.rangeClosed(1, 101).mapToObj(String::valueOf).collect(Collectors.joining(","));
    assertEquals(List.of(), MyApplicationsSettingsService.getCategoryIds(overCap));
  }

  @Test
  void getSelectionModeDefaultsToManual() {
    assertEquals(SELECTION_MODE_CATEGORY, MyApplicationsSettingsService.getSelectionMode(SELECTION_MODE_CATEGORY));
    assertEquals(SELECTION_MODE_MANUAL, MyApplicationsSettingsService.getSelectionMode(null));
    assertEquals(SELECTION_MODE_MANUAL, MyApplicationsSettingsService.getSelectionMode("category"));
  }

  @Test
  void getApplicationIdsReadsAValidStoredListOnly() {
    assertEquals(List.of(5L, 3L), MyApplicationsSettingsService.getApplicationIds("5,3,5"));
    assertEquals(List.of(), MyApplicationsSettingsService.getApplicationIds(null));
    assertEquals(List.of(), MyApplicationsSettingsService.getApplicationIds("5,</script>"));
  }

  @Test
  void getSettingsToStoreChecksTheRightBeforeTheListingMode() {
    Map<String, String> parameters = Map.of(LISTING_MODE, LISTING_MODE_SELECTED);

    assertThrows(IllegalAccessException.class, () -> settingsService.getSettingsToStore(PAGE_NAME, USERNAME, parameters));
    when(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME)).thenReturn(true);
    assertThrows(IllegalArgumentException.class, () -> settingsService.getSettingsToStore(PAGE_NAME, USERNAME, parameters));
  }

  @Test
  void getListingModeDefaultsToFavorites() {
    assertEquals(LISTING_MODE_SELECTED, MyApplicationsSettingsService.getListingMode(LISTING_MODE_SELECTED));
    assertEquals(LISTING_MODE_FAVORITES, MyApplicationsSettingsService.getListingMode(LISTING_MODE_FAVORITES));
    assertEquals(LISTING_MODE_FAVORITES, MyApplicationsSettingsService.getListingMode(null));
    assertEquals(LISTING_MODE_FAVORITES, MyApplicationsSettingsService.getListingMode("selected"));
    assertEquals(LISTING_MODE_FAVORITES, MyApplicationsSettingsService.getListingMode("CATEGORY"));
  }

  @Test
  @SneakyThrows
  void copyHeaderTitleCopiesLegacyLabelsWhenNoneUnderSettingName() {
    Map<Locale, String> labels = Map.of(Locale.ENGLISH, "My shortcuts", Locale.FRENCH, "Mes raccourcis");
    when(translationService.getTranslationField(SETTING_TYPE, LEGACY_ID, HEADER_TITLE_FIELD)).thenReturn(field(labels));

    settingsService.copyHeaderTitle(LEGACY_ID, PAGE_NAME);
    verify(translationService).saveTranslationLabels(SETTING_TYPE, PAGE_NAME, HEADER_TITLE_FIELD, labels, false);
  }

  @Test
  @SneakyThrows
  void copyHeaderTitleCopiesLegacyLabelsOverBlankLabels() {
    Map<Locale, String> labels = Map.of(Locale.ENGLISH, "My shortcuts");
    when(translationService.getTranslationField(SETTING_TYPE, PAGE_NAME, HEADER_TITLE_FIELD)).thenReturn(field(Map.of(Locale.ENGLISH,
                                                                                                                             " ")));
    when(translationService.getTranslationField(SETTING_TYPE, LEGACY_ID, HEADER_TITLE_FIELD)).thenReturn(field(labels));

    settingsService.copyHeaderTitle(LEGACY_ID, PAGE_NAME);
    verify(translationService).saveTranslationLabels(SETTING_TYPE, PAGE_NAME, HEADER_TITLE_FIELD, labels, false);
  }

  @Test
  @SneakyThrows
  void copyHeaderTitleKeepsLabelsAlreadyUnderSettingName() {
    when(translationService.getTranslationField(SETTING_TYPE, PAGE_NAME, HEADER_TITLE_FIELD)).thenReturn(field(Map.of(Locale.ENGLISH,
                                                                                                                             "New")));
    when(translationService.getTranslationField(SETTING_TYPE, LEGACY_ID, HEADER_TITLE_FIELD)).thenReturn(field(Map.of(Locale.ENGLISH,
                                                                                                                             "Old")));

    settingsService.copyHeaderTitle(LEGACY_ID, PAGE_NAME);
    verify(translationService, never()).saveTranslationLabels(anyString(), anyString(), anyString(), any(), anyBoolean());
  }

  @Test
  @SneakyThrows
  void copyHeaderTitleWithoutLegacyLabelsSavesNothing() {
    when(translationService.getTranslationField(SETTING_TYPE, LEGACY_ID, HEADER_TITLE_FIELD)).thenThrow(new ObjectNotFoundException(LEGACY_ID));

    settingsService.copyHeaderTitle(LEGACY_ID, PAGE_NAME);
    verify(translationService, never()).saveTranslationLabels(anyString(), anyString(), anyString(), any(), anyBoolean());
  }

  /**
   * Only 7.2 wrote the key, made of digits: fails the mutant taking the title
   * of a block whose setting name was typed there
   */
  @Test
  void copyHeaderTitleFromAKeyNotMadeOfDigitsMovesNothing() {
    settingsService.copyHeaderTitle("Untitled-12-other", PAGE_NAME);
    settingsService.copyHeaderTitle("42a", PAGE_NAME);
    verifyNoInteractions(translationService);
  }

  @Test
  void copyHeaderTitleWithBlankKeysDoesNothing() {
    settingsService.copyHeaderTitle(null, PAGE_NAME);
    settingsService.copyHeaderTitle(LEGACY_ID, " ");
    verifyNoInteractions(translationService);
  }

  @Test
  void getDisplaySettingsAppliesTheTemplateDefaults() {
    assertNull(MyApplicationsSettingsService.getDisplaySettings(Map.of()));
    assertNull(MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "LIST")));
    assertNull(MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "ROW"), null));

    assertEquals(lifted(display(false, true, false, 32, true, "#00000000", "OUTLINE", "CENTER", "CENTER")),
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "ROW")));
    assertEquals(lifted(display(false, true, true, 45, true, "#00000000", "FILLED", "CENTER", "CENTER")),
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "CARDS")));
    assertEquals(lifted(display(true, true, true, 32, true, "", "NONE", "START", "CENTER")),
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "COLUMN")));
    assertEquals(Set.copyOf(MyApplicationsSettingsService.DISPLAY_SETTINGS),
                 Set.copyOf(MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "ROW")).keySet()));
  }

  /** A list stored before the styles gets the one it is drawn with, until one is stored */
  @Test
  void getDisplaySettingsGivesAFormerListItsStyle() {
    assertStyle("FILLED", true, Map.of(TEMPLATE, "ROW", OUTLINED, "false", LIST_IN_ROW, "false"));
    assertStyle("FILLED", true, Map.of(TEMPLATE, "ROW", OUTLINED, "false", COLOR, "#AABBCC"));
    assertStyle("OUTLINE", true, Map.of(TEMPLATE, "ROW", OUTLINED, "true", COLOR, "#AABBCC"));
    assertStyle("OUTLINE", false, Map.of(TEMPLATE, "CARDS", OUTLINED, "true", LIST_IN_ROW, "false"));
    assertStyle("FILLED", false, Map.of(TEMPLATE, "CARDS", OUTLINED, "false", LIST_IN_ROW, "false"));
    assertStyle("OUTLINE", true, Map.of(TEMPLATE, "COLUMN", OUTLINED, "true", COLOR, "#AABBCC"));
    assertStyle("FILLED", true, Map.of(TEMPLATE, "COLUMN", OUTLINED, "false", COLOR, "#AABBCC"));
    assertStyle("NONE", true, Map.of(TEMPLATE, "COLUMN", OUTLINED, "false"));
    assertStyle("TINT", false, Map.of(TEMPLATE, "ROW", OUTLINED, "true", STYLE, "TINT", LIST_IN_ROW, "false"));
  }

  /**
   * A former list filled or outlined without a color keeps its skin colors,
   * and every former display keeps its raise on hover
   */
  @Test
  void keepFormerStyleLeavesTheReadStyleOfAFormerListUnstored() {
    Map<String, String> outlined = Map.of(TEMPLATE, "ROW", OUTLINED, "true");
    // Sent back as read, its no-fill included, or with no color sent
    Map<String, String> settings = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, "#00000000", HOVER_EFFECT, "LIFT"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, settings);
    assertFalse(settings.containsKey(STYLE));
    assertFalse(settings.containsKey(COLOR));
    assertEquals("LIFT", settings.get(HOVER_EFFECT));
    Map<String, String> noColorSent = new HashMap<>(Map.of(STYLE, "OUTLINE"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, noColorSent);
    assertFalse(noColorSent.containsKey(STYLE));

    // An empty color is the skin color a pick of another display gives back: stored
    Map<String, String> skinColor = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, ""));
    MyApplicationsSettingsService.keepFormerStyle(outlined, skinColor);
    assertEquals("OUTLINE", skinColor.get(STYLE));
    assertEquals("", skinColor.get(COLOR));
    assertEquals("", MyApplicationsSettingsService.getDisplaySettings(skinColor, "ROW").get(COLOR));
    Map<String, String> picked = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, "#AABBCC"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, picked);
    assertEquals("#AABBCC", picked.get(COLOR));
    assertEquals("OUTLINE", picked.get(STYLE));

    Map<String, String> restyled = new HashMap<>(Map.of(STYLE, "FILLED", COLOR, "#00000000"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, restyled);
    assertEquals("FILLED", restyled.get(STYLE));

    Map<String, String> stored = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, ""));
    MyApplicationsSettingsService.keepFormerStyle(Map.of(TEMPLATE, "ROW", STYLE, "OUTLINE"), stored);
    assertEquals("OUTLINE", stored.get(STYLE));

    Map<String, String> otherTemplate = new HashMap<>(Map.of(TEMPLATE, "CARDS", STYLE, "OUTLINE", COLOR, "#00000000"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, otherTemplate);
    assertEquals("OUTLINE", otherTemplate.get(STYLE));

    // The read forces list in row on a former Row list: turning it off stores the style read
    Map<String, String> notInRow = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, "#00000000", LIST_IN_ROW, "false"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, notInRow);
    assertEquals("OUTLINE", notInRow.get(STYLE));
    assertEquals("false", MyApplicationsSettingsService.getDisplaySettings(notInRow, "ROW").get(LIST_IN_ROW).toString());
    Map<String, String> inRow = new HashMap<>(Map.of(STYLE, "OUTLINE", COLOR, "#00000000", LIST_IN_ROW, "true"));
    MyApplicationsSettingsService.keepFormerStyle(outlined, inRow);
    assertFalse(inRow.containsKey(STYLE));
  }

  @Test
  void getDisplaySettingsGivesAFormerListItsColorAndHover() {
    for (String template : List.of("ROW", "CARDS", "COLUMN")) {
      Map<String, Object> filled = MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, template, OUTLINED, "false"));
      assertEquals("LIFT", filled.get(HOVER_EFFECT), template);
      if ("FILLED".equals(filled.get(STYLE))) {
        assertEquals("#00000000", filled.get(COLOR), template);
      }
    }
    assertEquals("#00000000",
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "CARDS", OUTLINED, "false")).get(COLOR));
    assertEquals("", MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "COLUMN")).get(COLOR));
    assertEquals("#00000000", MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "ROW", OUTLINED, "true")).get(COLOR));
    assertEquals("#00000000", MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "COLUMN", OUTLINED, "true")).get(COLOR));
    assertEquals("#AABBCC",
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "ROW", OUTLINED, "true", COLOR, "#AABBCC")).get(COLOR));
    assertEquals("NONE",
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "CARDS", HOVER_EFFECT, "NONE"))
                                              .get(HOVER_EFFECT));
    assertEquals("NONE",
                 MyApplicationsSettingsService.getDisplaySettings(Map.of(TEMPLATE, "CARDS", STYLE, "FILLED"))
                                              .get(HOVER_EFFECT));
  }

  private static Map<String, Object> lifted(Map<String, Object> display) {
    display.put(HOVER_EFFECT, "LIFT");
    return display;
  }

  private static void assertStyle(String style, boolean listInRow, Map<String, String> preferences) {
    Map<String, Object> display = MyApplicationsSettingsService.getDisplaySettings(preferences);
    assertEquals(style, display.get(STYLE), preferences.toString());
    assertEquals(listInRow, display.get(LIST_IN_ROW), preferences.toString());
  }

  @Test
  void getPickedDisplayStartsAListWithNoTemplateAnew() {
    Map<String, String> cards = new HashMap<>(Map.of(TEMPLATE, "CARDS", SHOW_SEE_MORE, "true", LIST_IN_ROW, "true",
                                                     RADIUS, "8", APP_COLORS, "true", BORDER, "true", H_ALIGN, "CENTER", V_ALIGN, "CENTER"));
    cards.putAll(Map.of(STYLE, "FILLED", HOVER_EFFECT, "SHINE", SHOW_ICON, "true", ICON_SIZE, "26", SHOW_NAME, "true",
                        NAME_POSITION, "BELOW"));
    assertEquals(cards, MyApplicationsSettingsService.getPickedDisplay(Map.of(), "CARDS"));
    // No template yet: whatever its settings say, the list was never drawn with them
    assertEquals(cards, MyApplicationsSettingsService.getPickedDisplay(Map.of(TEMPLATE, "LIST", RADIUS, "0"), "CARDS"));
  }

  @Test
  void getPickedDisplayKeepsWhatTheOtherTemplatesShare() {
    // A list stored before the styles too: its look reads as it was drawn, and only the template's own values change
    Map<String, String> stored = Map.of(TEMPLATE, "CARDS", RADIUS, "0", COLOR, "#AABBCC00");
    assertEquals(Map.of(TEMPLATE, "ROW", STYLE, "NONE", HOVER_EFFECT, "NONE", SHOW_ICON, "true", ICON_SIZE, "20", SHOW_NAME, "true",
                        NAME_POSITION, "BELOW"),
                 MyApplicationsSettingsService.getPickedDisplay(stored, "ROW"));
    assertEquals(Map.of(TEMPLATE, "COLUMN", STYLE, "NONE", HOVER_EFFECT, "NONE", SHOW_ICON, "true", ICON_SIZE, "32", SHOW_NAME, "true",
                        NAME_POSITION, "BELOW", H_ALIGN, "START", V_ALIGN, "CENTER"),
                 MyApplicationsSettingsService.getPickedDisplay(stored, "COLUMN"));
  }

  /** A pick clears the no-fill a list saved before the styles stores, so the picked display draws its fill */
  @Test
  void getPickedDisplayClearsTheNoFillOfAFormerList() {
    for (String template : List.of("ROW", "CARDS", "COLUMN")) {
      Map<String, String> stored = Map.of(TEMPLATE, template, OUTLINED, "false", COLOR, "#00000000");
      for (String picked : List.of("ROW", "CARDS", "COLUMN")) {
        Map<String, String> preferences = new HashMap<>(stored);
        preferences.putAll(MyApplicationsSettingsService.getPickedDisplay(stored, picked));
        assertEquals("", preferences.get(COLOR), template + " to " + picked);
        assertEquals("", MyApplicationsSettingsService.getDisplaySettings(preferences, picked).get(COLOR), template + " to " + picked);
      }
    }
    assertFalse(MyApplicationsSettingsService.getPickedDisplay(Map.of(TEMPLATE, "CARDS", COLOR, "#AABBCC"), "ROW").containsKey(COLOR));
  }

  /** A list added from the gallery starts as one whose Cards are picked, without a header */
  @Test
  void theGalleryAddsAListOfCards() throws IOException {
    Map<String, String> preferences = new HashMap<>();
    Matcher preference = Pattern.compile("\\{\"name\": \"(\\w+)\", \"value\": \"(\\w*)\"}")
                                .matcher(Files.readString(Path.of("src/main/resources/portlet-instances.json")));
    while (preference.find()) {
      preferences.put(preference.group(1), preference.group(2));
    }
    Map<String, String> expected = new HashMap<>(MyApplicationsSettingsService.getPickedDisplay(Map.of(), "CARDS"));
    expected.put(SHOW_SEE_MORE, "false");
    expected.put(SHOW_HEADER, "false");
    assertEquals(expected, preferences);
  }

  @Test
  void getDisplaySettingsReadsAValidStoredValueOverTheTemplateDefault() {
    Map<String, String> preferences = Map.of(TEMPLATE, "ROW",
                                             SHOW_ICON, "true",
                                             ICON_SIZE, "81",
                                             COLOR, "#AABBCC",
                                             OUTLINED, "maybe",
                                             H_ALIGN, "END",
                                             V_ALIGN, "DOWN");

    assertEquals(lifted(display(false, true, true, 32, true, "#AABBCC", "OUTLINE", "END", "CENTER")),
                 MyApplicationsSettingsService.getDisplaySettings(preferences));
    assertEquals(lifted(display(false, true, true, 45, true, "#AABBCC", "FILLED", "END", "CENTER")),
                 MyApplicationsSettingsService.getDisplaySettings(preferences, "CARDS"));
  }

  private Map<String, Object> display(boolean showSeeMore, // NOSONAR
                                      boolean listInRow,
                                      boolean showIcon,
                                      int iconSize,
                                      boolean showName,
                                      String color,
                                      String style,
                                      String hAlign,
                                      String vAlign) {
    Map<String, Object> display = new HashMap<>();
    display.put(SHOW_SEE_MORE, showSeeMore);
    display.put(LIST_IN_ROW, listInRow);
    display.put(SHOW_ICON, showIcon);
    display.put(ICON_SIZE, iconSize);
    display.put(SHOW_NAME, showName);
    display.put(COLOR, color);
    display.put(STYLE, style);
    display.put(RADIUS, "4");
    display.put(APP_COLORS, false);
    display.put(NAME_POSITION, "INSIDE");
    display.put(BORDER, false);
    display.put(HOVER_EFFECT, "NONE");
    display.put(H_ALIGN, hAlign);
    display.put(V_ALIGN, vAlign);
    return display;
  }

  private Identity mockUser(boolean administrator) {
    Identity identity = mock(Identity.class);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(userAcl.isAdministrator(identity)).thenReturn(administrator);
    return identity;
  }

  private static Space space(long id) {
    Space space = new Space();
    space.setId(id);
    return space;
  }

  private static Metadata metadata(long id, String type) {
    Metadata metadata = new Metadata();
    metadata.setId(id);
    metadata.setType(new MetadataType(1L, type));
    return metadata;
  }

  private CMSSetting setting(String name, String pageReference, long spaceId) {
    return new CMSSetting(SETTING_TYPE, name, pageReference, spaceId);
  }

  private TranslationField field(Map<Locale, String> labels) {
    return new TranslationField(SETTING_TYPE, null, HEADER_TITLE_FIELD, labels, 0);
  }

  @Test
  void saveHideAllowedStoresTheOptionForAnEditor() throws Exception {
    when(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME)).thenReturn(true);

    HiddenApplicationService.WindowWrite<RuntimeException> windowWrite = () -> {
    };

    settingsService.saveHideAllowed(PAGE_NAME, USERNAME, true, windowWrite);

    verify(hiddenApplicationService).setHideAllowed(MyApplicationsSettingsService.APPLICATION_TYPE, PAGE_NAME, true, windowWrite);
    verify(hiddenApplicationService, never()).setHideAllowed(anyString(), anyString(), anyBoolean());
  }

  @Test
  void saveHideAllowedByANonEditorIsRefused() {
    assertThrows(IllegalAccessException.class, () -> settingsService.saveHideAllowed(PAGE_NAME, USERNAME, false, () -> {
    }));
    verify(hiddenApplicationService, never()).setHideAllowed(anyString(), anyString(), anyBoolean(), any());
    verify(hiddenApplicationService, never()).setHideAllowed(anyString(), anyString(), anyBoolean());
  }

  /**
   * Fails the mutant telling the option of a block its viewer cannot see
   */
  @Test
  void isHideAllowedIsToldToAViewerOfTheBlockOnly() {
    String type = MyApplicationsSettingsService.APPLICATION_TYPE;
    lenient().when(hiddenApplicationService.isHideAllowed(type, PAGE_NAME)).thenReturn(true);
    assertFalse(settingsService.isHideAllowed(PAGE_NAME, USERNAME));

    when(hiddenApplicationService.canView(type, PAGE_NAME, USERNAME)).thenReturn(true);
    assertTrue(settingsService.isHideAllowed(PAGE_NAME, USERNAME));
    when(hiddenApplicationService.isHideAllowed(type, PAGE_NAME)).thenReturn(false);
    assertFalse(settingsService.isHideAllowed(PAGE_NAME, USERNAME));
  }

  @Test
  void isHiddenNeedsTheOptionOn() {
    String type = MyApplicationsSettingsService.APPLICATION_TYPE;
    when(hiddenApplicationService.isHidden(type, PAGE_NAME, USERNAME)).thenReturn(true);
    assertFalse(settingsService.isHidden(PAGE_NAME, USERNAME));

    when(hiddenApplicationService.isHideAllowed(type, PAGE_NAME)).thenReturn(true);
    assertTrue(settingsService.isHideAllowed(PAGE_NAME));
    assertTrue(settingsService.isHidden(PAGE_NAME, USERNAME));
    assertFalse(settingsService.isHidden(PAGE_NAME, "other"));
  }



  @Test
  void ruleOfTheWindowKindIsTheWindowKindServices() {
    SiteKey siteKey = SiteKey.portal("classic");
    Identity member = new Identity(USERNAME);
    when(windowKindService.canEditSettings(SETTING_TYPE, PAGE_NAME, USERNAME)).thenReturn(true);
    when(windowKindService.canEditPageWindowSettings(PAGE_REFERENCE, USERNAME)).thenReturn(true);
    when(windowKindService.canEditSiteLayoutWindowSettings(siteKey, USERNAME)).thenReturn(true);
    when(windowKindService.canViewSiteLayoutWindow(PAGE_REFERENCE, member)).thenReturn(true);
    when(windowKindService.isSharedLayoutWindow(SHARED_NAME, PAGE_REFERENCE)).thenReturn(true);
    when(windowKindService.isSiteLayoutWindow(SITE_NAME, PAGE_REFERENCE)).thenReturn(true);

    assertTrue(settingsService.canEditSettings(PAGE_NAME, USERNAME));
    assertFalse(settingsService.canEditSettings(SITE_NAME, USERNAME));
    assertTrue(settingsService.canEditPageWindowSettings(PAGE_REFERENCE, USERNAME));
    assertTrue(settingsService.canEditSiteLayoutWindowSettings(siteKey, USERNAME));
    assertTrue(settingsService.canViewSiteLayoutWindow(PAGE_REFERENCE, member));
    assertTrue(settingsService.isSharedLayoutWindow(SHARED_NAME, PAGE_REFERENCE));
    assertTrue(settingsService.isSiteLayoutWindow(SITE_NAME, PAGE_REFERENCE));
  }

  @Test
  void theNamesAndTheContextOfAWindowAreTheWindowKindServices() {
    SiteKey siteKey = SiteKey.portal("classic");
    when(windowKindService.generateSettingName("12", WindowKind.SITE_LAYOUT)).thenReturn(SITE_NAME);
    when(windowKindService.getSettingPageReference(SITE_NAME, PAGE_REFERENCE, siteKey)).thenReturn("portal::classic::home");
    when(windowKindService.getContextSpaceId(SITE_NAME, PAGE_REFERENCE)).thenReturn(5L);

    assertEquals(SITE_NAME, settingsService.generateSettingName("12", WindowKind.SITE_LAYOUT));
    assertEquals("portal::classic::home", settingsService.getSettingPageReference(SITE_NAME, PAGE_REFERENCE, siteKey));
    assertEquals(5L, settingsService.getContextSpaceId(SITE_NAME, PAGE_REFERENCE));
  }
}
