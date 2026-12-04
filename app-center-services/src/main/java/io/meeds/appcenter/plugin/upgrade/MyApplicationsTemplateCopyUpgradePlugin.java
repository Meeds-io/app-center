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
package io.meeds.appcenter.plugin.upgrade;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.upgrade.UpgradePluginException;
import org.exoplatform.commons.upgrade.UpgradeProductPlugin;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.monitor.jvm.ServerStartupWaiter;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import io.meeds.appcenter.model.ApplicationListCopy;
import io.meeds.appcenter.service.MyApplicationsCopyService;
import io.meeds.appcenter.service.MyApplicationsCopySigner;
import io.meeds.layout.model.PageTemplate;
import io.meeds.layout.model.SectionTemplate;
import io.meeds.layout.service.PageTemplateService;
import io.meeds.layout.service.SectionTemplateService;
import io.meeds.social.util.JsonUtils;

/**
 * Signs, with no creator, the copies of a Shortcuts window that the section
 * templates and the page templates of an existing database hold, so that a
 * template saved before copies were signed keeps carrying the portlet
 * shortcuts and the category links of its Shortcuts windows. A copy already
 * signed, a copy that cannot be read and a template with no such window are
 * left as they are, so that a second run changes nothing. Each template is
 * read again by its id when its turn comes, so that a change committed since
 * the templates were listed is kept, and saved on its own: a template deleted
 * meanwhile is skipped, and a run interrupted midway leaves the templates
 * saved so far converted and converts the others when it runs again. The
 * services are Spring beans resolved when the plugin runs, after the server
 * has finished starting, and the plugin is asynchronous, as the upgrade
 * framework requires of one that waits for that startup. A failure is thrown
 * back to the framework, which records no execution. Only the copies held by
 * the section templates and the page templates that are not system templates
 * are converted: those waiting in the windows of ordinary pages, of the site
 * templates, of the space templates and of the system templates, and the
 * content of imported archives, are not.
 */
public class MyApplicationsTemplateCopyUpgradePlugin extends UpgradeProductPlugin {

  public static final String    PORTLET_NAME   = "AppCenterMyApplicationsPortlet";

  private static final Log      LOG            = ExoLogger.getLogger(MyApplicationsTemplateCopyUpgradePlugin.class);

  private static final String   DESCRIPTION    = "Shortcuts copies of templates upgrade";

  private static final String   CONTENT_ID     = "contentId";

  private static final String   PREFERENCES    = "preferences";

  private static final String   CHILDREN       = "children";

  private static final String   NAME           = "name";

  private static final String   VALUE          = "value";

  public MyApplicationsTemplateCopyUpgradePlugin(InitParams initParams) {
    super(initParams);
  }

  @Override
  public void processUpgrade(String oldVersion, String newVersion) {
    long start = System.currentTimeMillis();
    try {
      awaitServerStartup();
      MyApplicationsCopySigner signer = copySigner();
      int sections = convertSectionTemplates(sectionTemplateService(), signer);
      int pages = convertPageTemplates(pageTemplateService(), signer);
      LOG.info("{}: {} section template(s) and {} page template(s) converted in {} ms",
               DESCRIPTION,
               sections,
               pages,
               System.currentTimeMillis() - start);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new UpgradePluginException(DESCRIPTION + " was interrupted, " + retryMessage(oldVersion), e);
    } catch (Exception e) {
      throw new UpgradePluginException(DESCRIPTION + " did not complete, " + retryMessage(oldVersion), e);
    }
  }

  int convertSectionTemplates(SectionTemplateService sectionTemplateService, MyApplicationsCopySigner signer) {
    int converted = 0;
    for (SectionTemplate listed : sectionTemplateService.getSectionTemplates()) {
      SectionTemplate template = listed.isSystem() ? null : sectionTemplateService.getSectionTemplate(listed.getId());
      String content = template == null ? null : signCopies(template.getContent(), signer);
      if (content != null) {
        template.setContent(content);
        try {
          sectionTemplateService.updateSectionTemplate(template);
          converted++;
        } catch (ObjectNotFoundException e) {
          LOG.debug("{}: section template {} deleted before being converted", DESCRIPTION, template.getId(), e);
        }
      }
    }
    return converted;
  }

  int convertPageTemplates(PageTemplateService pageTemplateService, MyApplicationsCopySigner signer) {
    int converted = 0;
    for (PageTemplate listed : pageTemplateService.getPageTemplates()) {
      PageTemplate template = listed.isSystem() ? null : pageTemplateService.getPageTemplate(listed.getId());
      String content = template == null ? null : signCopies(template.getContent(), signer);
      if (content != null) {
        template.setContent(content);
        try {
          pageTemplateService.updatePageTemplate(template);
          converted++;
        } catch (ObjectNotFoundException e) {
          LOG.debug("{}: page template {} deleted before being converted", DESCRIPTION, template.getId(), e);
        }
      }
    }
    return converted;
  }

  /**
   * @return the content of a template with each unsigned copy of a Shortcuts
   *         window it holds signed with no creator, null when it has none to
   *         sign, or cannot be read
   */
  String signCopies(String content, MyApplicationsCopySigner signer) {
    if (StringUtils.isBlank(content)) {
      return null;
    }
    Map<String, Object> layout;
    try {
      layout = JsonUtils.fromJsonString(content, Map.class);
    } catch (Exception e) { // NOSONAR the parser throws its checked exceptions unchecked
      LOG.debug("{}: a template content cannot be read", DESCRIPTION, e);
      return null;
    }
    return layout != null && signCopies(layout, signer) ? JsonUtils.toJsonString(layout) : null;
  }

  @SuppressWarnings("unchecked")
  private boolean signCopies(Map<String, Object> node, MyApplicationsCopySigner signer) {
    boolean changed = false;
    if (node.get(PREFERENCES) instanceof List<?> preferences
        && node.get(CONTENT_ID) instanceof String contentId
        && StringUtils.endsWith(contentId, "/" + PORTLET_NAME)) {
      for (Object preference : preferences) {
        if (preference instanceof Map<?, ?> map
            && StringUtils.equals(MyApplicationsCopyService.DATA_INIT_PREFERENCE, (String) map.get(NAME))
            && map.get(VALUE) instanceof String payload) {
          String signed = sign(payload, signer);
          if (signed != null) {
            ((Map<String, Object>) map).put(VALUE, signed);
            changed = true;
          }
        }
      }
    }
    if (node.get(CHILDREN) instanceof List<?> children) {
      for (Object child : children) {
        if (child instanceof Map<?, ?> childNode && signCopies((Map<String, Object>) childNode, signer)) {
          changed = true;
        }
      }
    }
    return changed;
  }

  private String sign(String payload, MyApplicationsCopySigner signer) {
    if (StringUtils.isBlank(payload)) {
      return null;
    }
    ApplicationListCopy copy;
    try {
      copy = JsonUtils.fromJsonString(payload, ApplicationListCopy.class);
    } catch (Exception e) { // NOSONAR the parser throws its checked exceptions unchecked
      LOG.debug("{}: an unreadable copy is left as it is", DESCRIPTION, e);
      return null;
    }
    if (copy == null || StringUtils.isNotBlank(copy.getSignature())) {
      return null;
    }
    signer.sign(copy, null);
    return StringUtils.isBlank(copy.getSignature()) ? null : JsonUtils.toJsonString(copy);
  }

  private String retryMessage(String oldVersion) {
    return "it will be attempted again at a startup on a version later than " + oldVersion;
  }

  void awaitServerStartup() throws InterruptedException {
    ServerStartupWaiter.awaitServerStartup(PortalContainer.getInstance(), DESCRIPTION);
  }

  SectionTemplateService sectionTemplateService() {
    return Objects.requireNonNull(ExoContainerContext.getService(SectionTemplateService.class));
  }

  PageTemplateService pageTemplateService() {
    return Objects.requireNonNull(ExoContainerContext.getService(PageTemplateService.class));
  }

  MyApplicationsCopySigner copySigner() {
    return Objects.requireNonNull(ExoContainerContext.getService(MyApplicationsCopySigner.class));
  }

}
