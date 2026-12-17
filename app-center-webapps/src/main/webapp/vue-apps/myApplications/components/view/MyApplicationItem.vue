<!--
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2025 Meeds Association contact@meeds.io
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
  <v-hover
    v-if="display"
    :value="hover"
    @input="setHover">
    <v-card
      v-bind="cardBindings"
      v-on="application.type !== 'LINK' && !preview && {
        click: () => openApplication(application.type, application.url),
      }"
      :id="!preview && `App${application.id}`"
      @contextmenu="!preview && $refs.placementMenu?.open?.($event)"
      :title="applicationDescription"
      :class="cardClass"
      :style="cardStyle"
      :width="template ? null : width"
      :max-width="template ? templateMaxWidth : maxWidth"
      :min-width="template === 'CARDS' ? cardWidth : null"
      :min-height="minHeight"
      :height="template ? null : height"
      :max-height="template ? null : maxHeight"
      :elevation="elevation"
      link
      flat
      @keydown.enter="openApplication"
      @mousedown="onMouseDown"
      @focusin="onFocusIn"
      @focusout="onFocusOut">
      <!-- Under the edge a raised tile leaves, so that the pointer over it stays on the tile -->
      <div
        v-if="raised"
        class="position-absolute full-width"
        style="top: 100%; left: 0; height: 4px;"></div>
      <app-center-placement-menu
        v-if="!preview"
        ref="placementMenu"
        :application="application" />
      <my-application-item-shape
        v-if="nameBelow"
        :application="application"
        :display-settings="displaySettings"
        :preview="preview"
        :hover="hover"
        :focused="isFocused" />
      <my-application-item-face
        v-else-if="template"
        ref="face"
        :application="application"
        :display-settings="displaySettings"
        :preview="preview"
        :focused="isFocused"
        @lift="lift = $event" />
      <my-application-item-content
        v-else
        :application="application"
        :preview="preview" />
      <div
        v-if="shineStyle"
        :style="shineStyle"
        class="position-absolute"></div>
    </v-card>
  </v-hover>
</template>
<script>
import {getHoverStyle, getItemMinHeight, getItemSize, getLiftedSlotStyle, getShineStyle, getTileClass, getTileStyle, isAnimated, isBordered, isNameBelow} from '../../myApplicationsDisplay.js';

export default {
  props: {
    application: {
      type: Object,
      default: null
    },
    width: {
      type: String,
      default: null
    },
    maxWidth: {
      type: String,
      default: null
    },
    height: {
      type: String,
      default: null
    },
    maxHeight: {
      type: String,
      default: null
    },
    // The resolved display settings of a template, null for the legacy tile, left as it is
    displaySettings: {
      type: Object,
      default: null
    },
    // Displayed only, as in the settings' preview: opens nothing
    preview: {
      type: Boolean,
      default: false
    },
  },
  data: () => ({
    illustrationBaseUrl: '/app-center/rest/applications/illustration/',
    loading: false,
    hover: false,
    isFocused: false,
    ignoreNextFocus: false,
    // The size the tile keeps in its line while its face is lifted over the page, null otherwise
    lift: null,
  }),
  computed: {
    applicationUrl() {
      return this.application?.computedUrl;
    },
    applicationUrlTarget() {
      return this.application?.target;
    },
    applicationDescription() {
      return this.application?.description;
    },
    display() {
      return this.application.type !== 'DRAWER' || this.$root.quickActions[this.application.url];
    },
    cardBindings() {
      if (this.preview) {
        return {tabindex: -1};
      } else if (this.application.type === 'LINK') {
        return {
          href: this.applicationUrl,
          target: this.applicationUrlTarget,
          rel: 'nofollow noreferrer noopener',
        };
      } else {
        return {loading: this.loading};
      }
    },
    template() {
      return this.displaySettings?.template;
    },
    // A column's app spans its line
    templateMaxWidth() {
      if (this.template === 'COLUMN') {
        return null;
      }
      return this.template === 'CARDS' ? this.cardWidth : 240;
    },
    minHeight() {
      return getItemMinHeight(this.displaySettings);
    },
    // Whether the tile itself rises: not under its lifted face, which a moved tile would misplace
    raised() {
      return (this.hover || this.isFocused) && isAnimated(this.displaySettings) && !this.nameBelow && !this.lift;
    },
    shineStyle() {
      return this.nameBelow ? null : getShineStyle(this.displaySettings, this.raised);
    },
    // The item's border and the animation's shadow are styles, which any elevation, 0 included, would replace
    elevation() {
      if ((isBordered(this.displaySettings) || isAnimated(this.displaySettings)) && !this.nameBelow && !this.lift) {
        return null;
      }
      return this.hover && !this.lift && !this.nameBelow ? 2 : 0;
    },
    // The name is under the item, which alone is filled, rounded and focused
    nameBelow() {
      return isNameBelow(this.displaySettings);
    },
    cardWidth() {
      const size = getItemSize(this.displaySettings);
      if (!this.displaySettings.showName && (this.nameBelow || this.displaySettings.compact)) {
        return size;
      }
      return this.nameBelow ? Math.max(114, size) : 114;
    },
    cardClass() {
      if (this.nameBelow) {
        return 'd-flex align-start justify-center';
      }
      return this.lift ? null : getTileClass(this.displaySettings, this.hover, this.isFocused);
    },
    cardStyle() {
      if (this.nameBelow) {
        // The focus is shown on the item
        return {backgroundColor: 'transparent', outline: 'none'};
      }
      return this.lift
        ? getLiftedSlotStyle(this.lift)
        : {...getTileStyle(this.displaySettings, this.application), ...getHoverStyle(this.displaySettings, this.raised)};
    },
  },
  methods: {
    setHover(hover) {
      if (hover && !this.hover) {
        this.$refs.face?.open();
      } else if (!hover) {
        this.$refs.face?.close();
      }
      this.hover = hover;
    },
    async openApplication(event) {
      if (this.preview) {
        return;
      }
      this.onFocusOut(event);
      const appType = this.application.type;
      const appUrl = this.application.url;
      if (appType !== 'LINK'
          && await this.$appPlacementService.alertWhenStuck(appType, appUrl, this.$t('appCenter.placement.alreadyStuck'))) {
        return;
      }
      if (appType === 'PORTLET') {
        this.appLoading = appUrl;
        try {
          this.$emit('open-portlet', appUrl);
        } finally {
          window.setTimeout(() => this.appLoading = null, 500);
        }
      } else if (appType === 'DRAWER' && this.$root.quickActions[appUrl]) {
        this.loading = true;
        try {
          await this.$root.quickActions[appUrl].click();
        } finally {
          window.setTimeout(() => this.loading = false, 500);
        }
      }
    },
    onFocusOut(event) {
      if (!this.$el.contains(event.relatedTarget)) {
        this.setHover(false);
        this.isFocused = false;
      }
    },
    onFocusIn() {
      if (this.ignoreNextFocus) {
        this.isFocused = false;
        this.ignoreNextFocus = false;
      } else {
        this.isFocused = true;
      }
      this.setHover(true);
    },
    onMouseDown() {
      this.ignoreNextFocus = true;
      setTimeout(() => {
        this.ignoreNextFocus = false;
      }, 100);
    },
  },
};
</script>
