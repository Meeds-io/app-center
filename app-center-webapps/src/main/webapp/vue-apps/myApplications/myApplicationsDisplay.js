/*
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
*/

export const TEMPLATES = ['CARDS', 'COLUMN', 'ROW'];

// The settings a template reads but showHeader, which the legacy layout reads too: the server's DISPLAY_SETTINGS
export const DISPLAY_KEYS = ['template', 'showSeeMore', 'listInRow', 'showIcon', 'iconSize', 'showName', 'color', 'style',
  'compact', 'radius', 'appColors', 'namePosition', 'border', 'hoverEffect', 'hAlign', 'vAlign'];

// The room around the icon of a card made before the looks, and the one a name inside adds to a card
const OLDER_ICON_SPACING = 40;
const NAME_HEIGHT = 24;
const NAMED_CARD_WIDTH = 114;

// A Row's tile: the line of its name, and its vertical padding
const NAME_LINE_HEIGHT = 22;
const PILL_SPACING = 16;

const TILE_ALIGNMENTS = {
  START: 'align-start',
  CENTER: 'align-center',
  END: 'align-end',
};

// The display settings the server printed, null for the legacy layout, which has no template
export function getDisplaySettings(settings) {
  return TEMPLATES.includes(settings?.template) ? pickKeys(settings) : null;
}

// The display settings as a look of social's ItemLook.js, null for the legacy layout
export function toLook(display) {
  return display && {...display, layout: display.template, ownColors: display.appColors};
}

export function toDisplaySettings(look) {
  return pickKeys({...look, template: look.layout, appColors: look.ownColors, color: look.color || ''});
}

function pickKeys(settings) {
  return Object.fromEntries(DISPLAY_KEYS.map(key => [key, settings[key]]));
}

export function isSameDisplay(display, otherDisplay) {
  return DISPLAY_KEYS.every(key => display?.[key] === otherDisplay?.[key]);
}

// An uploaded image has no color of its own
export function getAppColor(application) {
  return !application?.imageUrl && application?.color || null;
}

// The size in pixels of a card whose name is below it, or that has none
export function getCardSize(look, itemLook) {
  return look.compact ? itemLook.getItemSize(look) : look.iconSize + OLDER_ICON_SPACING;
}

// The width in pixels of a card with its name, inside or below
export function getCardWidth(look, itemLook) {
  const size = getCardSize(look, itemLook);
  if (!look.showName && (look.compact || itemLook.isNameBelow(look, size))) {
    return size;
  }
  return Math.max(NAMED_CARD_WIDTH, size);
}

// A card has room for a name under its icon, but the ones made before the looks, as high as what they hold
export function getCardMinHeight(look, itemLook) {
  return look.compact ? getCardSize(look, itemLook) + (look.showName ? NAME_HEIGHT : 0) : null;
}

// A card with no edge keeps its counter on its icon
export function isCounterOnEdge(look, application, itemLook) {
  return look?.layout === 'ROW'
    || (look?.layout === 'CARDS' && (itemLook.isBordered(look) || look.style === 'OUTLINE' || itemLook.isFilled(look, getAppColor(application))));
}

// At the top end corner. A Row's tile is a pill: half its height, its icon's or its name's line within its padding
function getEdgeRadius(look, rtl, itemLook) {
  if (look.layout === 'ROW' && look.compact) {
    return (Math.max(look.showIcon ? look.iconSize : 0, NAME_LINE_HEIGHT) + PILL_SPACING) / 2;
  }
  return Math.min(itemLook.getCorners(look.radius)[rtl ? 0 : 1], getCardSize(look, itemLook) / 2);
}

// The top and x spacing of a counter centered on the item's rounded edge, at the top end corner
export function getEdgeCounterSpacing(look, rtl, itemLook) {
  const inset = Math.round(getEdgeRadius(look, rtl, itemLook) * (1 - Math.SQRT1_2));
  return {top: `${inset - 10}px`, x: `${-inset - 10}px`};
}

// Where the settings cog is displayed, whatever 'see more' does: HEADER on the header line, as the legacy layout does
// and any template with its header, TOP over the portlet's top end in a Column without its header line, so that the
// list keeps no line for it, LIST at the end of the apps, in Row and Cards without their header line
export function getCogPlacement(display, showHeader) {
  if (!display || showHeader) {
    return 'HEADER';
  }
  return display.template === 'COLUMN' ? 'TOP' : 'LIST';
}

// Where 'see more' is displayed: on the header line along with the cog, whatever the template, else at the end of the
// apps; null when the display hides it
export function getSeeMorePlacement(display, showHeader) {
  if (display && !display.showSeeMore) {
    return null;
  }
  return getCogPlacement(display, showHeader) === 'HEADER' ? 'HEADER' : 'LIST';
}

// The classes of a template's tile, but its look's. Stretched to the height of its line, a Row or Cards tile places
// its content as Vertical alignment says
export function getTileClass(look) {
  return {
    [`d-flex ${TILE_ALIGNMENTS[look.vAlign] || 'align-center'}`]: look.layout !== 'COLUMN',
    'px-4 py-2': look.layout === 'ROW',
    // A Row made before the looks keeps its corners
    'rounded-pill': look.layout === 'ROW' && look.compact,
    'pa-2': look.layout === 'CARDS',
    'px-2 py-1': look.layout === 'COLUMN',
  };
}
