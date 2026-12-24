// Where the app puts everything, in its own px (a 1920 x 1080 frame): its tokens in, places out. As in the app, the only
// numbers here are the frame and the chat's width; every other length is a token.
import { mix } from "../shared/numbers.js";

export const W = 1920;
export const H = 1080;
/** The chat's column at its normal width. */
export const CHAT = 480;

/** The tokens the places are made of, by their names here. */
const TOKENS = {
  page: "xtra-space-page", contentTop: "xtra-space-content-top", gridTabs: "xtra-space-grid-tabs", gridColumn: "xtra-space-grid-column", gridRow: "xtra-space-grid-row",
  cardWidth: "xtra-size-card-width", cardHeight: "xtra-size-card-stream", preview: "xtra-size-card-preview", previewCorner: "md-sys-shape-corner-large",
  focusInset: "xtra-space-focus-inset", cardCorner: "md-sys-shape-corner-extra-large", cardText: "xtra-space-card-text", cardLines: "xtra-space-card-lines",
  margin: "xtra-space-player-margin", titleTop: "xtra-space-player-title-top", titleGap: "xtra-space-player-title-gap", badgeTop: "xtra-space-player-badge-top", badge: "xtra-size-live-badge",
  infoBeside: "xtra-space-player-info-beside", infoX: "xtra-space-player-info-over-x", infoTop: "xtra-space-player-info-over-top", band: "xtra-space-player-band",
  controlsOver: "xtra-space-player-controls-over", buttonsOver: "xtra-space-player-buttons-over", control: "xtra-size-control-regular",
  barBeside: "xtra-space-player-bar-beside", barOver: "xtra-space-player-bar-over", bar: "xtra-size-bar-height", barGap: "xtra-space-bar-gap", barGapTight: "xtra-space-bar-gap-tight",
  timeBeside: "xtra-size-bar-time-beside", timeOver: "xtra-size-bar-time-over", endOver: "xtra-size-bar-end-over",
  waveRoom: "xtra-size-wave-height", waveStroke: "xtra-size-wave-stroke", waveLength: "xtra-size-wave-length", waveGap: "xtra-size-wave-gap-thumb",
  thumb: "xtra-size-wave-thumb-width", thumbHeight: "xtra-size-wave-thumb-height", thumbLit: "xtra-size-wave-thumb-focused-width", thumbLitHeight: "xtra-size-wave-thumb-focused-height",
  picture: "xtra-size-picture-medium", pictureLarge: "xtra-size-picture-large",
  gap: "xtra-space-group", member: "xtra-space-group-member", grow: "xtra-space-group-grow", icon: "xtra-size-icon-medium", iconLabel: "xtra-space-icon-label", inner: "md-sys-shape-corner-medium",
  chatX: "xtra-space-chat-x", chipX: "xtra-space-chip-x", compact: "xtra-space-button-compact",
  zapStart: "xtra-space-zap-margin-start", zapEnd: "xtra-space-zap-margin-end", zap: "xtra-size-zap-height",
  pointsLeft: "xtra-space-points-left", pointsTop: "xtra-space-points-top",
  cardTop: "xtra-space-live-card-top", cardGap: "xtra-space-live-card-gap", cardPadding: "xtra-space-live-card", cardHead: "xtra-space-live-card-head", cardButton: "xtra-size-live-card-button",
  raidGap: "xtra-space-raid-gap", option: "xtra-size-poll-option",
  name: "md-sys-typescale-headline-large-size", nameLine: "md-sys-typescale-headline-large-line-height", nameSmall: "md-sys-typescale-headline-small-size", nameSmallLine: "md-sys-typescale-headline-small-line-height",
  text: "md-sys-typescale-body-medium-size", textLine: "md-sys-typescale-body-medium-line-height", small: "md-sys-typescale-body-small-size", smallLine: "md-sys-typescale-body-small-line-height",
};
/** The app's values, from what `read` says of a custom property. */
export const tokensOf = (read) => Object.fromEntries(Object.entries(TOKENS).map(([name, token]) => [name, Number(read(`--${token}`) || NaN)]));

/** The video's frame: `beside` 1 leaves the chat its column, on the right when `right` is 1; 0 is the whole screen. */
export function videoFrame(beside, right) {
  const width = W - CHAT * beside;
  const height = (width * H) / W;
  return { x: CHAT * beside * (1 - right), y: (H - height) / 2, width, height };
}

/** The top left corner of one of Following's cards, four a row. */
export function card(index, T) {
  return { x: T.page + (index % 4) * (T.cardWidth + T.gridColumn), y: T.contentTop + T.gridTabs + Math.floor(index / 4) * (T.cardHeight + T.gridRow) };
}

/** How high the raid's and the poll's cards are: their lines, and what the design system puts between them. */
export const raidHeight = (T) => T.cardPadding * 2 + T.smallLine + T.cardGap + T.picture + T.raidGap + T.control;
export const pollHeight = (options, T) =>
  T.cardPadding * 2 + T.cardButton + T.cardHead + T.textLine + T.cardGap + options * (T.option + T.gap) - T.gap + T.cardGap + T.smallLine;

/** Where a row of buttons `width` wide is: beside the chat at the video's end, over the video in the middle of it; live with the
    chat over the video, at its end too. */
export function buttonsAt({ beside, shown, left, end, live }, width, T) {
  const last = end - mix(T.page, T.margin, beside) - width;
  const middle = mix((left + end - width) / 2, mix((W - width) / 2, last, shown), live);
  return { x: mix(middle, last, beside), y: mix(mix(T.buttonsOver, T.controlsOver, live), T.band, beside) };
}

/**
 * Where the player's controls are, between the video with the chat `beside` it (1) and the whole screen (0), `shown` being
 * how much of the chat there is and `left`…`end` what it leaves of the screen; between live (1) and a past broadcast (0), and
 * `behind` live. `widths` are the words', over the video: `live` and `past` the badges', `mark` the LIVE after the bar,
 * `behind` how far behind, `back` the Back to live pill, `group` the buttons with the heart
 * (what the texts beside them end at). `k`: how large a text is, of its
 * size over the video.
 */
export function controls({ beside, shown, left, end, live, behind }, widths, T) {
  const at = (over, there) => mix(over, there, beside);
  const margin = at(T.page, T.margin);
  const [start, stop] = [left + margin, end - margin];

  const k = at(1, T.small / T.text);
  const row = at(T.barOver, T.barBeside);
  const slot = at(T.timeOver, T.timeBeside);
  const total = at(T.endOver, T.timeBeside);
  const tail = mix(total, Math.max(total, T.barGapTight + widths.mark * k), live) + at(T.barGap, T.barGapTight);
  const away = widths.back + T.barGap;
  const line = row + (T.bar - T.textLine * k) / 2;

  const large = mix(T.pictureLarge, T.picture, live);
  const picture = at(large, T.picture);
  const block = T.nameLine + T.textLine + T.smallLine + T.cardLines * 2;
  const blockBeside = T.nameSmallLine + T.smallLine + T.cardLines;
  const middle = T.band + T.control / 2;
  const face = { x: left + at(T.infoX, T.infoBeside), y: at(T.infoTop + (block - large) / 2, middle - T.picture / 2), size: picture };
  const words = face.x + picture + T.cardText;
  const name = at(T.infoTop, middle - blockBeside / 2);

  const badge = mix(widths.past, Math.max(widths.live, T.timeBeside - T.titleGap), live);
  return {
    badge: { x: start, y: at(T.badgeTop, T.titleTop) },
    title: { x: start + badge + T.titleGap, y: T.titleTop + (T.badge - T.textLine) / 2 },
    face,
    text: { x: words, width: at(end - T.page, end - T.margin - widths.group - T.titleGap) - words },
    name: { y: name, k: at(1, T.nameSmall / T.name) },
    over: { y: T.infoTop + T.nameLine + T.cardLines },
    meta: { y: at(T.infoTop + block - T.smallLine, name + T.nameSmallLine + T.cardLines) },
    time: { x: start, y: line, k },
    bar: { x: start + slot, y: row, length: stop - start - slot - mix(tail, away + widths.behind * k + T.barGap, behind) },
    end: { x: stop - away * behind, y: line, k },
    total: { x: stop - total, y: line, k },
    back: { x: stop, y: row },
    chip: { x: stop, y: at(T.badgeTop, T.titleTop) },
    arrows: { left: left + mix(T.zapStart, margin, shown), right: end - mix(T.zapEnd, margin, shown), y: (H - T.zap) / 2 },
  };
}
