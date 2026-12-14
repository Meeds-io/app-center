<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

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
    <div class="appStandaloneViewerSettings">
      <v-label :for="inputId">
        <!-- text-title, the application's title text, as a drawer's header label;
             on this span: v-label, a functional component, drops a class put on it -->
        <span class="text-title">{{ $t('appCenter.viewer.settings.application') }}</span>
      </v-label>
      <v-autocomplete
        :id="inputId"
        ref="applicationField"
        v-model="selectedId"
        :items="items"
        :filter="filterApplication"
        :loading="loading"
        :disabled="saving"
        :placeholder="$t('appCenter.viewer.settings.placeholder')"
        :no-data-text="$t('appCenter.viewer.settings.noData')"
        :hint="$t('appCenter.viewer.settings.hint')"
        item-value="id"
        item-text="title"
        class="appStandaloneViewerSettingsApplication pa-0 mt-2"
        persistent-hint
        outlined
        dense>
        <template #selection="{ item, disabled }">
          <v-chip
            :disabled="disabled"
            class="appStandaloneViewerSettingsSelection">
            <v-img
              v-if="item.imageUrl"
              :src="item.imageUrl"
              max-height="18"
              max-width="18"
              class="me-2"
              contain />
            <v-icon
              v-else-if="item.icon"
              class="me-2"
              size="18">
              {{ item.icon }}
            </v-icon>
            {{ item.title }}
            <!-- a named button: the chip's own close icon has no accessible name;
                 its mouse events stay here, so the list does not open on removal -->
            <v-btn
              v-if="!disabled"
              :aria-label="$t('appCenter.viewer.settings.remove')"
              :title="$t('appCenter.viewer.settings.remove')"
              class="ms-1 me-n2"
              icon
              x-small
              @mousedown.native.stop
              @mouseup.native.stop
              @click.stop.prevent="removeSelection">
              <v-icon size="16">$delete</v-icon>
            </v-btn>
          </v-chip>
        </template>
        <template #item="{ item }">
          <v-list-item-avatar
            size="24"
            class="me-3"
            tile>
            <v-img
              v-if="item.imageUrl"
              :src="item.imageUrl"
              contain />
            <v-icon
              v-else-if="item.icon"
              size="18">
              {{ item.icon }}
            </v-icon>
          </v-list-item-avatar>
          <v-list-item-content>
            <v-list-item-title>{{ item.title }}</v-list-item-title>
          </v-list-item-content>
        </template>
      </v-autocomplete>
      <div class="d-flex mt-4">
        <v-btn
          :loading="saving"
          :disabled="loading"
          class="appStandaloneViewerSettingsSave btn btn-primary ms-auto"
          elevation="0"
          @click="save">
          {{ $t('appCenter.viewer.settings.save') }}
        </v-btn>
      </div>
    </div>
  </v-app>
</template>
<script>
// The application types a viewer window displays: a link opens a page of its own
const DISPLAYED_TYPES = ['DRAWER', 'PORTLET'];

export default {
  props: {
    applicationId: {
      type: Number,
      default: null,
    },
    pageReference: {
      type: String,
      default: null,
    },
    storageId: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    applications: [],
    selectedId: null,
    storedId: null,
    loading: false,
    saving: false,
  }),
  computed: {
    inputId() {
      return `appStandaloneViewerSettingsApplication${this.storageId || ''}`;
    },
    items() {
      if (this.loading || !this.storedId || this.applications.some(application => application.id === this.storedId)) {
        return this.applications;
      }
      // the stored application stays visible, not selectable, when the editor's list does not hold it
      return [{
        id: this.storedId,
        title: this.$t('appCenter.viewer.settings.unavailableApplication', {0: this.storedId}),
        disabled: true,
      }, ...this.applications];
    },
  },
  created() {
    this.storedId = this.applicationId || null;
    this.selectedId = this.storedId;
    this.loadApplications();
  },
  methods: {
    async loadApplications() {
      this.loading = true;
      try {
        const data = await this.$applicationService.getApplications(false, true);
        // the applications a viewer can show to everyone who may open them: detachable, not personal
        this.applications = (data?.applications || [])
          .filter(application => application.allowDetach
            && !application.personal
            && DISPLAYED_TYPES.includes(application.type)
            // the Search drawer shows its search as the address and the title of the page: it keeps a page of its own
            && !(application.type === 'DRAWER' && application.url === 'search'));
      } catch (e) {
        this.applications = [];
        this.alert(this.$t('appCenter.viewer.settings.loadError'), 'error');
      } finally {
        this.loading = false;
      }
    },
    removeSelection() {
      this.selectedId = null;
      // the button goes with its chip: the focus goes back to the field
      this.$nextTick(() => this.$refs.applicationField?.focus());
    },
    filterApplication(application, queryText) {
      // a name, or an id, with or without its leading #
      const query = `${queryText || ''}`.trim().toLowerCase().replace(/^#/, '');
      return !query
        || `${application.id}` === query
        || `${application.title || ''}`.toLowerCase().includes(query);
    },
    async save() {
      if (!this.pageReference || !this.storageId) {
        this.alert(this.$t('appCenter.viewer.settings.saveError'), 'error');
        return;
      }
      this.saving = true;
      try {
        await this.$applicationService.saveWindowPreferences(this.pageReference, this.storageId, {
          // an empty value clears the choice: the page address names the application again
          applicationId: this.selectedId ? `${this.selectedId}` : '',
        });
        this.storedId = this.selectedId || null;
        this.alert(this.$t('appCenter.viewer.settings.saved'), 'success');
      } catch (e) {
        this.alert(this.$t('appCenter.viewer.settings.saveError'), 'error');
      } finally {
        this.saving = false;
      }
    },
    alert(alertMessage, alertType) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {
        alertMessage,
        alertType,
      }}));
    },
  },
};
</script>
