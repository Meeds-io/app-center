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

<!-- The layout's Rounded corners choice without its on/off switch, which social's styling inputs always show -->
<template>
  <div
    :aria-label="$t('myApplications.radius.label')"
    role="group">
    <my-applications-option
      :label="$t('myApplications.radius.label')"
      :hint="$t('myApplications.radius.hint', {0: defaultValue})" />
    <v-radio-group
      :value="different"
      :disabled="disabled"
      class="mt-2 pa-0"
      hide-details
      mandatory
      @change="setDifferent">
      <div class="d-flex align-center justify-space-between">
        <v-radio :value="false" class="ma-0">
          <template #label>
            <span class="text-body">{{ $t('myApplications.radius.same') }}</span>
          </template>
        </v-radio>
        <number-input
          v-if="!different"
          :value="corners[0]"
          :label="$t('myApplications.radius.label')"
          :minus-title="$t('myApplications.decrease', {0: $t('myApplications.radius.label')})"
          :plus-title="$t('myApplications.increase', {0: $t('myApplications.radius.label')})"
          :max="maxRadius"
          :step="1"
          editable
          @input="setAll" />
      </div>
      <v-radio :value="true" class="ma-0 mt-2">
        <template #label>
          <span class="text-body">{{ $t('myApplications.radius.different') }}</span>
        </template>
      </v-radio>
    </v-radio-group>
    <template v-if="different">
      <div
        v-for="(corner, index) in cornerNames"
        :key="corner"
        class="d-flex align-center justify-space-between ps-8">
        <span class="text-body">{{ $t(`myApplications.radius.${corner}`) }}</span>
        <number-input
          :value="corners[index]"
          :label="$t(`myApplications.radius.${corner}`)"
          :minus-title="$t('myApplications.decrease', {0: $t(`myApplications.radius.${corner}`)})"
          :plus-title="$t('myApplications.increase', {0: $t(`myApplications.radius.${corner}`)})"
          :max="maxRadius"
          :step="1"
          editable
          @input="setCorner(index, $event)" />
      </div>
    </template>
  </div>
</template>

<script>
import {MAX_RADIUS, getCorners} from '../../myApplicationsDisplay.js';
import {syncRadios} from '../../syncRadios.js';

export default {
  props: {
    // One radius, or the four corners joined by '-', top left first then clockwise
    value: {
      type: String,
      default: '4',
    },
    // The corners of the style preset, named in the hint
    defaultValue: {
      type: String,
      default: '8',
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    maxRadius: MAX_RADIUS,
    cornerNames: ['topLeft', 'topRight', 'bottomRight', 'bottomLeft'],
  }),
  computed: {
    different() {
      return this.value.includes('-');
    },
    corners() {
      return getCorners(this.value);
    },
  },
  methods: {
    setDifferent(different) {
      this.$emit('input', different ? this.corners.join('-') : String(this.corners[0]));
      syncRadios(this.$el);
    },
    setAll(radius) {
      if (this.isValid(radius)) {
        this.$emit('input', String(radius));
      }
    },
    setCorner(index, radius) {
      if (this.isValid(radius)) {
        this.$emit('input', this.corners.map((corner, i) => (i === index ? radius : corner)).join('-'));
      }
    },
    // number-input emits what is typed, a decimal or no number included
    isValid(radius) {
      return Number.isInteger(radius) && radius >= 0 && radius <= MAX_RADIUS;
    },
  },
};
</script>
