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

<!-- Whether the names of the apps show, and where -->
<template>
  <div>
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
import {isCards, isCircle, isNameBelow} from '../../myApplicationsDisplay.js';

export default {
  props: {
    display: {
      type: Object,
      default: null,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    cards() {
      return isCards(this.display);
    },
    circle() {
      return isCircle(this.display);
    },
    nameBelow() {
      return isNameBelow(this.display);
    },
  },
};
</script>
