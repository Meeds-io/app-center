/*
  * This file is part of the Meeds project (https://meeds.io/).
  *
  * Copyright (C) 2025 Meeds Association contact@meeds.io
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
  */
import MyApplicationsApp from './components/MyApplicationsApp.vue';
import MyApplicationsList from './components/view/MyApplicationsList.vue';
import MyApplicationsTemplateList from './components/view/MyApplicationsTemplateList.vue';
import MyApplicationsToolbar from './components/view/MyApplicationsToolbar.vue';
import MyApplicationsHideButton from './components/view/MyApplicationsHideButton.vue';
import MyApplicationsAllowHideSwitch from './components/settings/MyApplicationsAllowHideSwitch.vue';
import MyApplicationsSeeMore from './components/view/MyApplicationsSeeMore.vue';
import MyApplicationsCog from './components/view/MyApplicationsCog.vue';
import MyApplicationItem from './components/view/MyApplicationItem.vue';
import MyApplicationItemContent from './components/view/MyApplicationItemContent.vue';
import MyApplicationItemFace from './components/view/MyApplicationItemFace.vue';
import MyApplicationItemShape from './components/view/MyApplicationItemShape.vue';
import MyApplicationsSettingsDrawer from './components/settings/MyApplicationsSettingsDrawer.vue';
import MyApplicationsListingStep from './components/settings/MyApplicationsListingStep.vue';
import MyApplicationsDisplayStep from './components/settings/MyApplicationsDisplayStep.vue';
import MyApplicationsDisplayOptions from './components/settings/MyApplicationsDisplayOptions.vue';
import MyApplicationsCardsOptions from './components/settings/MyApplicationsCardsOptions.vue';
import MyApplicationsItemOptions from './components/settings/MyApplicationsItemOptions.vue';
import MyApplicationsNameOptions from './components/settings/MyApplicationsNameOptions.vue';
import MyApplicationsOption from './components/settings/MyApplicationsOption.vue';
import MyApplicationsRadiusInput from './components/settings/MyApplicationsRadiusInput.vue';
import MyApplicationsApplicationSuggester from './components/settings/MyApplicationsApplicationSuggester.vue';
import MyApplicationsCategoryList from './components/settings/MyApplicationsCategoryList.vue';

import * as myApplicationsService from './myApplicationsService.js';

const components = {
  'my-applications-app': MyApplicationsApp,
  'my-applications-list': MyApplicationsList,
  'my-applications-template-list': MyApplicationsTemplateList,
  'my-applications-toolbar': MyApplicationsToolbar,
  'my-applications-hide-button': MyApplicationsHideButton,
  'my-applications-allow-hide-switch': MyApplicationsAllowHideSwitch,
  'my-applications-see-more': MyApplicationsSeeMore,
  'my-applications-cog': MyApplicationsCog,
  'my-application-item': MyApplicationItem,
  'my-application-item-content': MyApplicationItemContent,
  'my-application-item-face': MyApplicationItemFace,
  'my-application-item-shape': MyApplicationItemShape,
  'my-applications-settings-drawer': MyApplicationsSettingsDrawer,
  'my-applications-listing-step': MyApplicationsListingStep,
  'my-applications-display-step': MyApplicationsDisplayStep,
  'my-applications-display-options': MyApplicationsDisplayOptions,
  'my-applications-cards-options': MyApplicationsCardsOptions,
  'my-applications-item-options': MyApplicationsItemOptions,
  'my-applications-name-options': MyApplicationsNameOptions,
  'my-applications-option': MyApplicationsOption,
  'my-applications-radius-input': MyApplicationsRadiusInput,
  'my-applications-application-suggester': MyApplicationsApplicationSuggester,
  'my-applications-category-list': MyApplicationsCategoryList,
};

for (const key in components) {
  Vue.component(key, components[key]);
}

if (!Vue.prototype.$myApplicationsService) {
  window.Object.defineProperty(Vue.prototype, '$myApplicationsService', {
    value: myApplicationsService,
  });
}

