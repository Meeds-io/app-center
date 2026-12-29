<!--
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->

<template>
  <div>
    <!-- A window saved before the templates keeps its legacy layout until one is picked -->
    <layout-choice
      :value="display && display.template"
      :layouts="templates"
      :disabled="disabled"
      class="mb-4"
      @input="$emit('select-template', $event)" />
    <!-- In Cards, taller than its list, so that Top, Middle and Bottom show where the list goes -->
    <v-card
      v-if="display"
      :min-height="previewMinHeight"
      :class="isCards && 'd-flex flex-column'"
      class="mb-4 pa-2 border-box-sizing overflow-hidden"
      outlined
      flat>
      <!-- The header line as the portlet draws it: its title, then See more, whatever the template, when it is shown
           and apps are listed -->
      <div
        v-if="showHeader"
        ref="header"
        class="d-flex align-center mb-2">
        <span class="text-header text-truncate">
          {{ headerTitle }}
        </span>
        <my-applications-see-more
          v-if="seeMorePlacement === 'HEADER' && previewApplications.length"
          class="ms-auto ps-2"
          preview />
      </div>
      <my-applications-template-list
        v-if="previewApplications.length"
        ref="list"
        :applications="previewApplications"
        :display="display"
        :show-see-more="seeMorePlacement === 'LIST'"
        :style="previewStyle"
        preview />
      <div v-else class="text-sub-title text-center py-2">
        {{ $t('myApplications.noApps.label') }}
      </div>
    </v-card>
    <item-look-options
      v-if="display"
      :look="look"
      :own-colors-label="$t('myApplications.appColors.label')"
      :own-colors-hint="$t('myApplications.appColors.hint')"
      :version="version"
      column-lift
      :disabled="disabled"
      @update="$emit('update-look', $event)" />
    <setting-group
      :label="$t('itemLook.group.list')"
      collapsible>
      <setting-option
        :label="$t('myApplications.showHeader.label')"
        :value="showHeader"
        :disabled="disabled"
        class="my-applications-show-header"
        @input="$emit('update:show-header', $event)" />
      <translation-text-field
        v-if="showHeader"
        :object-id="settingName"
        :object-type="objectType"
        :field-name="fieldName"
        :field-value="headerTitle"
        :drawer-title="$t('myApplications.header.translation.title')"
        class="mb-4"
        no-expand-icon
        back-icon
        required
        @update:field-value="$emit('update:header-title', $event)"
        @input="$emit('translations-updated', $event)" />
      <setting-option
        v-if="display"
        :label="$t('myApplications.showSeeMore.label')"
        :value="display.showSeeMore"
        :disabled="disabled"
        class="my-applications-see-more-option"
        @input="$emit('update-look', {showSeeMore: $event})" />
      <setting-option
        :label="$t('myApplications.allowHide.label')"
        :value="allowHide"
        :disabled="disabled"
        class="my-applications-allow-hide"
        @input="$emit('update:allow-hide', $event)" />
      <setting-option
        v-if="display && display.template !== 'COLUMN'"
        :label="$t('itemLook.listInRow')"
        :value="display.listInRow"
        :disabled="disabled"
        class="my-applications-list-in-row"
        @input="$emit('update-look', {listInRow: $event})" />
    </setting-group>
  </div>
</template>

<script>
import {TEMPLATES, getSeeMorePlacement, toLook} from '../../myApplicationsDisplay.js';

// The free height kept around the cards of the preview, padding included, whatever the number of their lines
const ALIGNMENT_ROOM = 160;

export default {
  props: {
    showHeader: {
      type: Boolean,
      default: true,
    },
    settingName: {
      type: String,
      default: null,
    },
    objectType: {
      type: String,
      default: null,
    },
    fieldName: {
      type: String,
      default: null,
    },
    headerTitle: {
      type: String,
      default: null,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
    allowHide: {
      type: Boolean,
      default: false,
    },
    // The template and its settings being edited, null while the legacy layout is kept
    display: {
      type: Object,
      default: null,
    },
    previewApplications: {
      type: Array,
      default: () => [],
    },
    // Changes whenever the display settings are replaced rather than edited
    version: {
      type: Number,
      default: 0,
    },
  },
  data: () => ({
    templates: TEMPLATES,
    contentHeight: 0,
  }),
  computed: {
    isCards() {
      return this.display?.template === 'CARDS';
    },
    previewMinHeight() {
      return this.isCards ? this.contentHeight + ALIGNMENT_ROOM : null;
    },
    look() {
      return toLook(this.display);
    },
    seeMorePlacement() {
      return getSeeMorePlacement(this.display, this.showHeader);
    },
    // Three cards fit in the drawer
    previewStyle() {
      return this.display.template === 'CARDS' && {zoom: 0.8};
    },
  },
  mounted() {
    this.observer = new ResizeObserver(() => this.measure());
    this.observe();
  },
  // The header and the list come and go with the settings: their new elements are observed
  updated() {
    this.observe();
  },
  beforeDestroy() {
    this.observer?.disconnect();
  },
  methods: {
    observe() {
      this.observer.disconnect();
      this.contentElements().forEach(element => this.observer.observe(element));
      this.measure();
    },
    // The list is zoomed out: its height is read as drawn
    measure() {
      this.contentHeight = Math.ceil(this.contentElements()
        .reduce((height, element) => height + element.getBoundingClientRect().height, 0));
    },
    // The list fills the card, so its group of apps, which the margins place, is the one measured
    contentElements() {
      return [this.$refs.header, this.$refs.list?.$el?.firstElementChild].filter(element => element instanceof Element);
    },
  },
};
</script>
