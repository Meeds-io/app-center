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

<!-- The look of the Cards template's items -->
<template>
  <div>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.group.item') }}
    </div>
    <div class="d-flex align-center justify-space-between mt-2">
      <label :for="`stylePreset${_uid}`" class="v-label text-color">
        {{ $t('myApplications.stylePreset.label') }}
      </label>
      <select
        :id="`stylePreset${_uid}`"
        :value="display.stylePreset"
        :disabled="disabled"
        class="width-auto ignore-vuetify-classes my-0"
        @change="$emit('select-preset', $event.target.value)">
        <option
          v-for="preset in presets"
          :key="preset"
          :value="preset">
          {{ $t(`myApplications.stylePreset.${preset}`) }}
        </option>
      </select>
    </div>
    <my-applications-radius-input
      :key="`radius-${version}`"
      :value="display.radius"
      :disabled="disabled"
      class="mt-2"
      @input="$emit('update', 'radius', $event)" />
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.group.icon') }}
    </div>
    <my-applications-option-switch
      :label="$t('myApplications.showIcons.label')"
      :value="display.showIcon"
      :disabled="disabled"
      @input="$emit('update', 'showIcon', $event)" />
    <div
      v-if="display.showIcon"
      class="d-flex align-center justify-space-between mt-2">
      <div class="v-label text-color">
        {{ $t('myApplications.iconSize.label') }}
      </div>
      <!-- number-input reads its value only when created: renewed when the settings are replaced -->
      <number-input
        :key="`iconSize-${version}`"
        :value="display.iconSize"
        :min="minIconSize"
        :max="maxIconSize"
        :step="1"
        editable
        @input="$emit('update', 'iconSize', $event)" />
    </div>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.color.label') }}
    </div>
    <my-applications-option-switch
      :label="$t('myApplications.appColors.label')"
      :value="display.appColors"
      :disabled="disabled"
      @input="$emit('update', 'appColors', $event)" />
    <div class="d-flex align-center justify-space-between mt-2">
      <div class="v-label text-color">
        {{ display.appColors ? $t('myApplications.fallbackColor.label') : $t('myApplications.color.label') }}
      </div>
      <div>
        <color-picker
          :value="display.color"
          :placeholder="colorPlaceholder"
          :disabled="disabled"
          swatch-size="28px"
          resettable
          @input="$emit('update', 'color', $event)" />
      </div>
    </div>
    <div class="text-color font-weight-bold mt-4">
      {{ $t('myApplications.group.namesAndBadge') }}
    </div>
    <my-applications-option-switch
      :label="$t('myApplications.showName.label')"
      :value="display.showName"
      :disabled="disabled"
      @input="$emit('update', 'showName', $event)" />
    <div class="d-flex align-center justify-space-between mt-2">
      <label :for="`namePosition${_uid}`" class="v-label text-color">
        {{ $t('myApplications.namePosition.label') }}
      </label>
      <select
        :id="`namePosition${_uid}`"
        :value="nameBelow ? 'BELOW' : 'INSIDE'"
        :disabled="disabled || !display.showName"
        class="width-auto ignore-vuetify-classes my-0"
        @change="$emit('update', 'namePosition', $event.target.value)">
        <option :disabled="circle" value="INSIDE">{{ $t('myApplications.namePosition.INSIDE') }}</option>
        <option value="BELOW">{{ $t('myApplications.namePosition.BELOW') }}</option>
      </select>
    </div>
    <div class="d-flex align-center justify-space-between mt-2">
      <label :for="`badgeAnchor${_uid}`" class="v-label text-color">
        {{ $t('myApplications.badgeAnchor.label') }}
      </label>
      <select
        :id="`badgeAnchor${_uid}`"
        :value="display.badgeAnchor"
        :disabled="disabled"
        class="width-auto ignore-vuetify-classes my-0"
        @change="$emit('update', 'badgeAnchor', $event.target.value)">
        <option value="ITEM">{{ $t('myApplications.badgeAnchor.ITEM') }}</option>
        <option value="ICON">{{ $t('myApplications.badgeAnchor.ICON') }}</option>
      </select>
    </div>
  </div>
</template>

<script>
import {MAX_ICON_SIZE, MIN_ICON_SIZE, PRESETS, getSkinPrimaryColor, isCircle, isNameBelow} from '../../myApplicationsDisplay.js';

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
  }),
  computed: {
    circle() {
      return isCircle(this.display);
    },
    nameBelow() {
      return isNameBelow(this.display);
    },
    // The color the items take while none is set
    colorPlaceholder() {
      return this.display.appColors || this.display.stylePreset === 'BUBBLES' ? this.primaryColor : null;
    },
  },
  created() {
    this.primaryColor = getSkinPrimaryColor();
  },
};
</script>
