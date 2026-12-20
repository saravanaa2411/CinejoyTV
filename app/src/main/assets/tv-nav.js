(function () {
  'use strict';
  if (window.__cinejoyTvNav) return;
  window.__cinejoyTvNav = true;

  var STYLE_ID = 'cinejoy-tv-nav-style';
  var CANDIDATE_SELECTOR =
    'a[href],button,[role="button"],[onclick],[tabindex],input:not([type="hidden"]),select,textarea,summary,video,audio';
  var CURSOR_SCAN_SELECTOR = 'div,li,img,article,figure';
  var CACHE_MS = 250;
  var cache = null;
  var cacheTime = 0;

  function ensureStyle() {
    if (document.getElementById(STYLE_ID)) return;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.type = 'text/css';
    style.textContent =
      'a:focus,button:focus,[role="button"]:focus,[tabindex]:focus,' +
      'input:focus,select:focus,textarea:focus,summary:focus,video:focus{' +
      'outline:5px solid #FFC107 !important;' +
      'outline-offset:3px !important;' +
      'border-radius:6px !important;' +
      'box-shadow:0 0 0 3px rgba(0,0,0,0.65),0 0 18px 6px rgba(255,193,7,0.55) !important;' +
      '}';
    (document.head || document.documentElement).appendChild(style);
  }

  function isUsable(el) {
    if (!el || el.disabled) return false;
    if (el.isConnected === false) return false;
    var r = el.getBoundingClientRect();
    if (r.width < 8 || r.height < 8) return false;
    var cs = window.getComputedStyle(el);
    if (!cs) return false;
    if (cs.visibility === 'hidden' || cs.display === 'none') return false;
    if (cs.pointerEvents === 'none') return false;
    if (parseFloat(cs.opacity) === 0) return false;
    return true;
  }

  function collect() {
    var now = Date.now();
    if (cache && (now - cacheTime) < CACHE_MS) return cache;

    var found = [];
    var seen = new Set();

    function add(el) {
      if (seen.has(el)) return;
      if (!isUsable(el)) return;
      seen.add(el);
      found.push(el);
    }

    var nodes = document.querySelectorAll(CANDIDATE_SELECTOR);
    for (var i = 0; i < nodes.length; i++) add(nodes[i]);

    // Add clickable-looking elements that have no native keyboard support.
    var scanNodes = document.querySelectorAll(CURSOR_SCAN_SELECTOR);
    for (var j = 0; j < scanNodes.length; j++) {
      var node = scanNodes[j];
      if (seen.has(node)) continue;
      var cs = window.getComputedStyle(node);
      if (cs && cs.cursor === 'pointer') add(node);
    }

    // Keep the innermost clickable element. Drop containers that wrap another candidate.
    var sized = found.map(function (el) {
      var r = el.getBoundingClientRect();
      return { el: el, area: r.width * r.height };
    });
    sized.sort(function (a, b) { return a.area - b.area; });

    var kept = [];
    for (var k = 0; k < sized.length; k++) {
      var candidate = sized[k].el;
      var wraps = false;
      for (var p = 0; p < kept.length; p++) {
        if (candidate.contains(kept[p])) { wraps = true; break; }
      }
      if (!wraps) kept.push(candidate);
    }

    cache = kept;
    cacheTime = now;
    return cache;
  }

  function boxOf(el) {
    var r = el.getBoundingClientRect();
    return {
      left: r.left, top: r.top, right: r.right, bottom: r.bottom,
      cx: r.left + r.width / 2, cy: r.top + r.height / 2,
      w: r.width, h: r.height
    };
  }

  function pickFirst() {
    var list = collect();
    var vw = window.innerWidth;
    var vh = window.innerHeight;
    var best = null;
    var bestScore = Infinity;
    for (var i = 0; i < list.length; i++) {
      var el = list[i];
      if (!isUsable(el)) continue;
      var r = boxOf(el);
      var visible = r.bottom > 0 && r.top < vh && r.right > 0 && r.left < vw;
      if (!visible) continue;
      var score = Math.abs(r.cx - vw / 2) + Math.abs(r.cy - vh / 2) * 1.5;
      if (score < bestScore) {
        bestScore = score;
        best = el;
      }
    }
    return best;
  }

  function findNext(current, dir) {
    var cur = boxOf(current);
    var list = collect();
    var best = null;
    var bestScore = Infinity;

    for (var i = 0; i < list.length; i++) {
      var el = list[i];
      if (el === current) continue;
      if (current.contains(el) || el.contains(current)) continue;
      if (!isUsable(el)) continue;

      var r = boxOf(el);
      var primary;
      var secondary;

      if (dir === 'left') {
        if (r.cx >= cur.cx) continue;
        primary = cur.left - r.right;
        secondary = Math.abs(r.cy - cur.cy);
        if (primary < -cur.w * 0.7) continue;
      } else if (dir === 'right') {
        if (r.cx <= cur.cx) continue;
        primary = r.left - cur.right;
        secondary = Math.abs(r.cy - cur.cy);
        if (primary < -cur.w * 0.7) continue;
      } else if (dir === 'up') {
        if (r.cy >= cur.cy) continue;
        primary = cur.top - r.bottom;
        secondary = Math.abs(r.cx - cur.cx);
        if (primary < -cur.h * 0.7) continue;
      } else {
        if (r.cy <= cur.cy) continue;
        primary = r.top - cur.bottom;
        secondary = Math.abs(r.cx - cur.cx);
        if (primary < -cur.h * 0.7) continue;
      }

      if (primary < 0) primary = 0;
      var score = primary + secondary * 2.5;
      if (score < bestScore) {
        bestScore = score;
        best = el;
      }
    }
    return best;
  }

  function focusEl(el) {
    if (!el) return;
    try {
      el.focus({ preventScroll: true });
    } catch (err) {
      try { el.focus(); } catch (err2) { return; }
    }
    try {
      el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' });
    } catch (err3) {
      try { el.scrollIntoView(); } catch (err4) { /* ignore */ }
    }
  }

  function directionOf(e) {
    var key = e.key;
    if (key === 'ArrowLeft') return 'left';
    if (key === 'ArrowRight') return 'right';
    if (key === 'ArrowUp') return 'up';
    if (key === 'ArrowDown') return 'down';
    var code = e.keyCode || e.which;
    if (code === 37) return 'left';
    if (code === 39) return 'right';
    if (code === 38) return 'up';
    if (code === 40) return 'down';
    return null;
  }

  function isTyping(el) {
    if (!el) return false;
    var tag = el.tagName;
    if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return true;
    return el.isContentEditable === true;
  }

  function isNativeActivated(el) {
    var tag = el.tagName;
    return tag === 'A' || tag === 'BUTTON' || tag === 'SUMMARY' ||
      tag === 'INPUT' || tag === 'SELECT' || tag === 'TEXTAREA';
  }

  window.addEventListener('keydown', function (e) {
    ensureStyle();
    if (e.defaultPrevented) return;

    var active = document.activeElement;
    var dir = directionOf(e);

    if (dir) {
      if (isTyping(active)) return;

      var current = null;
      if (active && active !== document.body && active !== document.documentElement) {
        current = isUsable(active) ? active : null;
      }

      if (current) {
        var next = findNext(current, dir);
        if (next) {
          focusEl(next);
          e.preventDefault();
          e.stopPropagation();
        }
        // No candidate in this direction: let the page scroll normally.
        return;
      }

      var first = pickFirst();
      if (first) {
        focusEl(first);
        e.preventDefault();
        e.stopPropagation();
      }
      return;
    }

    // OK / Enter on elements that have no built-in keyboard action.
    var code = e.keyCode || e.which;
    var okKey = e.key === 'Enter' || code === 13 || code === 23;
    if (!okKey) return;
    if (!active || active === document.body || active === document.documentElement) return;
    if (isTyping(active)) return;
    if (isNativeActivated(active)) return;

    try {
      active.click();
    } catch (err) {
      return;
    }
    e.preventDefault();
    e.stopPropagation();
  }, true);

  ensureStyle();
})();
