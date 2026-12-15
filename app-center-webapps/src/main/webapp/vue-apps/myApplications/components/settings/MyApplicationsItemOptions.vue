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

<!-- The look of the apps, in the template the drawer selects -->
<template>
  <div>
    <template v-if="!column">
      <div class="text-color font-weight-bold mt-4">
        {{ $t('myApplications.group.item') }}
      </div>
      <my-applications-option
        v-if="!cards"
        :label="$t('myApplications.outlined.label')"
        :hint="$t('myApplications.outlined.hint')"
        :value="display.outlined"
        :disabled="disabled"
        @input="$emit('update', 'outlined', $event)" />
      <template v-else>
        <my-applications-option :label="$t('myApplications.stylePreset.label')">
          <select
            :value="display.stylePreset"
            :disabled="disabled"
            :aria-label="$t('myApplications.stylePreset.label')"
            class="width-auto ignore-vuetify-classes my-0"
            @change="$emit('select-preset', $event.target.value)">
            <option
              v-for="preset in presets"
              :key="preset"
              :value="preset">
              {{ $t(`myApplications.stylePreset.${preset}`) }}
            </option>
          </select>
        </my-applications-option>
        <my-applications-radius-input
          :key="`radius-${version}`"
          :value="display.radius"
          :default-value="defaultRadius"
          :disabled="disabled"
          @input="$emit('update', 'radius', $event)" />
        <my-applications-option
          :label="$t('myApplications.transparent.label')"
          :hint="$t('myApplications.transparent.hint')"
          :value="display.transparent"
          :disabled="disabled"
          @input="$emit('update', 'transparent', $event)" />
        <my-applications-option
          v-if="!display.transparent"
          :label="$t('myApplications.border.label')"
          :hint="$t('myApplications.border.hint')"
          :value="display.border"
          :disabled="disabled"
          @input="$emit('update', 'border', $event)" />
      </template>
    </template>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.group.icon') }}
    </div>
    <my-applications-option
      :label="$t('myApplications.showIcons.label')"
      :value="display.showIcon"
      :disabled="disabled"
      @input="$emit('update', 'showIcon', $event)" />
    <!-- The size is kept while the icons are hidden -->
    <my-applications-option v-if="display.showIcon" :label="$t('myApplications.iconSize.label')">
      <!-- number-input reads its value only when created: renewed when the settings are replaced -->
      <number-input
        :key="`iconSize-${version}`"
        :value="display.iconSize"
        :min="minIconSize"
        :max="maxIconSize"
        :step="1"
        :disabled="disabled"
        editable
        @input="$emit('update', 'iconSize', $event)" />
    </my-applications-option>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.color.label') }}
    </div>
    <my-applications-option
      :label="$t('myApplications.appColors.label')"
      :hint="filledBubbles ? $t('myApplications.appColors.bubblesHint') : $t('myApplications.appColors.hint')"
      :value="display.appColors"
      :disabled="disabled"
      @input="$emit('update', 'appColors', $event)" />
    <my-applications-option v-if="!cards || !display.transparent" :label="colorLabel">
      <color-picker
        :value="display.color"
        :placeholder="colorPlaceholder"
        :disabled="disabled"
        :aria-label="colorLabel"
        swatch-size="28px"
        resettable
        @input="$emit('update', 'color', $event)" />
    </my-applications-option>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.group.names') }}
    </div>
    <my-applications-option
      :label="$t('myApplications.showName.label')"
      :value="display.showName"
      :disabled="disabled"
      @input="$emit('update', 'showName', $event)" />
    <my-applications-option
      v-if="cards"
      :label="$t('myApplications.namePosition.label')"
      :hint="circle ? $t('myApplications.namePosition.circleHint') : null">
      <select
        :value="nameBelow ? 'BELOW' : 'INSIDE'"
        :disabled="disabled || !display.showName"
        :aria-label="$t('myApplications.namePosition.label')"
        class="width-auto ignore-vuetify-classes my-0"
        @change="$emit('update', 'namePosition', $event.target.value)">
        <option :disabled="circle" value="INSIDE">{{ $t('myApplications.namePosition.INSIDE') }}</option>
        <option value="BELOW">{{ $t('myApplications.namePosition.BELOW') }}</option>
      </select>
    </my-applications-option>
  </div>
</template>

<script>
import {
  MAX_ICON_SIZE,
  MIN_ICON_SIZE,
  PRESETS,
  getPresetRadius,
  getSkinBorderColor,
  getSkinPrimaryColor,
  isCards,
  isCircle,
  isNameBelow,
  isOutlined,
} from '../../myApplicationsDisplay.js';

export default {
  props: {
    display: {
      type: Object,
      default: null,
    },
    // Changes whenever the display settings are replaced rather than edited
    version: {
      type: Number,
      default: 0,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    presets: PRESETS,
    minIconSize: MIN_ICON_SIZE,
    maxIconSize: MAX_ICON_SIZE,
    primaryColor: null,
    skinBorderColor: null,
  }),
  computed: {
    cards() {
      return isCards(this.display);
    },
    column() {
      return this.display.template === 'COLUMN';
    },
    filledBubbles() {
      return this.cards && this.display.stylePreset === 'BUBBLES' && !this.display.transparent;
    },
    defaultRadius() {
      return getPresetRadius(this.display.stylePreset);
    },
    circle() {
      return isCircle(this.display);
    },
    nameBelow() {
      return isNameBelow(this.display);
    },
    colorLabel() {
      return this.filledBubbles && this.display.appColors ? this.$t('myApplications.fallbackColor.label') : this.$t('myApplications.color.label');
    },
    // The color the items take while none is set: the theme's for the bubbles, the skin's border when outlined, none otherwise
    colorPlaceholder() {
      if (this.filledBubbles) {
        return this.primaryColor;
      }
      return isOutlined(this.display) ? this.skinBorderColor : null;
    },
  },
  created() {
    this.primaryColor = getSkinPrimaryColor();
    this.skinBorderColor = getSkinBorderColor();
  },
};
</script>
