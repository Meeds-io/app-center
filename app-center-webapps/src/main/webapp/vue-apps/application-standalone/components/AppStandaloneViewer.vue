<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
-->
<template>
  <v-app class="transparent">
    <div
      v-if="error"
      class="d-flex align-center justify-center pa-10 text-h6">
      {{ $t('appCenter.standalone.notAvailable') }}
    </div>
    <div
      v-else
      ref="content"
      class="appStandaloneViewerContent"></div>
  </v-app>
</template>
<script>
// Each viewer of a page shows its application in a container of its own
let viewerCount = 0;

export default {
  props: {
    // the application the window stores, null when none
    applicationId: {
      type: Number,
      default: null,
    },
  },
  data: () => ({
    error: false,
    displayed: false,
    resolving: false,
    containerId: null,
  }),
  computed: {
    // With none stored, the application the page address names, a detached one. The address is read here: a page saved
    // from the layout editor renders its applications through a request that carries none of its address parameters
    addressedId() {
      const value = !this.applicationId && new URLSearchParams(window.location.search).get('applicationId');
      return /^[0-9]+$/.test(value || '') && Number(value) || null;
    },
    addressed() {
      return !!this.addressedId;
    },
    displayedId() {
      return this.applicationId || this.addressedId;
    },
  },
  created() {
    this.containerId = `appStandaloneViewerPortlet${++viewerCount}`;
    document.addEventListener('extension-QuickAction-Extension-updated', this.display);
    document.addEventListener('extension-QuickAction-PortletExtension-updated', this.display);
    this.$utils.includeExtensions('QuickActionExtension');
    this.display();
  },
  mounted() {
    // an application the page address names is shown with no application frame around it
    if (this.addressed) {
      this.$el.closest?.('.PORTLET-FRAGMENT')?.classList?.add?.('no-layout-style');
    }
  },
  beforeDestroy() {
    document.removeEventListener('extension-QuickAction-Extension-updated', this.display);
    document.removeEventListener('extension-QuickAction-PortletExtension-updated', this.display);
    document.removeEventListener('standalone-app-closed', this.reopenDrawer);
  },
  methods: {
    reopenDrawer(event) {
      // the drawer shown here has no close action: once its application has closed and reset it, it is opened
      // again, after the other 'closed' handlers
      if (event?.detail && event.detail === this.drawerQuickAction?.id) {
        window.setTimeout(() => this.drawerQuickAction.click());
      }
    },
    async display() {
      if (this.displayed || this.resolving) {
        return;
      }
      if (!this.displayedId) {
        this.error = true;
        return;
      }
      this.resolving = true;
      try {
        // An application created from a Shortcuts portlet is read from that portlet's list
        // the Shortcuts list the address names applies only to the application the address names
        const settingName = this.addressed && new URLSearchParams(window.location.search).get('settingName');
        const application = await (settingName
          ? this.$appPlacementService.findListedApplication(settingName, this.displayedId)
          : this.$appPlacementService.findApplicationById(this.displayedId)).catch(() => null);
        if (!application?.allowDetach) {
          this.error = true;
          return;
        }
        if (this.addressed) {
          document.title = application.title || document.title;
          this.$appPlacementService.applyApplicationFavicon(application).catch(() => null);
        }
        if (application.type === 'DRAWER') {
          const quickAction = extensionRegistry.loadExtensions('QuickAction', 'Extension')
            .find(extension => extension.id === application.url);
          if (quickAction?.click) {
            this.displayed = true;
            this.drawerQuickAction = quickAction;
            document.addEventListener('standalone-app-closed', this.reopenDrawer);
            // the drawer the page address names is the whole page, a stored one is shown inside the window: each
            // application of the page keeps its own element, a page holding one drawer of an application
            if (this.addressed) {
              eXo.env.portal.standaloneAppName = application.url;
            } else {
              eXo.env.portal.standaloneAppContainers = {
                ...eXo.env.portal.standaloneAppContainers,
                [application.url]: `#${this.containerId}`,
              };
              const container = document.createElement('div');
              container.id = this.containerId;
              container.classList.add('appStandaloneViewerDrawer', 'position-relative');
              // the drawer's own layer applies inside the window only, under the page's
              container.style.isolation = 'isolate';
              this.$refs.content.replaceChildren(container);
              document.dispatchEvent(new CustomEvent('standalone-app-container-updated', {detail: application.url}));
            }
            await quickAction.click();
          }
        } else if (application.type === 'PORTLET') {
          const portletQuickAction = extensionRegistry.loadExtensions('QuickAction', 'PortletExtension')?.[0];
          if (portletQuickAction?.render) {
            this.displayed = true;
            const container = document.createElement('div');
            container.id = this.containerId;
            container.classList.add('appStandaloneViewerPortlet');
            // the page follows the user's mode, the application it shows keeps its light display when it is meant to
            this.$appPlacementService.applyLightScope(container,
              await this.$appPlacementService.isLightOnlyPortletInstance(application.url));
            this.$refs.content.replaceChildren(container);
            await portletQuickAction.render(application.url, `#${container.id}`);
          }
        } else {
          this.error = true;
        }
      } catch (e) {
        this.error = true;
        throw e;
      } finally {
        this.resolving = false;
      }
    },
  },
};
</script>
