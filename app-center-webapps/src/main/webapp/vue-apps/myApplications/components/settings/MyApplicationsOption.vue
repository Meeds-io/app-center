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

<!-- A line of the display options: a label with its switch, or with the control given in the slot -->
<template>
  <div class="d-flex align-center justify-space-between mt-2">
    <div class="text-start me-2">
      <div class="v-label text-color">
        {{ label }}
      </div>
      <div v-if="hint" class="text-subtitle">
        {{ hint }}
      </div>
    </div>
    <div v-if="$slots.default" class="flex-shrink-0">
      <slot></slot>
    </div>
    <v-switch
      v-else-if="value !== null"
      ref="switch"
      :input-value="value"
      :disabled="disabled"
      :aria-label="label"
      color="primary"
      class="pa-0 my-auto flex-shrink-0"
      hide-details
      @change="$emit('input', !!$event)" />
  </div>
</template>

<script>
export default {
  props: {
    label: {
      type: String,
      default: null,
    },
    hint: {
      type: String,
      default: null,
    },
    // The switch's state, null for none
    value: {
      type: Boolean,
      default: null,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  watch: {
    // The browser restores the native state once the click is over, which a screen reader announces
    value() {
      window.setTimeout(() => {
        const input = this.$refs.switch?.$el.querySelector('input');
        if (input) {
          input.checked = !!this.value;
        }
      });
    },
  },
};
</script>
