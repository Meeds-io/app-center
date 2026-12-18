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

<!-- A card whose name is below it, which plays the hover effect while the whole item is hovered or focused -->
<template>
  <div class="d-flex flex-column align-center full-width">
    <div
      :class="[shape.classes, hoverClass, raised && 'elevation-2']"
      :style="{...shape.style, width: `${size}px`, height: `${size}px`}"
      class="my-application-item-shape position-relative d-flex align-center border-box-sizing flex-shrink-0">
      <my-application-item-content
        :application="application"
        :look="shapeLook"
        :preview="preview" />
    </div>
    <v-tooltip
      v-if="look.showName"
      bottom>
      <template #activator="{ on }">
        <span
          ref="name"
          :class="[bordered && !look.mobile ? 'mt-4' : 'mt-2', nameOpen || look.mobile ? 'text-truncate-2' : 'text-truncate', look.mobile && 'caption']"
          class="text-color max-width-fit"
          v-on="on">
          {{ application.title }}
        </span>
      </template>
      <span>{{ application.title }}</span>
    </v-tooltip>
  </div>
</template>
<script>
import {getAppColor, getCardSize} from '../../myApplicationsDisplay.js';

export default {
  props: {
    application: {
      type: Object,
      default: null
    },
    look: {
      type: Object,
      default: null
    },
    preview: {
      type: Boolean,
      default: false
    },
    raised: {
      type: Boolean,
      default: false
    },
  },
  data: () => ({
    // A name that does not fit on one line opens on two while its app is hovered or focused
    nameOpen: false,
  }),
  computed: {
    size() {
      return getCardSize(this.look, this.$itemLook);
    },
    bordered() {
      return this.$itemLook.isBordered(this.look);
    },
    shape() {
      return this.$itemLook.getShape(this.look, getAppColor(this.application));
    },
    hoverClass() {
      return this.$itemLook.getHoverClass(this.look);
    },
    shapeLook() {
      return {...this.look, showName: false};
    },
  },
  methods: {
    // Measured on one line, so that a name that fits keeps it
    open() {
      const name = this.$refs.name;
      this.nameOpen = !!name && name.scrollWidth > name.clientWidth;
    },
    close() {
      this.nameOpen = false;
    },
  },
};
</script>
