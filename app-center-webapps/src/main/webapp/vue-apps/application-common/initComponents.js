/*
 * This file is part of the Meeds project (https://meeds.io/).
 * Copyright (C) 2020 Meeds Association
 * contact@meeds.io
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import AppPortletInstanceDrawer from './components/AppPortletInstanceDrawer.vue';
import AppCenterStuckPanels from './components/AppCenterStuckPanels.vue';
import AppPlacementMenu from './components/AppPlacementMenu.vue';
import AppBadge from './components/AppBadge.vue';
import AppItem from './components/AppItem.vue';
import AppShortcut from './components/AppShortcut.vue';
import ApplicationFormDrawer from '../application-setup/components/drawer/ApplicationFormDrawer.vue';
import ApplicationIcon from '../application-setup/components/view/ApplicationIcon.vue';
import ApplicationImageInput from '../application-setup/components/form/ApplicationImageInput.vue';
import ApplicationColorInput from '../application-setup/components/form/ApplicationColorInput.vue';
import QuickActionSuggester from '../application-setup/components/form/QuickActionSuggester.vue';
import PortletInstanceSuggester from '../application-setup/components/form/PortletInstanceSuggester.vue';

const components = {
  'app-center-item': AppItem,
  'app-center-badge': AppBadge,
  'app-center-shortcut': AppShortcut,
  'app-center-portlet-instance-drawer': AppPortletInstanceDrawer,
  'app-center-stuck-panels': AppCenterStuckPanels,
  'app-center-placement-menu': AppPlacementMenu,
  'app-center-form-drawer': ApplicationFormDrawer,
  'app-center-icon': ApplicationIcon,
  'app-center-image-input': ApplicationImageInput,
  'app-center-color-input': ApplicationColorInput,
  'quick-action-suggester': QuickActionSuggester,
  'portlet-instance-suggester': PortletInstanceSuggester,
};

for (const key in components) {
  Vue.component(key, components[key]);
}
