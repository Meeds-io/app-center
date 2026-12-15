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
    :aria-label="$t('appCenter.adminSetupForm.appColor')"
    class="d-flex flex-wrap align-center text-start"
    role="group">
    <v-btn
      :title="$t('appCenter.adminSetupForm.appColor.none')"
      :aria-label="$t('appCenter.adminSetupForm.appColor.none')"
      :aria-pressed="String(!value)"
      :class="!value && 'border-color-black'"
      class="application-color-none border-color me-2"
      width="30"
      height="30"
      icon
      @click="$emit('input', null)">
      <v-icon size="14" class="icon-default-color">fa-ban</v-icon>
    </v-btn>
    <v-btn
      v-for="color in suggestedColors"
      :key="color"
      :title="color"
      :aria-label="color"
      :aria-pressed="String(isSelected(color))"
      :color="color"
      class="application-color-suggestion me-2"
      width="30"
      height="30"
      min-width="30"
      depressed
      fab
      @click="$emit('input', color)">
      <v-icon
        v-if="isSelected(color)"
        color="white"
        size="14">
        fa-check
      </v-icon>
    </v-btn>
    <color-picker
      :value="value"
      :label="$t('appCenter.adminSetupForm.appColor.custom')"
      class="application-color-custom text-start mt-2"
      swatch-size="30px"
      opaque
      @input="$emit('input', $event)" />
  </div>
</template>
<script>
export default {
  props: {
    // #RRGGBB, null for none
    value: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    // Dark enough for a white symbol to contrast with each at 4.5:1
    suggestedColors: ['#7257FF', '#CE4811', '#D82980', '#278276', '#2376CA', '#9D6B0A', '#D43D3D', '#68768A'],
  }),
  methods: {
    isSelected(color) {
      return this.value?.toUpperCase() === color;
    },
  },
};
</script>
