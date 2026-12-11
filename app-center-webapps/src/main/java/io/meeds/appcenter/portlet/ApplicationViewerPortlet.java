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
package io.meeds.appcenter.portlet;

import java.io.IOException;

import javax.portlet.GenericPortlet;
import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.util.Util;

/**
 * The Application Viewer: its view shows the application its window stores,
 * else the one its page address names, which the view reads in the browser
 * since a page saved from the layout editor renders its applications through a
 * request that carries none of its address parameters. Its EDIT mode is the
 * form choosing the stored application. No window preference is copied into
 * the request: the views read only the values set here.
 */
public class ApplicationViewerPortlet extends GenericPortlet {

  /** The window preference naming the application */
  public static final String  APPLICATION_ID                 = "applicationId";

  /** The id of the application the window stores, a number, or null */
  public static final String  VIEWER_APPLICATION_ID          = "viewerApplicationId";

  /** The id of the element the application mounts on, unique per window */
  public static final String  VIEWER_ELEMENT_ID              = "viewerElementId";

  /** The reference of the page the edited window belongs to */
  public static final String  VIEWER_PAGE_REFERENCE          = "viewerPageReference";

  /** The storage id of the edited window */
  public static final String  VIEWER_STORAGE_ID              = "viewerStorageId";

  private static final String VIEW_DISPATCHED_PATH_PARAMETER = "portlet-view-dispatched-file-path";

  private static final String EDIT_DISPATCHED_PATH_PARAMETER = "portlet-edit-dispatched-file-path";

  private String              viewDispatchedPath;

  private String              editDispatchedPath;

  /**
   * Reads an application id
   *
   * @param value a stored value
   * @return the id when the value is a positive number, else null: the only
   *         value the views print into their scripts
   */
  public static Long toApplicationId(String value) {
    if (!StringUtils.isNumeric(value)) {
      return null;
    }
    try {
      long applicationId = Long.parseLong(value);
      return applicationId > 0 ? applicationId : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * @param prefix the letters the id starts with
   * @param windowId the window id of the rendered portlet
   * @return an element id unique per window, which a selector accepts
   */
  public static String getElementId(String prefix, String windowId) {
    return prefix + (windowId == null ? "" : windowId.replaceAll("[^A-Za-z0-9_-]", ""));
  }

  @Override
  public void init(PortletConfig config) throws PortletException {
    super.init(config);
    viewDispatchedPath = getMandatoryParameter(config, VIEW_DISPATCHED_PATH_PARAMETER);
    editDispatchedPath = getMandatoryParameter(config, EDIT_DISPATCHED_PATH_PARAMETER);
  }

  @Override
  protected void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    request.setAttribute(VIEWER_APPLICATION_ID, toApplicationId(getStoredValue(request)));
    request.setAttribute(VIEWER_ELEMENT_ID, getElementId("appStandaloneViewer", request.getWindowID()));
    getPortletContext().getRequestDispatcher(viewDispatchedPath).include(request, response);
  }

  @Override
  protected void doEdit(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    // The form writes through the layout page preferences endpoint, which
    // refuses whoever may not edit the page: nothing is written here
    PortalRequestContext requestContext = Util.getPortalRequestContext();
    Page page = requestContext == null ? null : requestContext.getPage();
    UIPortlet uiPortlet = UIPortlet.getCurrentUIPortlet();
    request.setAttribute(VIEWER_APPLICATION_ID, toApplicationId(getStoredValue(request)));
    request.setAttribute(VIEWER_ELEMENT_ID, getElementId("appStandaloneViewerSettings", request.getWindowID()));
    request.setAttribute(VIEWER_PAGE_REFERENCE, page == null ? null : page.getPageKey().format());
    request.setAttribute(VIEWER_STORAGE_ID, uiPortlet == null ? null : uiPortlet.getStorageId());
    getPortletContext().getRequestDispatcher(editDispatchedPath).include(request, response);
  }

  private static String getMandatoryParameter(PortletConfig config, String name) {
    String value = config.getInitParameter(name);
    if (StringUtils.isBlank(value)) {
      throw new IllegalStateException("Portlet init parameter '" + name + "' is mandatory");
    }
    return value;
  }

  private String getStoredValue(RenderRequest request) {
    PortletPreferences preferences = request.getPreferences();
    return preferences == null ? null : preferences.getValue(APPLICATION_ID, null);
  }

}
