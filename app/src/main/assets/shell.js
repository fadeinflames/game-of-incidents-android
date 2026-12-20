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
term.onData(text => Bridge.input(text));
term.onResize(({cols, rows}) => Bridge.resize(cols, rows));
document.addEventListener("paste", e => {
  e.preventDefault();
  e.stopImmediatePropagation();
  Bridge.preview(e.clipboardData.getData("text/plain"));
}, true);
function writeFrame(data) {
  term.write(Uint8Array.from(atob(data), c => c.charCodeAt(0)));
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
