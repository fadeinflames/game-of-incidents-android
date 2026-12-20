"use strict";
const screenRoot = document.getElementById("screen");
function measure() {
  // Android WebView may report a zero percentage height before the first Compose layout.
  if (innerHeight > 0) document.documentElement.style.height = document.body.style.height = screenRoot.style.height = innerHeight + "px";
}
measure();
window.addEventListener("resize", measure);
const term = new Terminal({
  scrollback: 6000, fontSize: 14, cursorBlink: false, screenReaderMode: false,
  theme: { background: "#121516", foreground: "#efeee8", cursor: "#ffbc57", selectionBackground: "#45585e" }
});
const fit = new FitAddon.FitAddon();
term.loadAddon(fit);
term.open(screenRoot);
term.onScroll(() => {
  if (term.buffer.active.viewportY >= term.buffer.active.baseY) {
    Bridge.newOutput(false);
  }
});
let lastSearch = "";
let lastMatch = -1;
function searchBuffer(query, direction) {
  if (!query) { Bridge.searchResult(false); return; }
  if (query !== lastSearch) { lastSearch = query; lastMatch = direction > 0 ? -1 : term.buffer.active.length; }
  const buffer = term.buffer.active;
  for (let step = 1; step <= buffer.length; step++) {
    const line = (lastMatch + direction * step + buffer.length) % buffer.length;
    const column = buffer.getLine(line)?.translateToString(true).indexOf(query) ?? -1;
    if (column >= 0) {
      lastMatch = line;
      term.scrollToLine(line);
      term.select(column, line, query.length);
      Bridge.searchResult(true);
      return;
    }
  }
  Bridge.searchResult(false);
}
term.textarea.setAttribute("autocorrect", "off");
term.textarea.setAttribute("autocapitalize", "none");
term.textarea.setAttribute("autocomplete", "off");
term.textarea.spellcheck = false;
document.addEventListener("click", () => {
  if (!term.hasSelection()) {
    term.focus();
    Bridge.keyboard();
  }
});
let pasteEpoch = null;
function pasteReviewed(text, epoch) {
  // xterm prepares line endings and honours the shell's bracketed paste mode.
  pasteEpoch = epoch;
  try { term.paste(text); } finally { pasteEpoch = null; }
}
term.onData(text => {
  if (pasteEpoch === null) Bridge.input(text);
  else Bridge.pasteInput(text, pasteEpoch);
});
term.onResize(({cols, rows}) => Bridge.resize(cols, rows));
document.addEventListener("paste", e => {
  e.preventDefault();
  e.stopImmediatePropagation();
  Bridge.preview(e.clipboardData.getData("text/plain"));
}, true);
function writeFrame(data) {
  const wasAtBottom = term.buffer.active.viewportY >= term.buffer.active.baseY;
  term.write(Uint8Array.from(atob(data), c => c.charCodeAt(0)));
  if (!wasAtBottom) {
    Bridge.newOutput(true);
  }
}
function setFont(size) {
  term.options.fontSize = size;
  fit.fit();
}
let timeout;
new ResizeObserver(() => {
  clearTimeout(timeout);
  timeout = setTimeout(() => {
    if (screenRoot.clientWidth > 10 && screenRoot.clientHeight > 10) fit.fit();
  }, 110);
}).observe(screenRoot);
fit.fit();
Bridge.resize(term.cols, term.rows);
Bridge.ready();
