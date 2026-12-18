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
      :width="look ? null : width"
      :max-width="look ? lookMaxWidth : maxWidth"
      :min-width="cards ? cardWidth : null"
      :min-height="minHeight"
      :height="look ? null : height"
      :max-height="look ? null : maxHeight"
      :elevation="elevation"
      link
      flat
      @keydown.enter="openApplication"
      @mousedown="onMouseDown"
      @focusin="onFocusIn"
      @focusout="onFocusOut">
      <app-center-placement-menu
        v-if="!preview"
        ref="placementMenu"
        :application="application" />
      <my-application-item-shape
        v-if="nameBelow"
        ref="shape"
        :application="application"
        :look="look"
        :preview="preview"
        :raised="hover && older" />
      <my-application-item-face
        v-else-if="look"
        ref="face"
        :application="application"
        :look="look"
        :preview="preview"
        :focused="isFocused"
        @lift="lift = $event" />
      <my-application-item-content
        v-else
        :application="application"
        :preview="preview" />
    </v-card>
  </v-hover>
</template>
<script>
import {getAppColor, getCardMinHeight, getCardSize, getCardWidth, getTileClass} from '../../myApplicationsDisplay.js';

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
    // The list's look, null for the legacy tile, left as it is
    look: {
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
    cards() {
      return this.look?.layout === 'CARDS';
    },
    // A column's app spans its line
    lookMaxWidth() {
      if (this.look.layout === 'COLUMN') {
        return null;
      }
      return this.cards ? this.cardWidth : 240;
    },
    cardWidth() {
      return getCardWidth(this.look, this.$itemLook);
    },
    minHeight() {
      return this.cards && !this.nameBelow ? getCardMinHeight(this.look, this.$itemLook) : null;
    },
    // The name is under the item, which alone is drawn and moves
    nameBelow() {
      return this.cards && this.$itemLook.isNameBelow(this.look, getCardSize(this.look, this.$itemLook));
    },
    shape() {
      return this.$itemLook.getShape(this.look, getAppColor(this.application));
    },
    hoverClass() {
      return this.look && this.$itemLook.getHoverClass(this.look);
    },
    // Raised by its shadow alone, as before the looks, until a hover effect is picked
    older() {
      return !!this.look && !this.look.compact && !this.hoverClass && !this.$itemLook.isBordered(this.look);
    },
    // An elevation, 0 included, would replace the light ring of an item, which is a shadow
    elevation() {
      if (this.look && !this.older) {
        return null;
      }
      return this.hover && !this.lift && !this.nameBelow ? 2 : 0;
    },
    cardClass() {
      if (!this.look) {
        return {
          'border-color-black': this.isFocused,
          'transparent': !this.hover,
          'light-grey-background-color': this.hover,
        };
      } else if (this.nameBelow) {
        return 'hover-host transparent d-flex align-start justify-center';
      } else if (this.lift) {
        return 'hover-host transparent';
      }
      // The line of a column is not drawn, its icon is
      return [getTileClass(this.look), this.hoverClass, ...this.look.layout === 'COLUMN' ? ['transparent'] : this.shape.classes];
    },
    cardStyle() {
      if (!this.look || this.nameBelow) {
        return null;
      }
      // While its face is lifted over the page, the tile keeps its size in the line, and shows nothing
      return this.lift
        ? {width: `${this.lift.width}px`, height: `${this.lift.height}px`}
        : this.look.layout !== 'COLUMN' && this.shape.style;
    },
  },
  methods: {
    setHover(hover) {
      if (hover && !this.hover) {
        (this.$refs.face || this.$refs.shape)?.open();
      } else if (!hover) {
        (this.$refs.face || this.$refs.shape)?.close();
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
