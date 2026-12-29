/**
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * 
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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.upload.UploadResource;
import org.exoplatform.upload.UploadService;
import org.exoplatform.web.security.codec.CodecInitializer;

import io.meeds.appcenter.constant.ApplicationType;
import io.meeds.appcenter.dao.ApplicationDAO;
import io.meeds.appcenter.dao.FavoriteApplicationDAO;
import io.meeds.appcenter.entity.ApplicationEntity;
import io.meeds.appcenter.entity.FavoriteApplicationEntity;
import io.meeds.appcenter.model.Application;
import io.meeds.appcenter.model.ApplicationForm;
import io.meeds.appcenter.model.exception.ApplicationNotFoundException;

import lombok.SneakyThrows;

@SpringBootTest(classes = { ApplicationCenterStorage.class })
@ExtendWith(MockitoExtension.class)
public class ApplicationCenterStorageTest {

  private static final String      SHORTCUT      = "G";

  private static final String      HELP_PAGE_URL = "helpPageUrl";

  private static final String      URL           = "url";

  private static final String      PERMISSIONS_2 = "permissions2";

  private static final String      PERMISSIONS_1 = "permissions1";

  private static final String      DESCRIPTION   = "description";

  private static final String      TITLE         = "title";

  private static final String      TEST_USER     = "testuser";

  private static final Long        ID            = 2l;

  private static final Long        IMAGE_FILE_ID = 55L;

  private static final Long        SPACE_ID      = 5L;

  private static final String      SETTING_NAME  = "Untitled-12-1b4e28ba-2fa1-11d2-883f-0016d3cca427";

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

  @BeforeEach
  void setup() {
    when(applicationDAO.save(any())).thenAnswer(invocation -> {
      ApplicationEntity entity = invocation.getArgument(0);
      if (entity.getId() == null) {
        entity.setId(ID);
      }
      when(applicationDAO.findById(ID)).thenReturn(Optional.of(entity));
      return entity;
    });
    doAnswer(invocation -> {
      ApplicationEntity entity = invocation.getArgument(0);
      when(applicationDAO.findById(entity.getId())).thenReturn(Optional.empty());
      return null;
    }).when(applicationDAO).delete(any());
  }

  @Test
  void createApplication() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.createApplication(null));
    Application application = application(null);
    Application storedApplication = applicationCenterStorage.createApplication(application);
    assertNotNull(storedApplication);
    assertNotNull(storedApplication.getId());
    assertTrue(storedApplication.getId() > 0);

    storedApplication.setId(null);
    assertEquals(application, storedApplication);
  }

  @Test
  @SneakyThrows
  void createApplicationWithAttachment() {
    ApplicationForm application = new ApplicationForm(application(null));

    String uploadId = "uploadId";
    application.setImageUploadId(uploadId);
    UploadResource uploadResource = mock(UploadResource.class);
    when(uploadService.getUploadResource(uploadId)).thenReturn(uploadResource);
    when(uploadResource.getStoreLocation()).thenReturn(getClass().getResource("/applications.json").getFile());

    Application storedApplication = applicationCenterStorage.createApplication(application);
    assertNotNull(storedApplication);
    verify(fileService).writeFile(any());

    long fileId = 55l;
    when(fileService.writeFile(any())).thenAnswer(invocation -> {
      FileItem fileItem = invocation.getArgument(0);
      fileItem.setFileInfo(new FileInfo(fileId, null, null, null, 0l, null, null, null, false));
      return fileItem;
    });
    storedApplication = applicationCenterStorage.createApplication(application);
    assertEquals(fileId, storedApplication.getImageFileId());
  }

  @Test
  @SneakyThrows
  void updateApplication() {
    ApplicationEntity existingApplication = applicationEntity(ID);
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(existingApplication));

    Application application = application(ID);
    applicationCenterStorage.updateApplication(application);
    Application storedApplication = applicationCenterStorage.getApplication(ID);

    assertNotNull(storedApplication);
    assertNotNull(storedApplication.getId());
    assertEquals(application, storedApplication);
  }

  @Test
  @SneakyThrows
  void findSystemApplicationByUrl() {
    Application application = applicationCenterStorage.findSystemApplicationByUrl(URL);
    assertNull(application);

    ApplicationEntity existingApplication = applicationEntity(ID);
    when(applicationDAO.findBySystemIsTrueAndUrl(URL)).thenReturn(Collections.singletonList(existingApplication));
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(existingApplication));

    application = applicationCenterStorage.findSystemApplicationByUrl(URL);
    assertNotNull(application);
  }

  @Test
  @SneakyThrows
  void updateApplicationWithAttachment() {
    ApplicationEntity existingApplication = applicationEntity(ID);
    existingApplication.setMandatory(false);
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(existingApplication));

    ApplicationForm application = new ApplicationForm(application(ID));

    String uploadId = "uploadId";
    application.setImageUploadId(uploadId);
    UploadResource uploadResource = mock(UploadResource.class);
    when(uploadService.getUploadResource(uploadId)).thenReturn(uploadResource);
    when(uploadResource.getStoreLocation()).thenReturn(getClass().getResource("/applications.json").getFile());

    long fileId = 55l;
    when(fileService.updateFile(any())).thenAnswer(invocation -> {
      FileItem fileItem = invocation.getArgument(0);
      fileItem.setFileInfo(new FileInfo(fileId, null, null, null, 0l, null, null, null, false));
      return fileItem;
    });

    applicationCenterStorage.updateApplication(application);
    verify(fileService).deleteFile(anyLong());
    verify(fileService).updateFile(any());
    verify(applicationDAO).save(argThat(applicationEntity -> applicationEntity.getImageFileId() != null
                                                             && applicationEntity.getImageFileId() == fileId));
  }

  @Test
  @SneakyThrows
  void deleteApplication() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.deleteApplication(0));
    assertThrows(ApplicationNotFoundException.class, () -> applicationCenterStorage.deleteApplication(5000L));

    Application application = application(null);

    Application storedApplication = applicationCenterStorage.createApplication(application);
    applicationCenterStorage.deleteApplication(storedApplication.getId());
    assertNull(applicationCenterStorage.getApplication(storedApplication.getId()));
  }

  @Test
  @SneakyThrows
  void getApplication() {
    assertNull(applicationCenterStorage.getApplication(50000l));

    Application application = application(null);
    Application storedApplication = applicationCenterStorage.createApplication(application);
    storedApplication = applicationCenterStorage.getApplication(storedApplication.getId());
    assertNotNull(storedApplication);
    assertNotNull(storedApplication.getId());
    assertEquals(application.getTitle(), storedApplication.getTitle());
    assertEquals(application.getUrl(), storedApplication.getUrl());
    assertEquals(application.getImageFileId(), storedApplication.getImageFileId());
    assertEquals(application.getDescription(), storedApplication.getDescription());
    assertEquals(application.isActive(), storedApplication.isActive());
    assertEquals(application.isMandatory(), storedApplication.isMandatory());
    assertEquals(application.getPermissions(), storedApplication.getPermissions());
  }

  @Test
  @SneakyThrows
  void addApplicationToUserFavorite() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.addApplicationToUserFavorite(0, TEST_USER));
    assertThrows(ApplicationNotFoundException.class,
                 () -> applicationCenterStorage.addApplicationToUserFavorite(50000, TEST_USER));

    Application application = application(ID);

    Application storedApplication = applicationCenterStorage.createApplication(application);
    applicationCenterStorage.addApplicationToUserFavorite(storedApplication.getId(), TEST_USER);

    verify(favoriteApplicationDAO).save(argThat(fav -> fav.getFavorite() != null
                                                       && fav.getFavorite().booleanValue()
                                                       && fav.getUserName().equals(TEST_USER)
                                                       && fav.getApplication().getId().equals(ID)));
  }

  @Test
  @SneakyThrows
  void addApplicationToUserFavoriteWhenExisting() {
    Application application = application(ID);
    Application storedApplication = applicationCenterStorage.createApplication(application);
    when(favoriteApplicationDAO.getFavoriteAppByUserNameAndAppId(ID,
                                                                 TEST_USER)).thenReturn(new FavoriteApplicationEntity(ID,
                                                                                                                      null,
                                                                                                                      TEST_USER,
                                                                                                                      5l,
                                                                                                                      false));

    applicationCenterStorage.addApplicationToUserFavorite(storedApplication.getId(), TEST_USER);

    verify(favoriteApplicationDAO).save(argThat(fav -> fav.getFavorite() != null
                                                       && fav.getFavorite().booleanValue()
                                                       && fav.getUserName().equals(TEST_USER)));
  }

  @Test
  @SneakyThrows
  void updateFavoriteApplicationOrder() {
    FavoriteApplicationEntity favoriteApplicationEntity = mock(FavoriteApplicationEntity.class);
    when(favoriteApplicationDAO.getFavoriteAppByUserNameAndAppId(ID, TEST_USER)).thenReturn(favoriteApplicationEntity);
    applicationCenterStorage.updateFavoriteApplicationOrder(ID, TEST_USER, 1l);

    verify(favoriteApplicationDAO).save(favoriteApplicationEntity);

    applicationCenterStorage.updateFavoriteApplicationOrder(ID, TEST_USER, 1l);
    verify(favoriteApplicationDAO, times(2)).save(favoriteApplicationEntity);
  }

  @Test
  @SneakyThrows
  void deleteApplicationFavorite() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.deleteApplicationFavorite(0L, TEST_USER));
    applicationCenterStorage.deleteApplicationFavorite(50000L, TEST_USER);
    Application application = application(null);
    Application storedApplication = applicationCenterStorage.createApplication(application);
    applicationCenterStorage.addApplicationToUserFavorite(storedApplication.getId(), TEST_USER);
    applicationCenterStorage.deleteApplicationFavorite(storedApplication.getId(), TEST_USER);
  }

  @Test
  void getApplications() {
    List<Application> applications = applicationCenterStorage.getApplications(null);
    assertNotNull(applications);
    assertEquals(0, applications.size());

    applications = applicationCenterStorage.getApplications(TITLE);
    assertNotNull(applications);
    assertEquals(0, applications.size());

    when(applicationDAO.getApplicationIds()).thenReturn(Arrays.asList(3l, 2l, 5l));
    when(applicationDAO.getApplicationIds(TITLE)).thenReturn(Arrays.asList(3l, 5l));
    when(applicationDAO.getApplicationIds(URL)).thenReturn(Collections.singletonList(3l));

    when(applicationDAO.findById(2l)).thenReturn(Optional.of(applicationEntity(2l)));
    when(applicationDAO.findById(3l)).thenReturn(Optional.of(applicationEntity(3l)));
    when(applicationDAO.findById(5l)).thenReturn(Optional.of(applicationEntity(5l)));

    applications = applicationCenterStorage.getApplications(null);
    assertNotNull(applications);
    assertEquals(3, applications.size());

    applications = applicationCenterStorage.getApplications(TITLE);
    assertNotNull(applications);
    assertEquals(2, applications.size());

    applications = applicationCenterStorage.getApplications(URL);
    assertNotNull(applications);
    assertEquals(1, applications.size());
  }

  @Test
  void theSortedIdsOfAllApplicationsAreUnmodifiable() {
    when(applicationDAO.getApplicationIds()).thenReturn(new ArrayList<>(List.of(3L, 2L)));

    List<Long> applicationIds = applicationCenterStorage.getApplicationIds(null);

    assertEquals(List.of(3L, 2L), applicationIds);
    assertThrows(UnsupportedOperationException.class, () -> applicationIds.add(5L));
  }

  @Test
  void countApplications() {
    assertEquals(0l, applicationCenterStorage.countApplications());
    when(applicationDAO.count()).thenReturn(1l);
    assertEquals(1l, applicationCenterStorage.countApplications());
  }

  @Test
  void getFavoriteApplicationIdsReadsTheUserEntriesOnceForTheList() {
    Application defaultWithoutEntry = listedApplication(1L, true);
    Application otherWithoutEntry = listedApplication(2L, false);
    Application defaultUnchecked = listedApplication(3L, true);
    Application checked = listedApplication(4L, false);
    Application defaultWithNullFlag = listedApplication(5L, true);
    Application otherWithNullFlag = listedApplication(6L, false);
    when(favoriteApplicationDAO.getFavoriteFlags(TEST_USER,
                                                 List.of(1L, 2L, 3L, 4L, 5L, 6L))).thenReturn(Arrays.asList(new Object[] { 3L, false },
                                                                                                            new Object[] { 4L, true },
                                                                                                            new Object[] { 5L, null },
                                                                                                            new Object[] { 6L, null }));

    assertEquals(Set.of(1L, 4L),
                 applicationCenterStorage.getFavoriteApplicationIds(List.of(defaultWithoutEntry,
                                                                            otherWithoutEntry,
                                                                            defaultUnchecked,
                                                                            checked,
                                                                            defaultWithNullFlag,
                                                                            otherWithNullFlag),
                                                                    TEST_USER));
    verify(favoriteApplicationDAO, times(1)).getFavoriteFlags(any(), any());
    verify(favoriteApplicationDAO, never()).getFavoriteAppByUserNameAndAppId(any(), any());
    verify(applicationDAO, never()).findById(any());
  }

  @Test
  void getFavoriteApplicationIdsSendsNoQueryForAnEmptyList() {
    List<Application> applications = Collections.emptyList();
    assertEquals(Set.of(), applicationCenterStorage.getFavoriteApplicationIds(applications, TEST_USER));
    verify(favoriteApplicationDAO, never()).getFavoriteFlags(any(), any());
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.getFavoriteApplicationIds(applications, null));
  }

  private Application listedApplication(Long id, boolean isDefault) {
    Application application = new Application();
    application.setId(id);
    application.setDefault(isDefault);
    return application;
  }

  @Test
  @SneakyThrows
  void countFavorites() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.countFavorites(null));
    assertEquals(0, applicationCenterStorage.countFavorites(TEST_USER));
    when(favoriteApplicationDAO.countFavoritesForUser(TEST_USER)).thenReturn(1l);
    assertEquals(1, applicationCenterStorage.countFavorites(TEST_USER));
  }

  @Test
  @SneakyThrows
  void getSystemApplications() {
    when(applicationDAO.getSystemApplicationIds()).thenReturn(Collections.singletonList(ID));
    ApplicationEntity applicationEntity = mock(ApplicationEntity.class);
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(applicationEntity));
    assertEquals(1, applicationCenterStorage.getSystemApplications().size());
  }

  @Test
  void createApplicationIsOwnedByNoWindowWhateverTheApplicationCarries() {
    Application application = application(null);
    application.setContextSettingName(SETTING_NAME);
    application.setContextSpaceId(SPACE_ID);

    Application storedApplication = applicationCenterStorage.createApplication(application);

    verify(applicationDAO).save(argThat(entity -> entity.getContextSettingName() == null && entity.getContextSpaceId() == null));
    assertNull(storedApplication.getContextSettingName());
    assertNull(storedApplication.getContextSpaceId());
    assertFalse(storedApplication.isContextual());
  }

  @Test
  void createContextApplicationIsOwnedByTheWindow() {
    assertThrows(IllegalArgumentException.class, () -> applicationCenterStorage.createContextApplication(null, SETTING_NAME, 0));
    assertThrows(IllegalArgumentException.class,
                 () -> applicationCenterStorage.createContextApplication(application(null), " ", 0));
    verify(applicationDAO, never()).save(any());

    Application application = application(null);
    application.setImageFileId(IMAGE_FILE_ID);
    Application storedApplication = applicationCenterStorage.createContextApplication(application, SETTING_NAME, SPACE_ID);

    verify(applicationDAO).save(argThat(entity -> SETTING_NAME.equals(entity.getContextSettingName())
                                                  && SPACE_ID.equals(entity.getContextSpaceId())
                                                  && IMAGE_FILE_ID.equals(entity.getImageFileId())));
    assertEquals(SETTING_NAME, storedApplication.getContextSettingName());
    assertEquals(SPACE_ID, storedApplication.getContextSpaceId());
    assertTrue(storedApplication.isContextual());
    verify(uploadService, never()).getUploadResource(any());
  }

  @Test
  void createContextApplicationDeletesTheIllustrationOfAnApplicationTheDatabaseRefuses() {
    Application application = application(null);
    application.setImageFileId(IMAGE_FILE_ID);
    doThrow(new IllegalStateException("insert refused")).when(applicationDAO).save(any());

    assertThrows(IllegalStateException.class,
                 () -> applicationCenterStorage.createContextApplication(application, SETTING_NAME, SPACE_ID));
    verify(fileService).deleteFile(IMAGE_FILE_ID);
  }

  @Test
  void createContextApplicationKeepsTheIllustrationOfAnApplicationCreated() {
    Application application = application(null);
    application.setImageFileId(IMAGE_FILE_ID);
    when(fileService.getFileInfo(IMAGE_FILE_ID)).thenThrow(new IllegalStateException("read refused"));

    assertThrows(IllegalStateException.class,
                 () -> applicationCenterStorage.createContextApplication(application, SETTING_NAME, SPACE_ID));
    verify(applicationDAO).save(any());
    verify(fileService, never()).deleteFile(anyLong());
  }

  @Test
  void deleteIllustration() {
    applicationCenterStorage.deleteIllustration(IMAGE_FILE_ID);
    verify(fileService).deleteFile(IMAGE_FILE_ID);
  }

  @Test
  void updateApplicationKeepsTheStoredOwner() {
    ApplicationEntity existingApplication = applicationEntity(ID);
    existingApplication.setContextSettingName(SETTING_NAME);
    existingApplication.setContextSpaceId(SPACE_ID);
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(existingApplication));

    Application application = application(ID);
    application.setContextSettingName("Untitled-13-forged");
    application.setContextSpaceId(SPACE_ID + 1);
    applicationCenterStorage.updateApplication(application);
    verify(applicationDAO).save(argThat(entity -> SETTING_NAME.equals(entity.getContextSettingName())
                                                  && SPACE_ID.equals(entity.getContextSpaceId())));

    ApplicationEntity catalogApplication = applicationEntity(ID);
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(catalogApplication));
    application.setContextSettingName(SETTING_NAME);
    application.setContextSpaceId(SPACE_ID);
    applicationCenterStorage.updateApplication(application);
    verify(applicationDAO).save(argThat(entity -> entity.getContextSettingName() == null && entity.getContextSpaceId() == null));
  }

  /**
   * Fails the mutants taking the owner or the system flag from the
   * application, keeping the replaced illustration, deleting it before the
   * save, and deleting the new one
   */
  @Test
  void updateContextApplicationKeepsTheStoredOwnerAndDeletesTheReplacedIllustrationOnceSaved() throws Exception {
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(contextApplicationEntity()));
    Application application = application(ID);
    application.setContextSettingName("Untitled-13-forged");
    application.setContextSpaceId(SPACE_ID + 1);
    application.setSystem(true);
    application.setImageFileId(IMAGE_FILE_ID + 1);

    applicationCenterStorage.updateContextApplication(application);

    InOrder inOrder = inOrder(applicationDAO, fileService);
    inOrder.verify(applicationDAO).save(argThat(entity -> SETTING_NAME.equals(entity.getContextSettingName())
                                                          && SPACE_ID.equals(entity.getContextSpaceId())
                                                          && !entity.isSystem()
                                                          && Long.valueOf(IMAGE_FILE_ID + 1).equals(entity.getImageFileId())));
    inOrder.verify(fileService).deleteFile(IMAGE_FILE_ID);
    verify(fileService, never()).deleteFile(IMAGE_FILE_ID + 1);
  }

  /**
   * Fails the mutants deleting the illustration the application keeps, and
   * keeping the one it removes
   */
  @Test
  void updateContextApplicationDeletesTheIllustrationItRemovesOnly() throws Exception {
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(contextApplicationEntity()));
    Application application = application(ID);
    application.setImageFileId(IMAGE_FILE_ID);
    applicationCenterStorage.updateContextApplication(application);
    verify(fileService, never()).deleteFile(anyLong());

    when(applicationDAO.findById(ID)).thenReturn(Optional.of(contextApplicationEntity()));
    application.setImageFileId(null);
    applicationCenterStorage.updateContextApplication(application);
    verify(applicationDAO).save(argThat(entity -> entity.getImageFileId() == null));
    verify(fileService).deleteFile(IMAGE_FILE_ID);
  }

  /**
   * A new illustration is the caller's: fails the mutants deleting the
   * illustration of an application the database refuses, the stored one
   * included when the update keeps it, and failing an update done because its
   * former illustration is not deleted
   */
  @Test
  void updateContextApplicationDeletesNoIllustrationOfAnApplicationTheDatabaseRefuses() {
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(contextApplicationEntity()));
    doThrow(new IllegalStateException("update refused")).when(applicationDAO).save(any());
    Application application = application(ID);
    application.setImageFileId(IMAGE_FILE_ID + 1);

    assertThrows(IllegalStateException.class, () -> applicationCenterStorage.updateContextApplication(application));
    verify(fileService, never()).deleteFile(anyLong());

    doAnswer(invocation -> invocation.getArgument(0)).when(applicationDAO).save(any());
    doThrow(new IllegalStateException("delete refused")).when(fileService).deleteFile(IMAGE_FILE_ID);
    assertDoesNotThrow(() -> applicationCenterStorage.updateContextApplication(application));
  }

  /**
   * Fails the mutants deleting the illustration the application gives when
   * the application cannot be read: it is the stored one when the update keeps
   * it, and a read refused while the application exists would delete it
   */
  @Test
  void updateContextApplicationDeletesNoIllustrationOfAnApplicationItCannotRead() {
    Application application = application(ID);
    application.setImageFileId(IMAGE_FILE_ID);
    when(applicationDAO.findById(ID)).thenReturn(Optional.empty());
    assertThrows(ApplicationNotFoundException.class, () -> applicationCenterStorage.updateContextApplication(application));

    when(applicationDAO.findById(ID)).thenThrow(new IllegalStateException("read refused"));
    assertThrows(IllegalStateException.class, () -> applicationCenterStorage.updateContextApplication(application));
    verify(fileService, never()).deleteFile(anyLong());
    verify(applicationDAO, never()).save(any());
  }

  @Test
  void getContextApplicationIds() {
    when(applicationDAO.findIdsByContextSpaceId(SPACE_ID)).thenReturn(List.of(ID));
    assertEquals(List.of(ID), applicationCenterStorage.getContextApplicationIds(SPACE_ID));
  }

  @Test
  void readUploadReadsAtMostOneByteMoreThanTheBound(@TempDir Path tempDir) throws Exception {
    Path file = Files.write(tempDir.resolve("upload"), new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10 });
    mockUpload("uploadId", file.toString(), UploadResource.UPLOADED_STATUS);

    assertArrayEquals(new byte[] { 1, 2, 3, 4, 5 }, applicationCenterStorage.readUpload("uploadId", 4));
    assertArrayEquals(new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10 }, applicationCenterStorage.readUpload("uploadId", 10));
  }

  @Test
  void readUploadReturnsNullWithoutACompletedUpload(@TempDir Path tempDir) throws Exception {
    assertNull(applicationCenterStorage.readUpload(null, 4));
    assertNull(applicationCenterStorage.readUpload("unknown", 4));

    Path file = Files.write(tempDir.resolve("upload"), new byte[] { 1, 2, 3 });
    mockUpload("uploading", file.toString(), UploadResource.UPLOADING_STATUS);
    assertNull(applicationCenterStorage.readUpload("uploading", 4));

    mockUpload("failed", file.toString(), UploadResource.FAILED_STATUS);
    assertNull(applicationCenterStorage.readUpload("failed", 4));

    mockUpload("missingFile", tempDir.resolve("missing").toString(), UploadResource.UPLOADED_STATUS);
    assertNull(applicationCenterStorage.readUpload("missingFile", 4));
  }

  @Test
  void removeUpload() {
    applicationCenterStorage.removeUpload(" ");
    verify(uploadService, never()).removeUploadResource(any());

    applicationCenterStorage.removeUpload("uploadId");
    verify(uploadService).removeUploadResource("uploadId");
  }

  @Test
  void saveIllustrationStoresTheContentWithTheGivenType() throws Exception {
    List<FileInfo> writtenFiles = new ArrayList<>();
    when(fileService.writeFile(any())).thenAnswer(invocation -> {
      FileItem fileItem = invocation.getArgument(0);
      FileInfo fileInfo = fileItem.getFileInfo();
      writtenFiles.add(fileInfo);
      fileItem.setFileInfo(new FileInfo(IMAGE_FILE_ID,
                                        fileInfo.getName(),
                                        fileInfo.getMimetype(),
                                        fileInfo.getNameSpace(),
                                        fileInfo.getSize(),
                                        null,
                                        null,
                                        null,
                                        false));
      return fileItem;
    });

    assertEquals(IMAGE_FILE_ID, applicationCenterStorage.saveIllustration(new byte[] { 1, 2, 3 }, "image/png"));
    assertEquals(1, writtenFiles.size());
    assertEquals("image/png", writtenFiles.get(0).getMimetype());
    assertEquals(3, writtenFiles.get(0).getSize());
    assertEquals(ApplicationCenterStorage.NAME_SPACE, writtenFiles.get(0).getNameSpace());
  }

  private void mockUpload(String uploadId, String storeLocation, int status) {
    UploadResource uploadResource = mock(UploadResource.class);
    lenient().when(uploadResource.getStoreLocation()).thenReturn(storeLocation);
    lenient().when(uploadResource.getStatus()).thenReturn(status);
    when(uploadService.getUploadResource(uploadId)).thenReturn(uploadResource);
  }

  /**
   * The token of an illustration URL authorizes that URL: fails the mutant
   * checking a token with another provider or type than the one the URL's
   * token is generated with, which no token then matches
   */
  @Test
  void isIllustrationTokenValidAcceptsTheTokenOfTheIllustrationUrl() {
    when(applicationDAO.findById(ID)).thenReturn(Optional.of(applicationEntity(ID)));
    ReflectionTestUtils.setField(applicationCenterStorage, "codecInitializer", mock(CodecInitializer.class));
    try (MockedStatic<LinkProvider> linkProvider = mockStatic(LinkProvider.class)) {
      linkProvider.when(() -> LinkProvider.generateAttachmentToken(any(), any(), any(), any()))
                  .thenAnswer(invocation -> StringUtils.join(invocation.getArguments(), ':'));
      linkProvider.when(() -> LinkProvider.isAttachmentTokenValid(any(), any(), any(), any(), any())).thenCallRealMethod();
      String imageUrl = applicationCenterStorage.getApplication(ID).getImageUrl();
      String token = URLDecoder.decode(StringUtils.substringAfter(imageUrl, "&r="), StandardCharsets.UTF_8);
      long version = Long.parseLong(StringUtils.substringBetween(imageUrl, "?v=", "&r="));

      assertTrue(applicationCenterStorage.isIllustrationTokenValid(ID, token, version));
      assertFalse(applicationCenterStorage.isIllustrationTokenValid(ID, token, version + 1));
      assertFalse(applicationCenterStorage.isIllustrationTokenValid(ID + 1, token, version));
    } finally {
      ReflectionTestUtils.setField(applicationCenterStorage, "codecInitializer", null);
    }
  }

  @Test
  void createApplicationStoresAndReadsItsColor() {
    Application created = applicationCenterStorage.createApplication(application(null));
    verify(applicationDAO).save(argThat(saved -> "#E0569B".equals(saved.getColor())));
    assertEquals("#E0569B", created.getColor());
  }

  private ApplicationEntity applicationEntity(Long id) {
    return new ApplicationEntity(id,
                                 TITLE + "1",
                                 DESCRIPTION + "1",
                                 ApplicationType.LINK,
                                 "url",
                                 true,
                                 "icon",
                                 HELP_PAGE_URL + "1",
                                 6l,
                                 true,
                                 false,
                                 false,
                                 false,
                                 false,
                                 true,
                                 SHORTCUT,
                                 Collections.singletonList(PERMISSIONS_2),
                                 false,
                                 null,
                                 false,
                                 null,
                                 false,
                                 false,
                                 null,
                                 null,
                                 "#7B61FF",
                                 null);
  }

  private ApplicationEntity contextApplicationEntity() {
    ApplicationEntity applicationEntity = applicationEntity(ID);
    applicationEntity.setContextSettingName(SETTING_NAME);
    applicationEntity.setContextSpaceId(SPACE_ID);
    applicationEntity.setImageFileId(IMAGE_FILE_ID);
    return applicationEntity;
  }

  private Application application(Long id) {
    return new Application(id,
                           TITLE,
                           URL,
                           true,
                           HELP_PAGE_URL,
                           DESCRIPTION,
                           SHORTCUT,
                           ApplicationType.LINK,
                           false,
                           true,
                           false,
                           true,
                           false,
                           true,
                           Collections.singletonList(PERMISSIONS_1),
                           null,
                           null,
                           "icon",
                           null,
                           null,
                           false,
                           false,
                           null,
                           false,
                           false,
                           null,
                           null,
                           "#E0569B");
  }

}
