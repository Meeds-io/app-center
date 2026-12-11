/*
 * This file is part of the Meeds project (https://meeds.io/).
 * Copyright (C) 2020 - 2026 Meeds Association
 * contact@meeds.io
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import AppStandaloneViewer from './components/AppStandaloneViewer.vue';
import AppStandaloneViewerSettings from './components/AppStandaloneViewerSettings.vue';

const components = {
  'app-standalone-viewer': AppStandaloneViewer,
  'app-standalone-viewer-settings': AppStandaloneViewerSettings,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

function loadI18n() {
  const lang = eXo?.env?.portal?.language || 'en';
  const urls = [`/app-center/i18n/locale.addon.appcenter?lang=${lang}`];
  return exoi18n.loadLanguageAsync(lang, urls);
}

/**
 * Mounts the viewer of a window
 *
 * @param {number} applicationId the application the window shows, null when none
 * @param {string} elementId the element of the window the viewer mounts on
 * @param {boolean} addressed true when the page address names the application, the page being the application's own
 * @returns {Promise} resolved once the viewer is mounted
 */
export async function init(applicationId, elementId, addressed) {
  const i18n = await loadI18n();
  Vue.createApp({
    data: {
      applicationId,
      addressed: !!addressed,
    },
    template: '<app-standalone-viewer :application-id="applicationId" :addressed="addressed" />',
    i18n,
    vuetify: Vue.prototype.vuetifyOptions,
  }, `#${elementId}`, 'Standalone Application Viewer');
}

/**
 * Mounts the form choosing the application a window shows, its EDIT mode
 *
 * @param {string} elementId the element of the window the form mounts on
 * @param {number} applicationId the application the window stores, null when none
 * @param {string} pageReference the page holding the window
 * @param {string} storageId the storage id of the window
 * @returns {Promise} resolved once the form is mounted
 */
export async function initSettings(elementId, applicationId, pageReference, storageId) {
  const i18n = await loadI18n();
  Vue.createApp({
    data: {
      applicationId,
      pageReference,
      storageId,
    },
    template: '<app-standalone-viewer-settings :application-id="applicationId" :page-reference="pageReference" :storage-id="storageId" />',
    i18n,
    vuetify: Vue.prototype.vuetifyOptions,
  }, `#${elementId}`, 'Standalone Application Viewer Settings');
}
