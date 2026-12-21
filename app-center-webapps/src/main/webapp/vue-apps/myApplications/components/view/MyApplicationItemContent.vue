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
  <div
    :class="contentClass"
    class="d-flex align-center full-width">
    <app-center-badge
      v-if="badgeShown && !cornerBadge"
      :badge-name="application.badgeName"
      :class="horizontal ? 'align-self-start' : 'mx-auto'"
      :x-spacing="iconBadgeXSpacing"
      top-spacing="-5px" />
    <!-- In a Row, on a filled card, with no icon, or with one too narrow to carry it, the badge lies on the top end
         corner, over its edges: the corner of the tile, or of its lifted face, whichever is drawn -->
    <div
      v-else-if="badgeShown"
      class="position-absolute t-0"
      style="inset-inline-end: 0">
      <app-center-badge
        :badge-name="application.badgeName"
        :x-spacing="cornerBadgeXSpacing"
        :top-spacing="edgeCounterSpacing ? edgeCounterSpacing.top : '-5px'" />
    </div>
    <div
      v-if="iconDisplayed"
      :class="iconTile && iconTile.classes"
      :style="iconBoxStyle"
      class="d-flex align-center justify-center flex-shrink-0">
      <v-img
        v-if="application.imageUrl"
        :src="application.imageUrl"
        :class="iconClass"
        :max-width="iconPixels"
        :max-height="iconPixels"
        referrerpolicy="no-referrer"
        contain />
      <v-icon
        v-else-if="application.icon"
        :size="iconPixels"
        :color="symbolColor"
        class="d-flex align-center justify-center">
        {{ application.icon }}
      </v-icon>
      <v-img
        v-else
        :class="iconClass"
        :max-width="iconPixels"
        :max-height="iconPixels"
        src="/app-center/skin/images/defaultApp.png"
        contain
        referrerpolicy="no-referrer" />
    </div>
    <v-tooltip
      v-if="nameDisplayed"
      bottom>
      <template #activator="{ on, attrs }">
        <span
          ref="name"
          :class="[nameClass, !nameColor && (lifted ? 'dark-grey-color' : 'text-color')]"
          :style="nameColor && {color: nameColor}"
          v-bind="attrs"
          v-on="on">
          {{ application.title }}
        </span>
      </template>
      <span>{{ application.title }}</span>
    </v-tooltip>
  </div>
</template>
<script>
import {getAppColor, getEdgeCounterSpacing, isCounterOnEdge} from '../../myApplicationsDisplay.js';

const LINE_ALIGNMENTS = {
  START: 'justify-start',
  CENTER: 'justify-center',
  END: 'justify-end',
};

export default {
  props: {
    application: {
      type: Object,
      default: null
    },
    // The list's look, null for the legacy tile
    look: {
      type: Object,
      default: null
    },
    preview: {
      type: Boolean,
      default: false
    },
    // The name opens on two lines at most: its app is hovered or focused, it does not fit on one, and, in Row
    // or Cards, the app is wholly in view
    expanded: {
      type: Boolean,
      default: false
    },
    // Drawn over the page as the page's menus are: a name with no fill under it takes their text color
    lifted: {
      type: Boolean,
      default: false
    },
  },
  computed: {
    layout() {
      return this.look?.layout;
    },
    appColor() {
      return getAppColor(this.application);
    },
    // Null where the page's own colors stay
    symbolColor() {
      return this.look && this.$itemLook.getIconColor(this.look, this.appColor, this.$itemLook.getSkinIconColor(this.$root.$el));
    },
    nameColor() {
      return this.look && this.$itemLook.getNameColor(this.look, this.appColor);
    },
    // The preview of Cards shows where the counters go
    badgeShown() {
      return !this.preview || this.layout === 'CARDS';
    },
    edgeCounterSpacing() {
      return this.layout === 'CARDS' || this.layout === 'ROW' ? getEdgeCounterSpacing(this.look, this.$vuetify.rtl, this.$itemLook) : null;
    },
    horizontal() {
      return this.layout === 'ROW' || this.layout === 'COLUMN';
    },
    // A column's app spans its line, and its icon and name are placed in it as Horizontal alignment says
    contentClass() {
      if (this.layout === 'COLUMN') {
        return ['flex-row', LINE_ALIGNMENTS[this.look.hAlign] || 'justify-start'];
      }
      return this.horizontal ? 'flex-row' : 'flex-column justify-center';
    },
    iconDisplayed() {
      return !this.look || this.look.showIcon;
    },
    nameDisplayed() {
      return !this.look || this.look.showName;
    },
    iconPixels() {
      return this.look ? this.look.iconSize : 45;
    },
    // In Column, the style draws a tile behind the icon alone
    iconTile() {
      return this.layout === 'COLUMN' && this.look.style !== 'NONE' ? this.$itemLook.getShape(this.look, this.appColor) : null;
    },
    iconBoxSize() {
      return this.iconTile ? this.$itemLook.getItemSize(this.look) : this.iconPixels;
    },
    // In Row and Column, a glyph narrower than its size, or an image smaller than it, is centered in a box of the
    // icon's size, so that the name never starts before the size plus its 8px margin
    iconBoxStyle() {
      const size = `${this.iconBoxSize}px`;
      return this.horizontal && {minWidth: size, ...this.iconTile && {...this.iconTile.style, width: size, height: size}};
    },
    // Over the icon's top end corner: from the icon's start in Column, where the 20px badge ends before the name, else
    // from the icon's center, over a quarter of a small icon at most
    iconBadgeXSpacing() {
      return `${this.horizontal ? this.iconBoxSize - 12 : Math.floor(this.iconPixels / 2) - Math.min(10, Math.floor(this.iconPixels / 4))}px`;
    },
    // In Column, the badge would hide an icon under 24px
    cornerBadge() {
      return isCounterOnEdge(this.look, this.application, this.$itemLook) || !this.iconDisplayed || (this.layout === 'COLUMN' && this.iconBoxSize < 24);
    },
    // A column's app spans the list, which clips at its end: its badge ends on the tile's end
    cornerBadgeXSpacing() {
      return this.edgeCounterSpacing ? this.edgeCounterSpacing.x : '-19px';
    },
    iconClass() {
      return this.horizontal ? 'flex-grow-0' : 'mx-auto';
    },
    nameClass() {
      if (!this.look) {
        return ['text-truncate-2', this.iconDisplayed && 'mt-2'];
      }
      // One line, and the whole name on two lines at most while the app is hovered or focused
      // On a phone, a card's name is smaller and always on two lines at most
      const lines = this.expanded || this.look.mobile ? 'text-truncate-2' : 'text-truncate';
      if (this.horizontal) {
        // With the badge on the tile's corner, every name of a column ends before the badge's room on its tile's end
        return [lines, this.iconDisplayed && 'ms-2', this.cornerBadge && this.layout === 'COLUMN' && 'me-3'];
      }
      // Centered in a column, a single line is as wide as its text unless bounded by the tile
      return [lines, 'max-width-fit', this.iconDisplayed && 'mt-2', this.look.mobile && 'text-font-small-size'];
    },
  },
  methods: {
    nameTruncated() {
      const name = this.$refs.name;
      return !!name && name.scrollWidth > name.clientWidth;
    },
  },
};
</script>
