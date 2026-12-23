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
package io.meeds.appcenter.model;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What a copy of a Shortcuts portlet window carries in its data.init
 * preference: the source window's header title and the applications it
 * created, by value, so that the copy owns its own once it is first rendered.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationListCopy {

  /** Header title labels, by language tag. */
  private Map<String, String>   headerTitles;

  private List<ApplicationCopy> applications;

  /**
   * The user who made the copy, whose rights the first render applies, null
   * when the copy carries none. Signed again for each user who copies a copy
   * not rendered yet: read only once {@link #signature} verifies.
   */
  private String                creator;

  /**
   * The signature of the creator, and of the type, portlet instance and
   * categories of each application, null when the copy is not signed.
   */
  private String                signature;

  /**
   * Whether the source window let each user hide it, which the copy takes
   * at its first render. Not signed: an editor of the copy may change it.
   */
  private Boolean               hideAllowed;

  public ApplicationListCopy(Map<String, String> headerTitles, List<ApplicationCopy> applications) {
    this.headerTitles = headerTitles;
    this.applications = applications;
  }

}
