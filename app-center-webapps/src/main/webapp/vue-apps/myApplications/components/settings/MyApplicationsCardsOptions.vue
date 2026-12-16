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

<!-- The look of an app in the Cards template -->
<template>
  <div>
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
  </div>
</template>

<script>
import {PRESETS, getPresetRadius} from '../../myApplicationsDisplay.js';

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
  }),
  computed: {
    defaultRadius() {
      return getPresetRadius(this.display.stylePreset);
    },
  },
};
</script>
