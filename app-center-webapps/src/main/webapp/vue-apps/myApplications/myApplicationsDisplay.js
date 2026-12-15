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

export const TEMPLATES = ['ROW', 'CARDS', 'COLUMN'];

// The server's MIN_ICON_SIZE and MAX_ICON_SIZE
export const MIN_ICON_SIZE = 12;
export const MAX_ICON_SIZE = 60;

// The settings a template reads but showHeader, which the legacy layout reads too, in the order they are compared
export const DISPLAY_KEYS = ['template', 'showSeeMore', 'listInRow', 'showIcon', 'iconSize', 'showName', 'color', 'outlined',
  'stylePreset', 'radius', 'appColors', 'namePosition', 'badgeAnchor', 'hAlign', 'vAlign'];

export const PRESETS = ['BUBBLES', 'TILES'];

// The server's MAX_RADIUS
export const MAX_RADIUS = 120;

// The skin's border color, which an outlined tile takes while it has no color of its own
const BORDER_COLOR_VARIABLE = '--allPagesBorderColor';

// The hexadecimal shapes the color picker parses
const PICKER_HEX_COLOR = /^#([0-9a-f]{3,4}|[0-9a-f]{6}|[0-9a-f]{8})$/i;

// The configuration each template comes with. An empty color is none: a transparent tile, with the skin's border color when outlined.
// Mirrored by MyApplicationsSettingsService.TEMPLATE_DEFAULTS for the layout tools, whose test reads this block: keep one "key: value," per line
const TEMPLATE_DEFAULTS = {
  ROW: {
    showHeader: false,
    showSeeMore: false,
    listInRow: true,
    showIcon: false,
    iconSize: 32,
    showName: true,
    color: '',
    outlined: true,
    stylePreset: 'TILES',
    radius: '8',
    appColors: false,
    namePosition: 'INSIDE',
    badgeAnchor: 'ICON',
    hAlign: 'CENTER',
    vAlign: 'CENTER',
  },
  CARDS: {
    showHeader: false,
    showSeeMore: false,
    listInRow: true,
    showIcon: true,
    iconSize: 45,
    showName: true,
    color: '',
    outlined: false,
    stylePreset: 'TILES',
    radius: '8',
    appColors: false,
    namePosition: 'INSIDE',
    badgeAnchor: 'ICON',
    hAlign: 'CENTER',
    vAlign: 'CENTER',
  },
  COLUMN: {
    showHeader: true,
    showSeeMore: true,
    // Not applicable: a column lists one app per line
    listInRow: true,
    showIcon: true,
    iconSize: 32,
    showName: true,
    color: '',
    outlined: false,
    stylePreset: 'TILES',
    radius: '8',
    appColors: false,
    namePosition: 'INSIDE',
    badgeAnchor: 'ICON',
    hAlign: 'START',
    vAlign: 'CENTER',
  },
};

// The item look a preset of the Cards template sets. A list stored before the presets keeps its counter on the icon
const PRESET_SETTINGS = {
  BUBBLES: {
    radius: '56',
    iconSize: 44,
    appColors: true,
    namePosition: 'BELOW',
    badgeAnchor: 'ITEM',
  },
  TILES: {
    radius: '8',
    iconSize: 45,
    appColors: false,
    namePosition: 'INSIDE',
    badgeAnchor: 'ITEM',
  },
};

// The size a preset gives its items, in pixels: a tile's follows its icon's
const BUBBLE_SIZE = 112;
const TILE_ICON_SPACING = 40;

// The skin's @primaryColorDefault
const DEFAULT_PRIMARY_COLOR = '#3F8487';

// Read once: a theme change reloads the page
let skinPrimaryColor = null;

const TILE_ALIGNMENTS = {
  START: 'align-start',
  CENTER: 'align-center',
  END: 'align-end',
};

// The display settings to render, null for the legacy layout: no template, or one the server
// did not print. A setting the server printed null, unset or invalid, takes the template's default
export function getDisplaySettings(settings) {
  const template = TEMPLATES.includes(settings?.template) ? settings.template : null;
  if (!template) {
    return null;
  }
  return DISPLAY_KEYS.reduce((display, key) => {
    display[key] = settings[key] ?? TEMPLATE_DEFAULTS[template][key];
    return display;
  }, {template});
}

export function getTemplateDisplaySettings(template) {
  const display = getDisplaySettings({template});
  return template === 'CARDS' ? applyPreset(display, 'TILES') : display;
}

export function applyPreset(display, stylePreset) {
  return {...display, ...PRESET_SETTINGS[stylePreset], stylePreset};
}

export function isCards(display) {
  return display?.template === 'CARDS';
}

// The corners, top left first then clockwise
export function getCorners(radius) {
  const corners = String(radius).split('-').map(Number);
  return corners.length === 4 ? corners : Array(4).fill(corners[0]);
}

export function getItemSize(display) {
  return display.stylePreset === 'BUBBLES' ? BUBBLE_SIZE : display.iconSize + TILE_ICON_SPACING;
}

export function isCircle(display) {
  return isCards(display) && Math.min(...getCorners(display.radius)) * 2 >= getItemSize(display);
}

// A circle has no room for a name
export function isNameBelow(display) {
  return isCards(display) && (display.namePosition === 'BELOW' || isCircle(display));
}

export function isCounterOnItem(display) {
  return isCards(display) && display.badgeAnchor === 'ITEM';
}

// The top and x spacing of a counter centered on the item's rounded edge, at the top end corner. The item's 1px border
// is out of the box the counter is placed in
export function getItemCounterSpacing(display, rtl) {
  const corners = getCorners(display.radius);
  const radius = Math.min(rtl ? corners[0] : corners[1], getItemSize(display) / 2);
  const inset = Math.round(radius * (1 - Math.SQRT1_2)) - 1;
  return {top: `${inset - 10}px`, x: `${-inset - 10}px`};
}

// The color an item is filled with, empty for none: its app's own when asked for, else the list's, else the skin's
// primary color, but in a Tiles list with one color for all, which an empty color leaves transparent
export function getItemColor(display, application) {
  if (!isCards(display)) {
    return display?.color || '';
  }
  return display.appColors && application?.color
    || display.color
    || ((display.appColors || display.stylePreset === 'BUBBLES') && getSkinPrimaryColor())
    || '';
}

// White or black, whichever contrasts more with the item's fill, so 4.5:1 at least. Null over no fill, or one that lets
// more than half of the page through, for which the page's own colors stay
export function getSymbolColor(display, application) {
  const rgba = isCards(display) && parseColor(getItemColor(display, application));
  if (!rgba || rgba[3] < 0.5) {
    return null;
  }
  const luminance = rgba.slice(0, 3)
    .map(channel => (channel * rgba[3] + 255 * (1 - rgba[3])) / 255)
    .map(channel => (channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4)))
    .reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0);
  return 1.05 / (luminance + 0.05) >= (luminance + 0.05) / 0.05 ? '#FFFFFF' : '#000000';
}

// The style of an item of the Cards template
export function getItemStyle(display, application) {
  const color = getItemColor(display, application);
  const rgba = display.stylePreset === 'BUBBLES' && parseColor(color);
  return {
    // The room of the focus border, so that focusing an item moves nothing. The fill goes under it
    border: 'thin solid transparent',
    backgroundColor: !rgba && color || 'transparent',
    backgroundImage: rgba ? `linear-gradient(135deg, ${mixColor(rgba, 255, 0.12)}, ${mixColor(rgba, 0, 0.08)})` : 'none',
    backgroundOrigin: 'border-box',
    borderRadius: getCorners(display.radius).map(corner => `${corner}px`).join(' '),
  };
}

// The channels of a #RRGGBB or #RRGGBBAA color, null for another
function parseColor(color) {
  const channels = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})?$/i.exec(color || '');
  return channels && [1, 2, 3].map(index => parseInt(channels[index], 16)).concat(channels[4] ? parseInt(channels[4], 16) / 255 : 1);
}

function mixColor(rgba, channel, ratio) {
  return `rgba(${rgba.slice(0, 3).map(value => Math.round(value + (channel - value) * ratio)).join(', ')}, ${rgba[3]})`;
}

// The skin's primary color as #RRGGBB, whatever the shape the stylesheet gives it in
export function getSkinPrimaryColor() {
  if (!skinPrimaryColor) {
    const probe = document.createElement('span');
    probe.style.color = `var(--allPagesPrimaryColor, ${DEFAULT_PRIMARY_COLOR})`;
    document.body.appendChild(probe);
    const channels = window.getComputedStyle(probe).color.match(/^rgba?\((\d+), (\d+), (\d+)/);
    probe.remove();
    skinPrimaryColor = channels
      ? `#${channels.slice(1, 4).map(channel => Number(channel).toString(16).padStart(2, '0')).join('').toUpperCase()}`
      : DEFAULT_PRIMARY_COLOR;
  }
  return skinPrimaryColor;
}

export function getTemplateShowHeader(template) {
  return TEMPLATE_DEFAULTS[template].showHeader;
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

export function isSameDisplay(display, otherDisplay) {
  return DISPLAY_KEYS.every(key => display?.[key] === otherDisplay?.[key]);
}

// The classes of an app's tile: the legacy one's without display settings
export function getTileClass(displaySettings, hover, focused) {
  if (!displaySettings) {
    return {
      'border-color-black': focused,
      'transparent': !hover,
      'light-grey-background-color': hover,
    };
  }
  return {
    // Stretched to the height of its line, a Row or Cards tile places its content as Vertical alignment says
    [`d-flex ${TILE_ALIGNMENTS[displaySettings.vAlign] || 'align-center'}`]: displaySettings.template !== 'COLUMN',
    'rounded-pill px-4 py-2': displaySettings.template === 'ROW',
    'pa-2': displaySettings.template === 'CARDS',
    'px-2 py-1': displaySettings.template === 'COLUMN',
    'border-color-black': focused,
  };
}

export function getTileStyle(displaySettings, application) {
  if (!displaySettings) {
    return null;
  } else if (isCards(displaySettings)) {
    return getItemStyle(displaySettings, application);
  } else if (isOutlined(displaySettings)) {
    // No fill, and never the transparent class: it makes the border transparent as well
    return {border: `thin solid ${displaySettings.color || `var(${BORDER_COLOR_VARIABLE})`}`, backgroundColor: 'transparent'};
  } else {
    // No border, yet the room of the focus border so that focusing it moves nothing. Without a color, no fill
    // either, set inline: in the settings drawer, a clickable card is white otherwise
    return {border: 'thin solid transparent', backgroundColor: displaySettings.color || 'transparent'};
  }
}

// Offered, and read, in a Row only
export function isOutlined(displaySettings) {
  return displaySettings?.template === 'ROW' && !!displaySettings.outlined;
}

// The skin's border color as the color picker emits a color (#RRGGBBAA, upper case), for the settings to show the
// color an outlined tile takes while it has none. None when the stylesheet gives it in a shape the picker cannot parse
export function getSkinBorderColor() {
  const color = window.getComputedStyle(document.documentElement).getPropertyValue(BORDER_COLOR_VARIABLE).trim();
  if (!PICKER_HEX_COLOR.test(color)) {
    return null;
  }
  let hex = color.substring(1).toUpperCase();
  if (hex.length <= 4) {
    hex = hex.split('').map(digit => digit + digit).join('');
  }
  return `#${hex.padEnd(8, 'F')}`;
}

// The style of a tile whose face is lifted over the page: it keeps its size in the line, and shows nothing
export function getLiftedSlotStyle(size) {
  return {
    width: `${size.width}px`,
    height: `${size.height}px`,
    border: 'thin solid transparent',
    backgroundColor: 'transparent',
  };
}

// A tile filled with its color, whose name keeps the page's text color over it
export function isFilledTile(displaySettings, application) {
  return !!displaySettings && !isOutlined(displaySettings) && !!getItemColor(displaySettings, application);
}

// The style of a tile lifted over the page: what lies under it must not show through, so it is painted on the
// ground of the page's menus, with the tile's own color over it when filled
export function getLiftedTileStyle(displaySettings, application) {
  const color = isFilledTile(displaySettings, application) && getItemColor(displaySettings, application);
  const style = getTileStyle(displaySettings, application);
  const gradient = style.backgroundImage !== 'none' && style.backgroundImage;
  return {
    ...style,
    backgroundColor: 'var(--allPagesBaseBackground, #FFFFFF)',
    backgroundImage: gradient || (color ? `linear-gradient(${color}, ${color})` : 'none'),
  };
}
