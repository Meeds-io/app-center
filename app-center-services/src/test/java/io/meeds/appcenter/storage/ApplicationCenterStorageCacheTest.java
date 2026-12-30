/**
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
package io.meeds.appcenter.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.upload.UploadService;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.dao.ApplicationDAO;
import io.meeds.appcenter.dao.FavoriteApplicationDAO;
import io.meeds.appcenter.entity.ApplicationEntity;
import io.meeds.appcenter.entity.FavoriteApplicationEntity;
import io.meeds.appcenter.model.Application;

/**
 * The reads and writes of the cached applications, against a real cache
 * manager: a key drift of an eviction is a silent no-op a mocked storage
 * cannot see.
 */
@SpringBootTest(classes = { ApplicationCenterStorage.class, ApplicationCenterStorageCacheTest.CacheTestConfiguration.class })
@ExtendWith(MockitoExtension.class)
class ApplicationCenterStorageCacheTest {

  private static final String      CACHE_NAME   = "app-center.application";

  private static final Long        ID           = 2L;

  private static final String      SETTING_NAME = "Untitled-12";

  private static final String      BADGE_NAME   = "chatUnread";

  private static final List<String> BADGE_URLS  = List.of("ChatDrawer");

  @MockitoBean
  private FileService              fileService;

  @MockitoBean
  private ApplicationDAO           applicationDAO;

  @MockitoBean
  private FavoriteApplicationDAO   favoriteApplicationDAO;

  @MockitoBean
  private UploadService            uploadService;

  @Autowired
  private ApplicationCenterStorage applicationCenterStorage;

  @Autowired
  private CacheManager             cacheManager;

  @Configuration
  @EnableCaching
  static class CacheTestConfiguration {
    @Bean
    ConcurrentMapCacheManager cacheManager() {
      return new ConcurrentMapCacheManager(CACHE_NAME, ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME);
    }
  }

  /**
   * The cache manager is a singleton of the shared test context, so an entry
   * left by one test would leak into the next.
   */
  @BeforeEach
  void setup() {
    cacheManager.getCache(CACHE_NAME).clear();
    cacheManager.getCache(ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME).clear();
  }

  /**
   * Fails the mutants dropping the eviction or keying it on anything but the
   * application id: every later read by id, the drawer's listing and the
   * portlet's included, would serve the application as it was before the edit
   */
  @Test
  void updateContextApplicationEvictsTheApplicationReadById() throws Exception {
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(contextApplicationEntity("Before")));
    when(applicationDAO.save(any())).thenAnswer(invocation -> {
      ApplicationEntity saved = invocation.getArgument(0);
      when(applicationDAO.findById(ID)).thenReturn(Optional.of(saved));
      return saved;
    });
    assertEquals("Before", applicationCenterStorage.getApplication(ID).getTitle());
    assertEquals("Before", applicationCenterStorage.getApplication(ID).getTitle());
    verify(applicationDAO, times(1)).findById(ID);

    Application application = new Application(applicationCenterStorage.getApplication(ID));
    application.setTitle("After");
    applicationCenterStorage.updateContextApplication(application);

    assertEquals("After", applicationCenterStorage.getApplication(ID).getTitle());
  }

  /**
   * Fails on a list reading past the cache: each listing then costs one read
   * per application
   */
  @Test
  void getApplicationsReadsEachApplicationOnceThroughTheCache() {
    mockApplications(1L, 2L, 3L);

    List<Application> first = applicationCenterStorage.getApplications(null);
    List<Application> second = applicationCenterStorage.getApplications(null);

    assertEquals(List.of("App 1", "App 2", "App 3"), first.stream().map(Application::getTitle).toList());
    assertEquals(first, second);
    verify(applicationDAO, times(1)).findById(1L);
    verify(applicationDAO, times(1)).findById(2L);
    verify(applicationDAO, times(1)).findById(3L);
  }

  /**
   * Fails on a list handing out the cached instances, which its caller
   * decorates in place
   */
  @Test
  void getApplicationsHandsOutCopiesOfTheCachedApplications() {
    mockApplications(1L);

    Application listed = applicationCenterStorage.getApplications(null).get(0);
    listed.setTitle("Translated");
    listed.getPermissions().clear();
    listed.setCategoryIds(List.of(7L));

    Application cached = applicationCenterStorage.getApplication(1L);
    assertEquals("App 1", cached.getTitle());
    assertEquals(List.of("*:/spaces/team"), cached.getPermissions());
    assertNull(cached.getCategoryIds());
  }

  @Test
  void getMandatoryAndFavoriteApplicationsReadsEachApplicationThroughTheCache() {
    mockApplications(1L, 2L);
    Pageable pageable = Pageable.unpaged();
    when(applicationDAO.findFavoriteAndMandatoryApplications("john",
                                                             pageable)).thenReturn(new PageImpl<>(List.of(favorite(1L),
                                                                                                          favorite(2L))));

    applicationCenterStorage.getMandatoryAndFavoriteApplications("john", pageable).get(0).setTitle("Translated");

    assertEquals(List.of("App 1", "App 2"),
                 applicationCenterStorage.getMandatoryAndFavoriteApplications("john", pageable)
                                         .stream()
                                         .map(Application::getTitle)
                                         .toList());
    verify(applicationDAO, times(1)).findById(1L);
    verify(applicationDAO, times(1)).findById(2L);
  }

  @Test
  void updateApplicationEvictsTheApplicationListed() {
    mockApplications(1L);
    when(applicationDAO.save(any())).thenAnswer(invocation -> {
      ApplicationEntity saved = invocation.getArgument(0);
      when(applicationDAO.findById(1L)).thenReturn(Optional.of(saved));
      return saved;
    });
    Application application = applicationCenterStorage.getApplications(null).get(0);
    application.setTitle("After");

    applicationCenterStorage.updateApplication(application);

    assertEquals("After", applicationCenterStorage.getApplications(null).get(0).getTitle());
  }

  @Test
  void deleteApplicationEvictsTheApplicationListed() throws Exception {
    mockApplications(1L);
    assertEquals(1, applicationCenterStorage.getApplications(null).size());

    applicationCenterStorage.deleteApplication(1L);
    when(applicationDAO.findById(1L)).thenReturn(Optional.empty());

    assertEquals(0, applicationCenterStorage.getApplications(null).size());
  }

  /**
   * Fails on a list of all the applications reading the ids again: each page
   * request then costs that read
   */
  @Test
  void theSortedIdsOfAllTheApplicationsAreReadOnce() {
    mockApplications(1L, 2L);

    assertEquals(2, applicationCenterStorage.getApplications(null).size());
    assertEquals(2, applicationCenterStorage.getApplications(null).size());
    assertEquals(List.of(1L, 2L), applicationCenterStorage.getApplicationIds(null));
    assertEquals(List.of(1L, 2L), applicationCenterStorage.getApplicationIds(" "));

    verify(applicationDAO, times(1)).getApplicationIds();
  }

  /**
   * Fails on a badge reading its applications again: each page then costs one
   * read per badge
   */
  @Test
  void theApplicationsOfABadgeAreReadOnce() {
    mockApplications(1L, 2L);
    when(applicationDAO.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS)).thenReturn(List.of(1L));
    when(applicationDAO.getApplicationIdsByBadgeName("mail")).thenReturn(List.of(2L));

    assertEquals(List.of("App 1"), titlesOfBadge(BADGE_NAME, BADGE_URLS));
    assertEquals(List.of("App 1"), titlesOfBadge(BADGE_NAME, BADGE_URLS));
    assertEquals(List.of("App 2"), titlesOfBadge("mail", List.of()));
    assertEquals(List.of("App 2"), titlesOfBadge("mail", List.of()));

    verify(applicationDAO, times(1)).getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS);
    verify(applicationDAO, times(1)).getApplicationIdsByBadgeName("mail");
  }

  @Test
  void aBadgeWithNoApplicationIsReadOnceToo() {
    assertEquals(List.of(), titlesOfBadge(BADGE_NAME, BADGE_URLS));
    assertEquals(List.of(), titlesOfBadge(BADGE_NAME, BADGE_URLS));

    verify(applicationDAO, times(1)).getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS);
  }

  /** A portlet installed since adds its url to those of the badge */
  @Test
  void aBadgeWithOtherUrlsIsReadAgain() {
    mockApplications(1L, 2L);
    List<String> urls = List.of("ChatDrawer", "ChatPortlet");
    when(applicationDAO.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS)).thenReturn(List.of(1L));
    when(applicationDAO.getApplicationIdsByBadge(BADGE_NAME, urls)).thenReturn(List.of(1L, 2L));

    assertEquals(List.of("App 1"), titlesOfBadge(BADGE_NAME, BADGE_URLS));
    assertEquals(List.of("App 1", "App 2"), titlesOfBadge(BADGE_NAME, urls));
  }

  /** Two badges can have the same urls, none by example: each keeps its own list */
  @Test
  void twoBadgesWithTheSameUrlsHaveTheirOwnApplications() {
    mockApplications(1L, 2L);
    when(applicationDAO.getApplicationIdsByBadgeName("mail")).thenReturn(List.of(1L));
    when(applicationDAO.getApplicationIdsByBadgeName("agenda")).thenReturn(List.of(2L));

    assertEquals(List.of("App 1"), titlesOfBadge("mail", List.of()));
    assertEquals(List.of("App 2"), titlesOfBadge("agenda", List.of()));
  }

  @Test
  void aKeywordSearchIsReadEachTime() {
    when(applicationDAO.getApplicationIds("app")).thenReturn(List.of(1L), List.of(2L));

    assertEquals(List.of(1L), applicationCenterStorage.getApplicationIds("app"));
    assertEquals(List.of(2L), applicationCenterStorage.getApplicationIds("app"));
  }

  @Test
  void createApplicationForgetsTheSortedIds() throws Throwable {
    mockApplications(ID);
    mockSave();
    Application application = new Application(applicationCenterStorage.getApplication(ID));

    assertForgetsTheSortedIds(() -> applicationCenterStorage.createApplication(application));
  }

  @Test
  void createContextApplicationForgetsTheSortedIds() throws Throwable {
    mockApplications(ID);
    mockSave();
    Application application = new Application(applicationCenterStorage.getApplication(ID));

    assertForgetsTheSortedIds(() -> applicationCenterStorage.createContextApplication(application, SETTING_NAME, 5L));
  }

  @Test
  void updateApplicationForgetsTheSortedIds() throws Throwable {
    mockApplications(ID);
    mockSave();
    Application application = new Application(applicationCenterStorage.getApplication(ID));

    assertForgetsTheSortedIds(() -> applicationCenterStorage.updateApplication(application));
  }

  @Test
  void updateContextApplicationForgetsTheSortedIds() throws Throwable {
    mockApplications(ID);
    mockSave();
    Application application = new Application(applicationCenterStorage.getApplication(ID));

    assertForgetsTheSortedIds(() -> applicationCenterStorage.updateContextApplication(application));
  }

  @Test
  void deleteApplicationForgetsTheSortedIds() throws Throwable {
    mockApplications(ID);

    assertForgetsTheSortedIds(() -> applicationCenterStorage.deleteApplication(ID));
  }

  @Test
  void aChangedTitleMovesTheApplicationInTheList() {
    Map<Long, ApplicationEntity> stored = new HashMap<>();
    for (Map.Entry<Long, String> application : Map.of(1L, "Beta", 2L, "Alpha").entrySet()) {
      ApplicationEntity entity = contextApplicationEntity(application.getValue());
      entity.setId(application.getKey());
      stored.put(application.getKey(), entity);
    }
    when(applicationDAO.getApplicationIds()).thenAnswer(invocation -> stored.values()
                                                                            .stream()
                                                                            .sorted(Comparator.comparing(ApplicationEntity::getTitle))
                                                                            .map(ApplicationEntity::getId)
                                                                            .toList());
    when(applicationDAO.findById(anyLong())).thenAnswer(invocation -> Optional.ofNullable(stored.get(invocation.<Long> getArgument(0))));
    when(applicationDAO.save(any())).thenAnswer(invocation -> {
      ApplicationEntity saved = invocation.getArgument(0);
      stored.put(saved.getId(), saved);
      return saved;
    });
    assertEquals(List.of("Alpha", "Beta"), listedTitles());

    Application application = new Application(applicationCenterStorage.getApplication(1L));
    application.setTitle("Aaa");
    applicationCenterStorage.updateApplication(application);

    assertEquals(List.of("Aaa", "Alpha"), listedTitles());
  }

  @Test
  void aCallerCannotChangeTheListKept() {
    List<Long> stored = new ArrayList<>(List.of(1L, 2L));
    when(applicationDAO.getApplicationIds()).thenReturn(stored);

    List<Long> listed = applicationCenterStorage.getApplicationIds(null);
    assertThrows(UnsupportedOperationException.class, () -> listed.add(3L));
    assertThrows(UnsupportedOperationException.class, () -> listed.remove(0));
    stored.add(3L);

    assertEquals(List.of(1L, 2L), applicationCenterStorage.getApplicationIds(null));
  }

  private List<String> titlesOfBadge(String badgeName, List<String> urls) {
    return applicationCenterStorage.getApplicationsByBadge(badgeName, urls).stream().map(Application::getTitle).toList();
  }

  private List<String> listedTitles() {
    return applicationCenterStorage.getApplications(null).stream().map(Application::getTitle).toList();
  }

  private void assertForgetsTheSortedIds(Executable write) throws Throwable {
    when(applicationDAO.getApplicationIds()).thenReturn(List.of(ID), List.of(ID, 3L));
    assertEquals(List.of(ID), applicationCenterStorage.getApplicationIds(null));
    assertEquals(List.of(ID), applicationCenterStorage.getApplicationIds(null));

    when(applicationDAO.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS)).thenReturn(List.of(ID), List.of(4L));
    assertEquals(List.of(ID), applicationCenterStorage.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS));
    assertEquals(List.of(ID), applicationCenterStorage.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS));

    write.execute();

    assertEquals(List.of(ID, 3L), applicationCenterStorage.getApplicationIds(null));
    assertEquals(List.of(4L), applicationCenterStorage.getApplicationIdsByBadge(BADGE_NAME, BADGE_URLS));
  }

  private void mockSave() {
    when(applicationDAO.save(any())).thenAnswer(invocation -> {
      ApplicationEntity saved = invocation.getArgument(0);
      if (saved.getId() == null) {
        saved.setId(ID);
      }
      when(applicationDAO.findById(saved.getId())).thenReturn(Optional.of(saved));
      return saved;
    });
  }

  private void mockApplications(Long... ids) {
    when(applicationDAO.getApplicationIds()).thenReturn(List.of(ids));
    for (Long id : ids) {
      ApplicationEntity entity = contextApplicationEntity("App " + id);
      entity.setId(id);
      when(applicationDAO.findById(id)).thenReturn(Optional.of(entity));
    }
  }

  private FavoriteApplicationEntity favorite(Long applicationId) {
    ApplicationEntity applicationEntity = new ApplicationEntity();
    applicationEntity.setId(applicationId);
    return new FavoriteApplicationEntity(null, applicationEntity, "john", 0L, true);
  }

  private ApplicationEntity contextApplicationEntity(String title) {
    ApplicationEntity applicationEntity = new ApplicationEntity(ID,
                                                                title,
                                                                "description",
                                                                ApplicationType.LINK,
                                                                "https://meeds.io",
                                                                true,
                                                                "fa-star",
                                                                null,
                                                                null,
                                                                true,
                                                                false,
                                                                false,
                                                                false,
                                                                false,
                                                                true,
                                                                null,
                                                                Collections.singletonList("*:/spaces/team"),
                                                                false,
                                                                null,
                                                                false,
                                                                null,
                                                                false,
                                                                false,
                                                                null,
                                                                null,
                                                                null,
                                                                null);
    applicationEntity.setContextSettingName(SETTING_NAME);
    return applicationEntity;
  }

}
