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

import javax.portlet.PortletConfig;
import javax.portlet.PortletException;
import javax.portlet.PortletPreferences;
import javax.portlet.RenderRequest;
import javax.portlet.RenderResponse;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.api.portlet.GenericDispatchedViewPortlet;
import org.exoplatform.portal.application.PortalRequestContext;
import org.exoplatform.portal.config.model.Page;
import org.exoplatform.portal.webui.application.UIPortlet;
import org.exoplatform.portal.webui.util.Util;

/**
 * The Application Viewer: shows one application of the Application Center,
 * the one its window stores, else the one its page address names. Its EDIT
 * mode, opened from the layout editor, renders the form that stores it.
 */
public class ApplicationViewerPortlet extends GenericDispatchedViewPortlet {

  /**
   * The window preference, and the page address parameter, naming the
   * application
   */
  public static final String  APPLICATION_ID                 = "applicationId";

  /** The id of the application the view shows, digits only, or null */
  public static final String  VIEWER_APPLICATION_ID          = "viewerApplicationId";

  /**
   * True when the application the view shows is the one its page address
   * names
   */
  public static final String  VIEWER_ADDRESSED               = "viewerAddressed";

  /** The id of the element the application mounts on, unique per window */
  public static final String  VIEWER_ELEMENT_ID              = "viewerElementId";

  /** The reference of the page the edited window belongs to */
  public static final String  VIEWER_PAGE_REFERENCE          = "viewerPageReference";

  /** The storage id of the edited window */
  public static final String  VIEWER_STORAGE_ID              = "viewerStorageId";

  private static final String EDIT_DISPATCHED_PATH_PARAMETER = "portlet-edit-dispatched-file-path";

  private String              editDispatchedPath;

  /**
   * Reads an application id
   *
   * @param value a stored or addressed value
   * @return the id when the value is a positive number, else null: the only
   *         value the views print into their scripts
   */
  public static String toApplicationId(String value) {
    if (!StringUtils.isNumeric(value)) {
      return null;
    }
    try {
      long applicationId = Long.parseLong(value);
      return applicationId > 0 ? String.valueOf(applicationId) : null;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * The application a window shows
   *
   * @param storedValue the window's stored setting
   * @param addressedValue the application id its page address names
   * @return the stored application, else the addressed one, else null
   */
  public static String getApplicationId(String storedValue, String addressedValue) {
    String storedApplicationId = toApplicationId(storedValue);
    return storedApplicationId == null ? toApplicationId(addressedValue) : storedApplicationId;
  }

  /**
   * @param storedValue the window's stored setting
   * @param addressedValue the application id its page address names
   * @return true when the window shows the application its page address
   *         names, which happens only when it stores none
   */
  public static boolean isAddressed(String storedValue, String addressedValue) {
    return toApplicationId(storedValue) == null && toApplicationId(addressedValue) != null;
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
    editDispatchedPath = config.getInitParameter(EDIT_DISPATCHED_PATH_PARAMETER);
    if (StringUtils.isBlank(editDispatchedPath)) {
      throw new IllegalStateException("Portlet init parameter '" + EDIT_DISPATCHED_PATH_PARAMETER + "' is mandatory");
    }
  }

  @Override
  protected void doView(RenderRequest request, RenderResponse response) throws PortletException, IOException {
    String storedValue = getStoredValue(request);
    PortalRequestContext requestContext = Util.getPortalRequestContext();
    String addressedValue = requestContext == null ? null : requestContext.getRequest().getParameter(APPLICATION_ID);
    request.setAttribute(VIEWER_APPLICATION_ID, getApplicationId(storedValue, addressedValue));
    request.setAttribute(VIEWER_ADDRESSED, isAddressed(storedValue, addressedValue));
    request.setAttribute(VIEWER_ELEMENT_ID, getElementId("appStandaloneViewer", request.getWindowID()));
    super.doView(request, response);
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

  private String getStoredValue(RenderRequest request) {
    PortletPreferences preferences = request.getPreferences();
    return preferences == null ? null : preferences.getValue(APPLICATION_ID, null);
  }

}
