/*
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
 * 
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
// Keyed by endpoint: the administration list (/all, disabled applications
// included) and the user list are two different payloads and must never share
// a cache slot
const applicationsCache = {};

/**
 * Drops the cached lists, so the next read reflects a catalog change. Called by
 * every mutation below: the refresh events the portlets already listen to would
 * otherwise make them re-read the pre-mutation promise and show nothing new
 * until a full page reload.
 *
 * @returns {void}
 */
export function clearApplicationsCache() {
  Object.keys(applicationsCache).forEach(key => delete applicationsCache[key]);
}

export function getApplications(includeDisabled, useCache) {
  if (!useCache) {
    return fetchApplications(includeDisabled);
  }
  const cacheKey = includeDisabled ? 'all' : 'user';
  if (!applicationsCache[cacheKey]) {
    applicationsCache[cacheKey] = fetchApplications(includeDisabled)
      .catch(error => {
        // A rejection must not stay cached, else every later caller replays it
        // for the whole session instead of retrying
        delete applicationsCache[cacheKey];
        throw error;
      });
  }
  return applicationsCache[cacheKey];
}

function fetchApplications(includeDisabled) {
  return fetch(includeDisabled ? '/app-center/rest/applications/all' : '/app-center/rest/applications', {
    method: 'GET',
    credentials: 'include',
  })
    .then(resp => {
      if (resp?.ok) {
        return resp.json();
      } else {
        throw new Error('Error when getting applications');
      }
    });
}

export function deleteApplication(id) {
  return fetch(`/app-center/rest/applications/${id}`,{
    method: 'DELETE',
    credentials: 'include',
  })
    .then(resp => {
      if (!resp?.ok) {
        throw new Error('Error when deleting application by id');
      }
      clearApplicationsCache();
    });
}

export function createApplication(application) {
  return fetch('/app-center/rest/applications', {
    headers: {
      'Content-Type': 'application/json'
    },
    method: 'POST',
    credentials: 'include',
    body: JSON.stringify(application)
  })
    .then(resp => {
      if (resp?.ok) {
        clearApplicationsCache();
        return resp.json();
      } else {
        throw new Error('Error when creating application');
      }
    });
}

export function updateApplication(application) {
  return fetch('/app-center/rest/applications', {
    headers: {
      'Content-Type': 'application/json'
    },
    method: 'PUT',
    credentials: 'include',
    body: JSON.stringify(application)
  })
    .then(resp => {
      if (!resp?.ok) {
        throw new Error('Error when updating application');
      }
      clearApplicationsCache();
    });
}

export function getAppCenterSettings() {
  return fetch('/app-center/rest/applications/settings', {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    }
    throw new Error('Error when getting app-center settings');
  });
}

export function saveAppCenterSettings(settings) {
  return fetch('/app-center/rest/applications/settings', {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(settings),
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error when saving app-center settings');
    }
  });
}

export function createPersonalApp(application) {
  return fetch('/app-center/rest/applications/personal', {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(application),
  }).then(resp => {
    if (resp?.ok) {
      clearApplicationsCache();
      return resp.json();
    }
    throw new Error('Error when creating personal application');
  });
}

export function updatePersonalApp(application) {
  return fetch(`/app-center/rest/applications/personal/${application.id}`, {
    method: 'PUT',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(application),
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error when updating personal application');
    }
    clearApplicationsCache();
  });
}

export function deletePersonalApp(id) {
  return fetch(`/app-center/rest/applications/personal/${id}`, {
    method: 'DELETE',
    credentials: 'include',
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error when deleting personal application');
    }
    clearApplicationsCache();
  });
}

export function createContextApplication(settingName, application) {
  return fetch(`/app-center/rest/applications/contextual?${new URLSearchParams({settingName})}`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(application),
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    }
    return throwRefusal(resp, 'Error when creating application');
  });
}

export function updateContextApplication(settingName, application) {
  return fetch(`/app-center/rest/applications/contextual/${application.id}?${new URLSearchParams({settingName})}`, {
    method: 'PUT',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(application),
  }).then(resp => {
    if (resp?.ok) {
      return resp.json();
    }
    return throwRefusal(resp, 'Error when updating application');
  });
}

export function deleteContextApplication(settingName, id) {
  return fetch(`/app-center/rest/applications/contextual/${id}?${new URLSearchParams({settingName})}`, {
    method: 'DELETE',
    credentials: 'include',
  }).then(resp => {
    if (!resp?.ok) {
      return throwRefusal(resp, 'Error when deleting application');
    }
  });
}

// Stores preferences of a page's window through layout's preferences
// endpoint, which refuses a user who cannot edit the page: each entry of
// preferences, a name and its value, replaces that preference, an empty or
// null value clearing it; the window's other preferences are kept
export function saveWindowPreferences(pageReference, storageId, preferences) {
  const params = new URLSearchParams({
    pageRef: pageReference,
    applicationId: storageId,
    keepExisting: true,
  });
  return fetch(`/layout/rest/pages/application/preferences?${params}`, {
    method: 'PATCH',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      preferences: Object.entries(preferences || {}).map(([name, value]) => ({
        name,
        value: `${value ?? ''}`,
      })),
    }),
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error(`preferences not stored: ${resp?.status}`);
    }
  });
}

// A 4xx refusal carries its cause in the body's message, a label code for
// the refusals of a Shortcuts portlet's application; the error keeps the status
function throwRefusal(resp, defaultMessage) {
  return resp.json()
    .then(error => error?.message || defaultMessage)
    .catch(() => defaultMessage)
    .then(message => {
      const error = new Error(message);
      error.status = resp.status;
      throw error;
    });
}
