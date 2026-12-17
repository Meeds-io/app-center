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

<!-- An item of the Cards template whose name is below it -->
<template>
  <div class="d-flex flex-column align-center full-width">
    <div
      :class="[focused && 'border-color-black', elevated && 'elevation-2']"
      :style="shapeStyle"
      class="my-application-item-shape position-relative d-flex align-center border-box-sizing flex-shrink-0">
      <my-application-item-content
        :application="application"
        :display-settings="shapeSettings"
        :preview="preview" />
      <div
        v-if="shineStyle"
        :style="shineStyle"
        class="position-absolute"></div>
    </div>
    <v-tooltip
      v-if="displaySettings.showName"
      bottom>
      <template #activator="{ on }">
        <span
          :class="bordered ? 'mt-4' : 'mt-2'"
          class="text-truncate text-color max-width-fit"
          v-on="on">
          {{ application.title }}
        </span>
      </template>
      <span>{{ application.title }}</span>
    </v-tooltip>
  </div>
</template>
<script>
import {getHoverStyle, getItemSize, getItemStyle, getShineStyle, isAnimated, isBordered} from '../../myApplicationsDisplay.js';

export default {
  props: {
    application: {
      type: Object,
      default: null
    },
    displaySettings: {
      type: Object,
      default: null
    },
    preview: {
      type: Boolean,
      default: false
    },
    hover: {
      type: Boolean,
      default: false
    },
    focused: {
      type: Boolean,
      default: false
    },
  },
  computed: {
    // Drawn as a shadow, which an elevation would replace
    bordered() {
      return isBordered(this.displaySettings);
    },
    elevated() {
      return this.hover && !this.bordered && !isAnimated(this.displaySettings);
    },
    shapeSettings() {
      return {...this.displaySettings, showName: false};
    },
    shineStyle() {
      return getShineStyle(this.displaySettings, this.hover || this.focused);
    },
    shapeStyle() {
      const size = `${getItemSize(this.displaySettings)}px`;
      return {
        ...getItemStyle(this.displaySettings, this.application),
        ...getHoverStyle(this.displaySettings, this.hover || this.focused),
        width: size,
        height: size,
      };
    },
  },
};
</script>
