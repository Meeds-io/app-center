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
  <div>
    <my-applications-option
      :label="$t('myApplications.showSeeMore.label')"
      :value="display.showSeeMore"
      :disabled="disabled"
      @input="update('showSeeMore', $event)" />
    <my-applications-allow-hide-switch
      :value="allowHide"
      :disabled="disabled"
      @input="$emit('update:allow-hide', $event)" />
    <!-- A row is one line, a column one app per line -->
    <my-applications-option
      v-if="cards"
      :label="$t('myApplications.listInRow.label')"
      :value="display.listInRow"
      :disabled="disabled"
      @input="update('listInRow', $event)" />
    <my-applications-item-options
      :display="display"
      :version="version"
      :disabled="disabled"
      @update="update"
      @select-preset="$emit('select-preset', $event)" />
    <div class="v-label text-color mt-4">
      {{ $t('myApplications.alignment.label') }}
    </div>
    <div class="d-flex">
      <div
        v-for="axis in axes"
        :key="axis.key"
        :aria-label="$t(axis.label)"
        class="col-6 pa-0"
        role="group">
        <v-radio-group
          :value="display[axis.key]"
          :disabled="disabled"
          class="mt-2 pa-0"
          hide-details
          mandatory
          @change="updateAlignment(axis.key, $event)">
          <v-radio
            v-for="alignment in alignments"
            :key="alignment"
            :value="alignment"
            class="ma-0 pa-0">
            <template #label>
              <span class="text-body">{{ $t(axis.alignmentLabels[alignment]) }}</span>
            </template>
          </v-radio>
        </v-radio-group>
      </div>
    </div>
  </div>
</template>

<script>
import {MIN_ICON_SIZE, getMaxIconSize, isCards} from '../../myApplicationsDisplay.js';
import {syncRadios} from '../../syncRadios.js';

export default {
  props: {
    display: {
      type: Object,
      default: null,
    },
    version: {
      type: Number,
      default: 0,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
    allowHide: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    alignments: ['START', 'CENTER', 'END'],
  }),
  computed: {
    cards() {
      return isCards(this.display);
    },
    axes() {
      // The start is the left in a left-to-right page, the right in a right-to-left one
      const start = this.$vuetify.rtl ? 'right' : 'left';
      const end = this.$vuetify.rtl ? 'left' : 'right';
      return [
        {
          key: 'hAlign',
          label: 'myApplications.alignment.horizontal.label',
          alignmentLabels: {
            START: `myApplications.alignment.${start}`,
            CENTER: 'myApplications.alignment.center',
            END: `myApplications.alignment.${end}`,
          },
        },
        {
          key: 'vAlign',
          label: 'myApplications.alignment.vertical.label',
          alignmentLabels: {
            START: 'myApplications.alignment.top',
            CENTER: 'myApplications.alignment.middle',
            END: 'myApplications.alignment.bottom',
          },
        },
      ];
    },
  },
  methods: {
    update(key, value) {
      // number-input has no disabled state, and emits what is typed, a decimal or no number included
      if (this.disabled
        || (key === 'iconSize' && !(Number.isInteger(value) && value >= MIN_ICON_SIZE && value <= getMaxIconSize(this.display)))) {
        return;
      }
      this.$emit('update:display', {...this.display, [key]: value});
    },
    updateAlignment(key, alignment) {
      this.update(key, alignment);
      syncRadios(this.$el);
    },
  },
};
</script>
