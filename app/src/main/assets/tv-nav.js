(function () {
  'use strict';
  if (window.__cinejoyTvNav) return;
  window.__cinejoyTvNav = true;

  var STYLE_ID = 'cinejoy-tv-nav-style';
  var SELECTOR =
    'a[href],button,[role="button"],[onclick],[tabindex],' +
    'input:not([type="hidden"]),select,textarea,summary,' +
    '[class*="cursor-pointer"],[style*="cursor"]';
  var DIALOG_SELECTOR = '[role="dialog"],[aria-modal="true"]';

  function ensureStyle() {
    if (document.getElementById(STYLE_ID)) return;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent =
      'a:focus,button:focus,[role="button"]:focus,[tabindex]:focus,' +
      'input:focus,select:focus,textarea:focus,summary:focus{' +
      'outline:4px solid #FFC107 !important;' +
      'outline-offset:2px !important;' +
      '}';
    (document.head || document.documentElement).appendChild(style);
  }

  function isNative(el) {
    var tag = el.tagName;
    if (tag === 'A') return el.hasAttribute('href');
    return tag === 'BUTTON' || tag === 'INPUT' || tag === 'SELECT' ||
      tag === 'TEXTAREA' || tag === 'SUMMARY';
  }

  function isTyping(el) {
    if (!el || !el.tagName) return false;
    var tag = el.tagName;
    if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return true;
    return el.isContentEditable === true;
  }

  function boxOf(el) {
    if (!el || el.disabled) return null;
    if (el.isConnected === false) return null;
    var r = el.getBoundingClientRect();
    if (r.width < 6 || r.height < 6) return null;
    var cs = window.getComputedStyle(el);
    if (!cs || cs.visibility === 'hidden' || cs.display === 'none' ||
        cs.pointerEvents === 'none' || parseFloat(cs.opacity) === 0) return null;
    return {
      left: r.left, top: r.top, right: r.right, bottom: r.bottom,
      cx: r.left + r.width / 2, cy: r.top + r.height / 2,
      w: r.width, h: r.height
    };
  }

  function isPlayer() {
    if (document.querySelector('.player-root')) return true;
    return !!document.querySelector('[role="application"] video');
  }

  function modalRoot() {
    var dialogs = document.querySelectorAll(DIALOG_SELECTOR);
    var best = null;
    for (var i = 0; i < dialogs.length; i++) {
      var d = dialogs[i];
      var r = d.getBoundingClientRect();
      if (r.width < 20 || r.height < 20) continue;
      var cs = window.getComputedStyle(d);
      if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) continue;
      best = d;
    }
    return best;
  }

  function collect() {
    var root = modalRoot() || document;
    var nodes = root.querySelectorAll(SELECTOR);
    var raw = [];
    var nativeSet = new Set();
    var i;

    for (i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var box = boxOf(el);
      if (!box) continue;
      raw.push({ el: el, box: box });
      if (isNative(el)) nativeSet.add(el);
    }

    // Drop a child candidate when a native clickable ancestor (link/button) exists,
    // so the focus lands on the real control and not on an icon inside it.
    var items = [];
    for (i = 0; i < raw.length; i++) {
      var node = raw[i].el.parentElement;
      var insideNative = false;
      while (node && node !== root && node !== document.body) {
        if (nativeSet.has(node)) { insideNative = true; break; }
        node = node.parentElement;
      }
      if (!insideNative) items.push(raw[i]);
    }
    return { root: root, items: items };
  }

  function pickFirst(items) {
    var vw = window.innerWidth;
    var vh = window.innerHeight;
    var best = null;
    var bestScore = Infinity;
    for (var i = 0; i < items.length; i++) {
      var b = items[i].box;
      if (b.bottom <= 0 || b.top >= vh || b.right <= 0 || b.left >= vw) continue;
      var score = Math.abs(b.cx - vw / 2) + Math.abs(b.cy - vh / 2) * 1.5;
      if (score < bestScore) {
        bestScore = score;
        best = items[i];
      }
    }
    return best;
  }

  function findNext(items, current, cur, dir) {
    var best = null;
    var bestScore = Infinity;
    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      var el = item.el;
      if (el === current) continue;
      if (current.contains(el) || el.contains(current)) continue;

      var r = item.box;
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
        if (primary < -cur.h * 0.9) continue;
      } else {
        if (r.cy <= cur.cy) continue;
        primary = r.top - cur.bottom;
        secondary = Math.abs(r.cx - cur.cx);
        if (primary < -cur.h * 0.9) continue;
      }

      if (primary < 0) primary = 0;
      var score = primary + secondary * 2.2;
      if (score < bestScore) {
        bestScore = score;
        best = item;
      }
    }
    return best;
  }

  function focusEl(el) {
    if (!el) return;
    if (!isNative(el) && !el.hasAttribute('tabindex')) {
      el.setAttribute('tabindex', '-1');
    }
    try {
      el.focus({ preventScroll: true });
    } catch (err) {
      try { el.focus(); } catch (err2) { return; }
    }
  }

  function ensureVisible(el, box) {
    var vw = window.innerWidth;
    var vh = window.innerHeight;
    var margin = 70;
    if (box.top < margin || box.bottom > vh - margin ||
        box.left < margin || box.right > vw - margin) {
      try {
        el.scrollIntoView({ block: 'center', inline: 'center' });
      } catch (err) {
        try { el.scrollIntoView(); } catch (err2) { /* ignore */ }
      }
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

  function onKeyDown(e) {
    ensureStyle();
    if (e.defaultPrevented) return;

    var player = isPlayer();
    var dialog = player ? modalRoot() : null;

    // The site player has its own TV keys. Left/Right seek, Up/Down change
    // volume and show the controls, Space/K play or pause. Let those keys
    // reach the site. Only take over when a player popup is open.
    if (player && !dialog) return;

    var active = document.activeElement;
    var dir = directionOf(e);

    if (dir) {
      if (isTyping(active)) return;

      var list = collect();
      var items = list.items;
      var root = list.root;
      var cur = null;
      if (active && active !== document.body && active !== document.documentElement) {
        cur = active;
      }

      var curBox = cur ? boxOf(cur) : null;
      if (cur && curBox && (root === document || root.contains(cur))) {
        var next = findNext(items, cur, curBox, dir);
        if (next) {
          focusEl(next.el);
          ensureVisible(next.el, next.box);
          e.preventDefault();
          e.stopPropagation();
        } else if (dialog) {
          e.preventDefault();
          e.stopPropagation();
        }
        return;
      }

      var first = pickFirst(items);
      if (first) {
        focusEl(first.el);
        e.preventDefault();
        e.stopPropagation();
      } else if (dialog) {
        e.preventDefault();
        e.stopPropagation();
      }
      return;
    }

    var code = e.keyCode || e.which;
    var okKey = e.key === 'Enter' || code === 13 || code === 23;
    if (!okKey) return;
    if (!active || active === document.body || active === document.documentElement) return;
    if (isTyping(active)) return;

    e.preventDefault();
    e.stopPropagation();
    try {
      active.click();
    } catch (err) {
      /* ignore */
    }
  }

  window.addEventListener('keydown', onKeyDown, true);
  ensureStyle();
})();
