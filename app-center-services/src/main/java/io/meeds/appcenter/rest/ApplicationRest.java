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
package io.meeds.appcenter.rest;

import static io.meeds.appcenter.rest.util.RestUtils.privateAnswer;
import static io.meeds.appcenter.rest.util.RestUtils.privateRefusal;

import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.services.FileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.appcenter.constant.PlacementSide;
import io.meeds.appcenter.model.Application;
import io.meeds.appcenter.model.ApplicationCenterSettings;
import io.meeds.appcenter.model.ApplicationForm;
import io.meeds.appcenter.model.ApplicationList;
import io.meeds.appcenter.model.ApplicationListFilter;
import io.meeds.appcenter.model.ApplicationPlacements;
import io.meeds.appcenter.model.exception.ApplicationNotFoundException;
import io.meeds.appcenter.service.ApplicationCenterService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("applications")
@Tag(name = "/app-center/rest/applications", description = "Manage and access application center applications") // NOSONAR
public class ApplicationRest {

  private static final Log         LOG = ExoLogger.getLogger(ApplicationRest.class);

  /**
   * Cache directives of an answer that depends on the current user from a URL
   * that names no user: the platform sets none, so a shared cache could serve
   * it to another user. Set before the call, a refusal the handler renders
   * carries them too.
   */
  private static final String      NOT_SHARED_CACHE_CONTROL = CacheControl.noStore().cachePrivate().getHeaderValue();

  @Autowired
  private ApplicationCenterService appCenterService;

  @Autowired
  private FileService fileService;

  @GetMapping
  @Secured("users")
  @Operation(summary = "Retrieves all authorized applications for currently authenticated user", method = "GET", description = "Return list of applications in json format")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "500", description = "Internal server error") })
  public ResponseEntity<ApplicationList> getActiveApplications(
                                                               HttpServletRequest request,
                                                               @Parameter(description = "Query Offset", required = true)
                                                               @RequestParam("offset")
                                                               Optional<Integer> offset,
                                                               @Parameter(description = "Query results limit", required = true)
                                                               @RequestParam("limit")
                                                               Optional<Integer> limit,
                                                               @Parameter(description = "Keyword to search in applications title and url", required = false)
                                                               @RequestParam("keyword")
                                                               Optional<String> keyword) {
    return privateAnswer(appCenterService.getActiveApplications(offset.orElse(0),
                                                                limit.orElse(0),
                                                                keyword.orElse(null),
                                                                request.getLocale(),
                                                                request.getRemoteUser()));
  }

  @GetMapping(path = "list")
  @Secured("users")
  @Operation(summary = "Retrieves the applications a Shortcuts portlet lists", method = "GET", description = "Returns, in the order of the ids, or grouped per category in the order of the category ids, the active applications the current user may access, unknown and forbidden ids skipped")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "More than 100 ids or category ids, or both ids and category ids"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting") })
  public List<Application> getListedApplications(
                                                 HttpServletRequest request,
                                                 HttpServletResponse response,
                                                 @Parameter(description = "CMS setting name of the portlet window", required = true)
                                                 @RequestParam("settingName")
                                                 String settingName,
                                                 @Parameter(description = "Ordered application ids, comma-separated", required = false)
                                                 @RequestParam(name = "ids", required = false)
                                                 List<Long> ids,
                                                 @Parameter(description = "Ordered category ids, comma-separated", required = false)
                                                 @RequestParam(name = "categoryIds", required = false)
                                                 List<Long> categoryIds) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, NOT_SHARED_CACHE_CONTROL);
    try {
      return appCenterService.getListedApplications(new ApplicationListFilter(settingName, ids, categoryIds),
                                                    request.getLocale(),
                                                    request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "contextual/list")
  @Secured("users")
  @Operation(summary = "Retrieves the applications a Shortcuts portlet lists, for its settings drawer", method = "GET", description = "As applications/list, for a user who may edit the portlet's settings, plus the applications the portlet created whose audience excludes the user, unless an administrator emptied that audience. The applications the portlet created carry their categoryIds: empty when they have none, null when they could not be read")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "More than 100 ids"),
    @ApiResponse(responseCode = "403", description = "Not allowed to edit the portlet's settings"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting") })
  public List<Application> getContextApplications(
                                                  HttpServletRequest request,
                                                  HttpServletResponse response,
                                                  @Parameter(description = "CMS setting name of the portlet window", required = true)
                                                  @RequestParam("settingName")
                                                  String settingName,
                                                  @Parameter(description = "Ordered application ids, comma-separated", required = false)
                                                  @RequestParam(name = "ids", required = false)
                                                  List<Long> ids) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, NOT_SHARED_CACHE_CONTROL);
    try {
      return appCenterService.getContextApplications(new ApplicationListFilter(settingName, ids),
                                                     request.getLocale(),
                                                     request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "contextual/suggest")
  @Secured("users")
  @Operation(summary = "Suggests the applications a Shortcuts portlet may list", method = "GET", description = "Returns active, non-personal applications the current user may access, and the applications the portlet created, matching the keyword. The applications the portlet created carry their categoryIds, as on contextual/list")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "More than 100 excluded ids"),
    @ApiResponse(responseCode = "403", description = "Not allowed to edit the portlet's settings"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting") })
  public List<Application> getContextSuggestions(
                                                 HttpServletRequest request,
                                                 HttpServletResponse response,
                                                 @Parameter(description = "CMS setting name of the portlet window", required = true)
                                                 @RequestParam("settingName")
                                                 String settingName,
                                                 @Parameter(description = "Keyword to search in applications title and url", required = false)
                                                 @RequestParam(name = "keyword", required = false)
                                                 String keyword,
                                                 @Parameter(description = "Application ids already selected, never suggested, at most 100", required = false)
                                                 @RequestParam(name = "excludedIds", required = false)
                                                 List<Long> excludedIds,
                                                 @Parameter(description = "Query Offset", required = false)
                                                 @RequestParam(name = "offset", defaultValue = "0")
                                                 int offset,
                                                 @Parameter(description = "Query results limit, at most 20", required = false)
                                                 @RequestParam(name = "limit", defaultValue = "20")
                                                 int limit) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, NOT_SHARED_CACHE_CONTROL);
    try {
      return appCenterService.getContextSuggestions(settingName,
                                                    keyword,
                                                    excludedIds,
                                                    offset,
                                                    limit,
                                                    request.getLocale(),
                                                    request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @PostMapping(path = "contextual")
  @Secured("users")
  @Operation(summary = "Creates an application listed only by a Shortcuts portlet", method = "POST", description = "Creates, from the settings of a Shortcuts portlet, an application only that portlet lists, displayed to the audience of the portlet's context, and returns it")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid field or illustration, the response's message naming it"),
    @ApiResponse(responseCode = "403", description = "Not allowed to manage the applications of the portlet"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting, or space of its context") })
  public Application createContextApplication(
                                              HttpServletRequest request,
                                              @Parameter(description = "CMS setting name of the portlet window", required = true)
                                              @RequestParam("settingName")
                                              String settingName,
                                              @RequestBody
                                              ApplicationForm application) {
    try {
      return appCenterService.createContextApplication(application, settingName, request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @PutMapping(path = "contextual/{applicationId}")
  @Secured("users")
  @Operation(summary = "Updates an application a Shortcuts portlet created", method = "PUT", description = "Updates, from the settings of the Shortcuts portlet that created it, an application only that portlet lists, with the fields its form offers, and returns it without its permissions, its badge resolved, with its categoryIds (null when they could not be read)")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Invalid field or illustration, or application not created by a Shortcuts portlet, or by another one, the response's message naming which"),
    @ApiResponse(responseCode = "403", description = "Not allowed to manage the applications of the portlet"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting, or unknown application, or one the portlet does not manage that the user may not access") })
  public Application updateContextApplication(
                                              HttpServletRequest request,
                                              @Parameter(description = "Application technical id to update", required = true)
                                              @PathVariable("applicationId")
                                              long applicationId,
                                              @Parameter(description = "CMS setting name of the portlet window", required = true)
                                              @RequestParam("settingName")
                                              String settingName,
                                              @RequestBody
                                              ApplicationForm application) {
    try {
      return appCenterService.updateContextApplication(applicationId, application, settingName, request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @DeleteMapping(path = "contextual/{applicationId}")
  @Secured("users")
  @Operation(summary = "Deletes an application a Shortcuts portlet created", method = "DELETE", description = "Deletes, from the settings of the Shortcuts portlet that created it, an application only that portlet lists")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Application not created by a Shortcuts portlet, or by another one, the response's message telling which"),
    @ApiResponse(responseCode = "403", description = "Not allowed to manage the applications of the portlet"),
    @ApiResponse(responseCode = "404", description = "Unknown portlet setting, or unknown application, or one the portlet does not manage that the user may not access") })
  public void deleteContextApplication(
                                       HttpServletRequest request,
                                       @Parameter(description = "Application technical id to delete", required = true)
                                       @PathVariable("applicationId")
                                       long applicationId,
                                       @Parameter(description = "CMS setting name of the portlet window", required = true)
                                       @RequestParam("settingName")
                                       String settingName) {
    try {
      appCenterService.deleteContextApplication(applicationId, settingName, request.getRemoteUser());
    } catch (ObjectNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "all")
  @Secured("administrators")
  @Operation(summary = "Retrieves all available applications", method = "GET", description = "Return list of applications in json format")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "500", description = "Internal server error") })
  public ResponseEntity<ApplicationList> getApplications(
                                                         HttpServletRequest request,
                                                         @Parameter(description = "Query Offset", required = true)
                                                         @RequestParam("offset")
                                                         Optional<Integer> offset,
                                                         @Parameter(description = "Query results limit", required = true)
                                                         @RequestParam("limit")
                                                         Optional<Integer> limit,
                                                         @Parameter(description = "Keyword to search in applications title and url", required = true)
                                                         @RequestParam("keyword")
                                                         Optional<String> keyword) {
    return privateAnswer(appCenterService.getApplications(offset.orElse(0),
                                                          limit.orElse(0),
                                                          keyword.orElse(null),
                                                          request.getLocale()));
  }

  @PostMapping
  @Secured("administrators")
  @Operation(summary = "Creates a new application in application center", method = "GET", description = "Creates a new application in application center and returns an empty response")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Bad Request"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "409", description = "Conflict") })
  public Application createApplication(
                                       HttpServletRequest request,
                                       @RequestBody
                                       ApplicationForm application) {
    try {
      return appCenterService.createApplication(application, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @PutMapping
  @Secured("administrators")
  @Operation(summary = "Updates an existing application identified by its id or title or url", method = "GET", description = "Updates an existing application identified by its id or title or url")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "500", description = "Internal server error") })
  public void updateApplication(
                                HttpServletRequest request,
                                @RequestBody
                                ApplicationForm application) {
    try {
      application.setChangedManually(true);
      appCenterService.updateApplication(application, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    } catch (ApplicationNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @DeleteMapping(path = "{applicationId}")
  @Secured("administrators")
  @Operation(summary = "Deletes an existing application identified by its id", method = "GET", description = "Deletes an existing application identified by its id")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "500", description = "Internal server error") })
  public void deleteApplication(
                                HttpServletRequest request,
                                @Parameter(description = "Application technical id to delete", required = true)
                                @PathVariable("applicationId")
                                Long applicationId) {
    try {
      appCenterService.deleteApplication(applicationId, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    } catch (ApplicationNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "/settings")
  @Secured("users")
  @Operation(summary = "Retrieves app-center global settings", method = "GET")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public ResponseEntity<ApplicationCenterSettings> getSettings() {
    return privateAnswer(appCenterService.getSettings());
  }

  @PostMapping(path = "/settings")
  @Secured("administrators")
  @Operation(summary = "Saves app-center global settings", method = "POST")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation") })
  public void saveSettings(
                           HttpServletRequest request,
                           @RequestBody
                           ApplicationCenterSettings settings) {
    try {
      appCenterService.saveSettings(settings, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
  }

  @GetMapping(path = "placements")
  @Secured("users")
  @Operation(summary = "Retrieves the applications stuck to each layout side by the authenticated user", method = "GET")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public ResponseEntity<ApplicationPlacements> getApplicationPlacements(
                                                                        HttpServletRequest request,
                                                                        @Parameter(description = "Current site name, used to compute whether stuck panels may display on it")
                                                                        @RequestParam(name = "siteName", required = false)
                                                                        String siteName) {
    return privateAnswer(appCenterService.getApplicationPlacements(request.getRemoteUser(), siteName));
  }

  @GetMapping(path = "lightOnly")
  @Secured("users")
  @Operation(summary = "Retrieves the ids of the portlet instances that keep their light display whatever the user's display mode", method = "GET")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public ResponseEntity<List<String>> getLightOnlyPortletInstanceIds(HttpServletRequest request) {
    return privateAnswer(appCenterService.getLightOnlyPortletInstanceIds(request.getRemoteUser()));
  }

  @PutMapping(path = "placements/{side}")
  @Secured("users")
  @Operation(summary = "Sticks an application to the given layout side for the authenticated user", method = "PUT")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Bad Request: an application that may not be stuck, the response's message telling it; or an invalid side, with no message"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "404", description = "Not found") })
  public void stickApplication(
                               HttpServletRequest request,
                               @Parameter(description = "Layout side to stick the application to: left or right", required = true)
                               @PathVariable("side")
                               String side,
                               @Parameter(description = "Application technical id to stick", required = true)
                               @RequestParam("applicationId")
                               Long applicationId) {
    try {
      appCenterService.stickApplication(applicationId, placementSide(side), request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (ApplicationNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @DeleteMapping(path = "placements/{side}")
  @Secured("users")
  @Operation(summary = "Removes the application stuck to the given layout side for the authenticated user", method = "DELETE")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Bad Request") })
  public void unstickApplication(
                                 HttpServletRequest request,
                                 @Parameter(description = "Layout side to free: left or right", required = true)
                                 @PathVariable("side")
                                 String side) {
    try {
      appCenterService.unstickApplication(placementSide(side), request.getRemoteUser());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }


  private PlacementSide placementSide(String side) {
    try {
      return PlacementSide.valueOf(StringUtils.upperCase(side));
    } catch (IllegalArgumentException | NullPointerException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "appCenter.placement.invalidSide");
    }
  }

  @PostMapping(path = "/personal")
  @Secured("users")
  @Operation(summary = "Creates a personal URL application for the authenticated user", method = "POST")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "400", description = "Bad Request"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation") })
  public Application createPersonalApplication(
                                               HttpServletRequest request,
                                               @RequestBody
                                               ApplicationForm application) {
    try {
      return appCenterService.createPersonalApplication(application, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @PutMapping(path = "/personal/{applicationId}")
  @Secured("users")
  @Operation(summary = "Updates a personal URL application owned by the authenticated user", method = "PUT")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "404", description = "Not found") })
  public void updatePersonalApplication(
                                        HttpServletRequest request,
                                        @PathVariable("applicationId")
                                        Long applicationId,
                                        @RequestBody
                                        ApplicationForm application) {
    application.setId(applicationId);
    try {
      appCenterService.updatePersonalApplication(application, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (ApplicationNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @DeleteMapping(path = "/personal/{applicationId}")
  @Secured("users")
  @Operation(summary = "Deletes a personal URL application owned by the authenticated user", method = "DELETE")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Request fulfilled"),
    @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
    @ApiResponse(responseCode = "404", description = "Not found") })
  public void deletePersonalApplication(
                                        HttpServletRequest request,
                                        @PathVariable("applicationId")
                                        Long applicationId) {
    try {
      appCenterService.deletePersonalApplication(applicationId, request.getRemoteUser());
    } catch (IllegalAccessException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
    } catch (ApplicationNotFoundException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @GetMapping(path = "/illustration/{applicationId}")
  @Operation(summary = "Gets an application illustration by application id", method = "GET", description = "This can only be done by the logged in user.")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
    @ApiResponse(responseCode = "500", description = "Internal server error"),
    @ApiResponse(responseCode = "400", description = "Invalid query input"),
    @ApiResponse(responseCode = "404", description = "Resource not found") })
  public ResponseEntity<InputStreamResource> getApplicationIllustration(
                                                                        HttpServletRequest request,
                                                                        @Parameter(description = "Application id", required = true)
                                                                        @PathVariable("applicationId")
                                                                        long applicationId,
                                                                        @Parameter(description = "The token of the illustration URL, which authorizes a user who may not see the application, anonymous included")
                                                                        @RequestParam(name = "r", required = false)
                                                                        String token,
                                                                        @Parameter(description = "Dimensions of the illustration as WxH: only 192x192 is accepted, any other WxH is refused with a 400. Without it, the illustration is served as stored")
                                                                        @RequestParam(name = "sizes", required = false)
                                                                        String dimensions,
                                                                        @Parameter(description = "Last modified parameter", required = false)
                                                                        @RequestParam(name = "v", required = false)
                                                                        Optional<Long> lastModified) {
    Application application = appCenterService.getApplication(applicationId);
    if (application == null) {
      return privateRefusal(HttpStatus.NOT_FOUND);
    } else {
      if (StringUtils.isBlank(request.getRemoteUser())) {
        if (!appCenterService.isIllustrationTokenValid(applicationId, token, lastModified.orElse(0l))) {
          LOG.warn("An anonymous user attempts to access avatar of user {} without a valid access token", applicationId);
          return privateRefusal(HttpStatus.NOT_FOUND);
        }
      } else if (!appCenterService.canEdit(request.getRemoteUser())
                 && !appCenterService.canAccess(application, request.getRemoteUser())
                 && !appCenterService.isIllustrationTokenValid(applicationId, token, lastModified.orElse(0l))) {

        return privateRefusal(HttpStatus.UNAUTHORIZED);
      }
    }
    try {
      String mimeType = fileService.getFileInfo(application.getImageFileId()).getMimetype();
      InputStream stream = appCenterService.getApplicationImageInputStream(applicationId, dimensions);
      if (stream == null) {
        return privateRefusal(HttpStatus.NOT_FOUND);
      }
      Long lastUpdated = appCenterService.getApplicationImageLastUpdated(applicationId);
      BodyBuilder builder = ResponseEntity.ok();
      if (lastModified.isPresent()) {
        builder.lastModified(lastUpdated)
               .eTag(String.valueOf(Objects.hash(lastUpdated)))
               .cacheControl(getIllustrationCacheControl(application));
      } else {
        builder.cacheControl(CacheControl.noStore());
      }
      return builder.contentType(MediaType.valueOf(mimeType))
                    .body(new InputStreamResource(stream));
    } catch (ApplicationNotFoundException e) {
      return privateRefusal(HttpStatus.NOT_FOUND);
    } catch (IllegalArgumentException e) {
      return privateRefusal(HttpStatus.BAD_REQUEST);
    }
  }

  /**
   * A shared cache may store the illustration only of an application open to
   * guests ({@code canAccess} with no user): any other illustration is kept by
   * the browser of the user it was served to.
   */
  private CacheControl getIllustrationCacheControl(Application application) {
    CacheControl cacheControl = CacheControl.maxAge(Duration.ofDays(365));
    return appCenterService.canAccess(application, null) ? cacheControl.cachePublic() : cacheControl.cachePrivate();
  }

}
