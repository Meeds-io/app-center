/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.appcenter.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.services.cache.CacheService;
import org.exoplatform.services.cache.concurrent.ConcurrentFIFOExoCache;
import org.exoplatform.upload.UploadService;

import io.meeds.appcenter.dao.ApplicationDAO;
import io.meeds.appcenter.dao.FavoriteApplicationDAO;
import io.meeds.appcenter.entity.ApplicationEntity;
import io.meeds.spring.kernel.KernelCacheManagerAdapter;

/**
 * The cached read by id against the cache manager the platform runs, whose
 * evictions only reach the loads started through its synchronized path.
 */
@SpringBootTest(classes = { ApplicationCenterStorage.class,
    ApplicationCenterStorageKernelCacheTest.KernelCacheTestConfiguration.class })
class ApplicationCenterStorageKernelCacheTest {

  private static final String      CACHE_NAME = "app-center.application";

  private static final long        ID         = 2L;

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
  static class KernelCacheTestConfiguration {
    @Bean
    KernelCacheManagerAdapter cacheManager(Environment environment) {
      CacheService cacheService = mock(CacheService.class);
      doReturn(new ConcurrentFIFOExoCache<>(CACHE_NAME, 10)).when(cacheService).getCacheInstance(CACHE_NAME);
      doReturn(new ConcurrentFIFOExoCache<>(ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME,
                                            10)).when(cacheService)
                                               .getCacheInstance(ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME);
      return new KernelCacheManagerAdapter(cacheService, environment);
    }
  }

  /**
   * A load that reads the application before a write evicts it, and ends after,
   * keeps nothing: the next read loads the application again. Fails without
   * {@code sync = true}, which would keep the former application.
   */
  @Test
  void aLoadOverlappingAnEvictionIsNotKept() {
    when(applicationDAO.findById(ID)).thenAnswer(invocation -> {
      cacheManager.getCache(CACHE_NAME).evict(ID);
      return Optional.of(application("Before"));
    }).thenReturn(Optional.of(application("After")));

    assertEquals("Before", applicationCenterStorage.getApplication(ID).getTitle());
    assertEquals("After", applicationCenterStorage.getApplication(ID).getTitle());
    assertEquals("After", applicationCenterStorage.getApplication(ID).getTitle());
    verify(applicationDAO, times(2)).findById(ID);
  }

  /**
   * A load of the sorted ids that reads before a write clears the lists, and ends
   * after, keeps nothing. Fails without {@code sync = true}, which would keep
   * the former list.
   */
  @Test
  void aLoadOfTheSortedIdsOverlappingAChangeIsNotKept() {
    when(applicationDAO.getApplicationIds()).thenAnswer(invocation -> {
      cacheManager.getCache(ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME).clear();
      return List.of(1L);
    }).thenReturn(List.of(2L));

    assertEquals(List.of(1L), applicationCenterStorage.getApplicationIds(null));
    assertEquals(List.of(2L), applicationCenterStorage.getApplicationIds(null));
    assertEquals(List.of(2L), applicationCenterStorage.getApplicationIds(null));
    verify(applicationDAO, times(2)).getApplicationIds();
  }

  /**
   * The same for the applications of a badge
   */
  @Test
  void aLoadOfTheApplicationsOfABadgeOverlappingAChangeIsNotKept() {
    List<String> urls = List.of("ChatDrawer");
    when(applicationDAO.getApplicationIdsByBadge("chatUnread", urls)).thenAnswer(invocation -> {
      cacheManager.getCache(ApplicationCenterStorage.APPLICATION_IDS_CACHE_NAME).clear();
      return List.of(1L);
    }).thenReturn(List.of(2L));

    assertEquals(List.of(1L), applicationCenterStorage.getApplicationIdsByBadge("chatUnread", urls));
    assertEquals(List.of(2L), applicationCenterStorage.getApplicationIdsByBadge("chatUnread", urls));
    assertEquals(List.of(2L), applicationCenterStorage.getApplicationIdsByBadge("chatUnread", urls));
    verify(applicationDAO, times(2)).getApplicationIdsByBadge("chatUnread", urls);
  }

  private ApplicationEntity application(String title) {
    ApplicationEntity applicationEntity = new ApplicationEntity();
    applicationEntity.setId(ID);
    applicationEntity.setTitle(title);
    return applicationEntity;
  }

}
