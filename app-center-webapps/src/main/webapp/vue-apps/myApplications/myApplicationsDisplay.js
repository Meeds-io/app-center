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

// The server's HOVER_EFFECTS
export const HOVER_EFFECTS = ['LIFT', 'POP', 'SHINE'];

// The server's MIN_ICON_SIZE and MAX_ICON_SIZE
export const MIN_ICON_SIZE = 12;
export const MAX_ICON_SIZE = 60;

const MAX_CARD_ICON_SIZE = 40;

// The settings a template reads but showHeader, which the legacy layout reads too, in the order they are compared
export const DISPLAY_KEYS = ['template', 'showSeeMore', 'listInRow', 'showIcon', 'iconSize', 'showName', 'color', 'outlined',
  'compact', 'radius', 'appColors', 'namePosition', 'transparent', 'border', 'hoverAnimation', 'hoverEffect',
  'hAlign', 'vAlign'];

// The server's MAX_RADIUS
export const MAX_RADIUS = 120;

// The server's NEW_LIST_RADIUS
const NEW_LIST_RADIUS = '8';

// The skin's border color, which an outlined tile takes while it has no color of its own
const BORDER_COLOR_VARIABLE = '--allPagesBorderColor';

// The hexadecimal shapes the color picker parses
const PICKER_HEX_COLOR = /^#([0-9a-f]{3,4}|[0-9a-f]{6}|[0-9a-f]{8})$/i;

// What a setting not stored takes: an empty color is none, 4 the corners a tile had before they could be set.
// Mirrored by MyApplicationsSettingsService.TEMPLATE_DEFAULTS, whose test reads this block: keep one "key: value," per line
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
    compact: false,
    radius: '4',
    appColors: false,
    namePosition: 'INSIDE',
    transparent: false,
    border: false,
    hoverAnimation: false,
    hoverEffect: 'LIFT',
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
    compact: false,
    radius: '4',
    appColors: false,
    namePosition: 'INSIDE',
    transparent: false,
    border: false,
    hoverAnimation: false,
    hoverEffect: 'LIFT',
    hAlign: 'CENTER',
    vAlign: 'CENTER',
  },
  COLUMN: {
    showHeader: true,
    showSeeMore: true,
    listInRow: true,
    showIcon: true,
    iconSize: 32,
    showName: true,
    color: '',
    outlined: false,
    compact: false,
    radius: '4',
    appColors: false,
    namePosition: 'INSIDE',
    transparent: false,
    border: false,
    hoverAnimation: false,
    hoverEffect: 'LIFT',
    hAlign: 'START',
    vAlign: 'CENTER',
  },
};

// What picking the Cards sets. Mirrored by MyApplicationsSettingsService.CARDS_LOOK. Compact cards follow their icon's
// size, unlike the ones of a list made before
const CARDS_LOOK = {
  compact: true,
  radius: NEW_LIST_RADIUS,
  iconSize: 26,
  appColors: true,
  namePosition: 'BELOW',
  transparent: false,
  border: true,
  hoverAnimation: true,
};

// What picking a Row sets besides its defaults. Mirrored by MyApplicationsSettingsService.ROW_LOOK
const ROW_LOOK = {
  hoverAnimation: true,
};

// The room around the icon of a card, and the one its name adds to it
const CARD_ICON_SPACING = 38;
const LARGE_CARD_ICON_SPACING = 40;
const NAME_HEIGHT = 24;

// A Row's tile: the line of its name, and its vertical padding and borders
const NAME_LINE_HEIGHT = 22;
const PILL_SPACING = 18;

// Translucent white, dimmer on a dark page: the skin sets the color scheme
const ITEM_BORDER = '0 0 0 8px light-dark(rgba(255, 255, 255, 0.8), rgba(255, 255, 255, 0.12))';

const WHITE = '#FFFFFF';
const BLACK = '#000000';
const MIN_ICON_CONTRAST = 3;

// The skin's @primaryColorDefault
const DEFAULT_PRIMARY_COLOR = '#3F8487';

// Read once: a theme change reloads the page
let skinPrimaryColor = null;
const skinIconColors = new WeakMap();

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

// What picking a template sets. The Cards keep the list's color, unless fully transparent
export function getTemplateDisplaySettings(template, color) {
  const display = getDisplaySettings({template});
  if (template === 'CARDS') {
    return {...display, ...CARDS_LOOK, color: getSolidColor(color) ? color : display.color};
  }
  return template === 'ROW' ? {...display, ...ROW_LOOK} : display;
}

export function isCards(display) {
  return display?.template === 'CARDS';
}

// The corners, top left first then clockwise
export function getCorners(radius) {
  const corners = String(radius).split('-').map(Number);
  return corners.length === 4 ? corners : Array(4).fill(corners[0]);
}

export function getMaxIconSize(display) {
  return isCompact(display) ? MAX_CARD_ICON_SIZE : MAX_ICON_SIZE;
}

export function getIconSize(display) {
  return Math.min(display.iconSize, getMaxIconSize(display));
}

export function getItemSize(display) {
  return getIconSize(display) + (display.compact ? CARD_ICON_SPACING : LARGE_CARD_ICON_SPACING);
}

// A compact card has room for a name under its icon
export function getItemMinHeight(display) {
  return isCompact(display) && !isNameBelow(display) ? getItemSize(display) + (display.showName ? NAME_HEIGHT : 0) : null;
}

export function isCircle(display) {
  return isCards(display) && Math.min(...getCorners(display.radius)) * 2 >= getItemSize(display);
}

// A circle has no room for a name
export function isNameBelow(display) {
  return isCards(display) && (display.namePosition === 'BELOW' || isCircle(display));
}

export function isBordered(display) {
  return isCards(display) && !!display.border && !display.transparent;
}

export function isAnimated(display) {
  return !!display?.hoverAnimation && display.template !== 'COLUMN';
}

// The style of an animated item, raised or at rest. The shadow fits in the item's margin and the list's padding.
// It is a filter: a box shadow would replace a card's border
export function getHoverStyle(display, raised) {
  if (!isAnimated(display)) {
    return null;
  }
  const still = isMotionReduced();
  if (display.hoverEffect === 'POP' || display.hoverEffect === 'SHINE') {
    return display.hoverEffect === 'POP' && !still
      ? {transition: 'transform 0.35s cubic-bezier(0.34, 1.56, 0.64, 1)', ...raised && {transform: 'scale(1.07)'}}
      : null;
  }
  return {
    transition: still ? 'none' : 'transform 0.28s cubic-bezier(0.25, 0.8, 0.5, 1), filter 0.28s cubic-bezier(0.25, 0.8, 0.5, 1)',
    ...raised && isCards(display) && {filter: 'drop-shadow(0 3px 3px rgba(0, 0, 0, 0.2)) drop-shadow(0 5px 6px rgba(0, 0, 0, 0.14))'},
    ...raised && !still && {transform: 'translateY(-3px)'},
  };
}

// The light that passes once over a raised item with the Shine effect, null with another
export function getShineStyle(display, raised) {
  if (!isAnimated(display) || display.hoverEffect !== 'SHINE' || isMotionReduced()) {
    return null;
  }
  return {
    inset: 0,
    borderRadius: 'inherit',
    pointerEvents: 'none',
    background: 'linear-gradient(110deg, transparent 35%, rgba(255, 255, 255, 0.55) 50%, transparent 65%) no-repeat',
    backgroundSize: '250% 100%',
    backgroundPosition: raised ? '-50% 0' : '150% 0',
    transition: raised ? 'background-position 0.7s ease-out' : 'none',
  };
}

// The room an animated item needs in its list, which clips what goes over its edges. A popped pill widens more than its margin
export function getHoverRoom(display) {
  if (!isAnimated(display)) {
    return '';
  }
  return display.hoverEffect === 'POP' && !isCards(display) ? 'py-1 px-2' : 'py-1';
}

function isMotionReduced() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

// A card with neither fill nor border shows no edge: its counter stays on the icon
export function isCounterOnEdge(display, application) {
  return display?.template === 'ROW' || isBordered(display) || (isCards(display) && isFilledTile(display, application));
}

// At the top end corner. A Row's tile is a pill: half its height, its icon's or its name's line within its padding
function getEdgeRadius(display, rtl) {
  if (display.template === 'ROW') {
    return (Math.max(display.showIcon ? getIconSize(display) : 0, NAME_LINE_HEIGHT) + PILL_SPACING) / 2;
  }
  return Math.min(getCorners(display.radius)[rtl ? 0 : 1], getItemSize(display) / 2);
}

// The top and x spacing of a counter centered on the item's rounded edge, at the top end corner. The item's 1px border
// is out of the box the counter is placed in
export function getEdgeCounterSpacing(display, rtl) {
  const inset = Math.round(getEdgeRadius(display, rtl) * (1 - Math.SQRT1_2)) - 1;
  return {top: `${inset - 10}px`, x: `${-inset - 10}px`};
}

// The color an item is filled with, empty for none. A card or a Row's tile takes its app's own when asked for, else the
// list's, a card else taking the skin's primary color
export function getItemColor(display, application) {
  if (isFilledCards(display)) {
    return getAppColor(display, application) || display.color || getSkinPrimaryColor();
  } else if (isAppFilledRow(display)) {
    return getAppColor(display, application) || display.color || '';
  }
  return !isCards(display) && !isOutlined(display) && display?.color || '';
}

// The color an icon takes from an app's: solid, so that a transparent fill never hides it, null when fully transparent
function getSolidColor(color) {
  return parseColor(color)?.[3] ? color.substring(0, 7) : null;
}

// The color of an app's symbol, null where the page's own stays
export function getSymbolColor(display, application, skinIconColor) {
  const fill = getItemColor(display, application);
  if (fill && display.template !== 'COLUMN') {
    return getReadableIconColor(fill, skinIconColor);
  }
  const appColor = display?.appColors ? getSolidColor(getAppColor(display, application)) : null;
  const readableColor = getReadableColor(fill);
  return appColor && readableColor && !isShown(appColor, fill) ? readableColor : appColor;
}

// A light fill keeps the skin's icon color while it shows enough
function getReadableIconColor(fill, skinIconColor) {
  const readableColor = getReadableColor(fill);
  return readableColor === BLACK && isShown(skinIconColor, fill) ? skinIconColor : readableColor;
}

// The color of a name written over the fill of a card or a pill, null elsewhere: the page's text color stays
export function getNameColor(display, application) {
  return display?.template === 'COLUMN' ? null : getReadableColor(getItemColor(display, application));
}

function isShown(iconColor, fill) {
  return getContrast(getLuminance(iconColor), getLuminance(fill)) >= MIN_ICON_CONTRAST;
}

// A Row not outlined fills its tiles with the apps' colors when asked for
export function isAppFilledRow(display) {
  return display?.template === 'ROW' && !display.outlined && !!display.appColors;
}

function isCompact(display) {
  return isCards(display) && !!display.compact;
}

// A list that keeps its cards as they were made fills them when a color is asked for only
export function isFilledCards(display) {
  return isCards(display) && !display.transparent && !!(display.compact || display.appColors || display.color);
}

// An uploaded image has no color of its own
function getAppColor(display, application) {
  return display.appColors && !application?.imageUrl && application?.color || null;
}

// White or black, whichever contrasts more with the fill. Null over no fill, or one that lets more than half of the page
// through
function getReadableColor(fill) {
  const rgba = parseColor(fill);
  if (!rgba || rgba[3] < 0.5) {
    return null;
  }
  const luminance = getLuminance(fill);
  return getContrast(getLuminance(WHITE), luminance) >= getContrast(getLuminance(BLACK), luminance) ? WHITE : BLACK;
}

function getContrast(luminance, otherLuminance) {
  return (Math.max(luminance, otherLuminance) + 0.05) / (Math.min(luminance, otherLuminance) + 0.05);
}

// The WCAG relative luminance of a color, laid over white when translucent
function getLuminance(color) {
  const rgba = parseColor(color);
  return rgba.slice(0, 3)
    .map(channel => (channel * rgba[3] + 255 * (1 - rgba[3])) / 255)
    .map(channel => (channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4)))
    .reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0);
}

// The style of an item of the Cards template
export function getItemStyle(display, application) {
  const color = getItemColor(display, application);
  const gradient = color && display.appColors;
  return {
    // The room of the focus border, so that focusing an item moves nothing. The fill goes under it
    border: 'thin solid transparent',
    backgroundColor: !gradient && color || 'transparent',
    backgroundImage: gradient ? getGradient(color) : 'none',
    backgroundOrigin: 'border-box',
    borderRadius: getCorners(display.radius).map(corner => `${corner}px`).join(' '),
    ...(isBordered(display) && {boxShadow: ITEM_BORDER}),
  };
}

// The channels of a #RRGGBB or #RRGGBBAA color, null for another
function parseColor(color) {
  const channels = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})?$/i.exec(color || '');
  return channels && [1, 2, 3].map(index => parseInt(channels[index], 16)).concat(channels[4] ? parseInt(channels[4], 16) / 255 : 1);
}

// Shaded away from the symbol's color only: the symbol contrasts with every part at least as much as with the color itself.
// Flat when mostly transparent, the symbol keeping the page's color, light or dark
function getGradient(color) {
  const rgba = parseColor(color);
  const readableColor = getReadableColor(color);
  const from = readableColor === BLACK ? mixColor(rgba, 255, 0.2) : color;
  const to = readableColor === WHITE ? mixColor(rgba, 0, 0.2) : color;
  return `linear-gradient(135deg, ${from}, ${to})`;
}

function mixColor(rgba, channel, ratio) {
  return `rgba(${rgba.slice(0, 3).map(value => Math.round(value + (channel - value) * ratio)).join(', ')}, ${rgba[3]})`;
}

// color-picker offers no transparency from a #RRGGBB color
export function withAlpha(color) {
  return /^#[0-9a-f]{6}$/i.test(color || '') ? `${color}FF` : color;
}

// The skin's primary color as #RRGGBB, whatever the shape the stylesheet gives it in
export function getSkinPrimaryColor() {
  skinPrimaryColor = skinPrimaryColor || readColor(probe => probe.style.color = `var(--allPagesPrimaryColor, ${DEFAULT_PRIMARY_COLOR})`);
  return skinPrimaryColor;
}

// The color of the skin's icon-default-color class where the application is: its page and its own style may set it
export function getSkinIconColor(appElement) {
  const container = appElement?.parentElement || document.body;
  if (!skinIconColors.has(container)) {
    skinIconColors.set(container, readColor(probe => probe.className = 'icon-default-color', container));
  }
  return skinIconColors.get(container);
}

function readColor(setColor, container = document.body) {
  const probe = document.createElement('span');
  setColor(probe);
  container.appendChild(probe);
  const channels = window.getComputedStyle(probe).color.match(/^rgba?\((\d+), (\d+), (\d+)/);
  probe.remove();
  return channels
    ? `#${channels.slice(1, 4).map(channel => Number(channel).toString(16).padStart(2, '0')).join('').toUpperCase()}`
    : DEFAULT_PRIMARY_COLOR;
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
    return {border: 'thin solid transparent', backgroundColor: getItemColor(displaySettings, application) || 'transparent'};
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

// A tile filled with a color, a fully transparent one being none
export function isFilledTile(displaySettings, application) {
  return !!displaySettings && !isOutlined(displaySettings) && !!parseColor(getItemColor(displaySettings, application))?.[3];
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
