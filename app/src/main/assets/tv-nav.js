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
  var PLAYER_CONTROL_SELECTOR = 'button,a[href],[role="button"],[tabindex]';

  function ensureStyle() {
    if (document.getElementById(STYLE_ID)) return;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent =
      'a:focus,button:focus,[role="button"]:focus,[tabindex]:focus,' +
      'input:focus,select:focus,textarea:focus,summary:focus{' +
      'outline:4px solid #FFC107 !important;' +
      'outline-offset:2px !important;' +
      '}' +
      // Keep the player menus inside the TV screen (the site panel is taller
      // than the 960x540 viewport on some boxes). Scroll inside the menu.
      '[role="dialog"].settings-popover{' +
      'max-height:calc(100vh - 120px) !important;' +
      '}' +
      '[role="dialog"].settings-popover .menu-slider,' +
      '[role="dialog"].settings-popover .menu-slide-panel{' +
      'height:100% !important;max-height:100% !important;' +
      '}' +
      '[role="dialog"].settings-popover .menu-card{' +
      'height:100% !important;max-height:100% !important;' +
      'overflow-y:auto !important;' +
      '}' +
      '[role="dialog"].server-panel{' +
      'max-height:calc(100vh - 120px) !important;' +
      'overflow-y:auto !important;' +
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

  function isVisible(el) {
    if (!el || el.isConnected === false) return false;
    var r = el.getBoundingClientRect();
    if (r.width < 6 || r.height < 6) return false;
    var node = el;
    while (node && node.nodeType === 1) {
      var cs = window.getComputedStyle(node);
      if (!cs || cs.display === 'none' || cs.visibility === 'hidden' ||
          parseFloat(cs.opacity) === 0) return false;
      node = node.parentElement;
    }
    return true;
  }

  function boxOf(el) {
    if (!el || el.disabled) return null;
    if (el.isConnected === false) return null;
    var r = el.getBoundingClientRect();
    if (r.width < 6 || r.height < 6) return null;
    var cs = window.getComputedStyle(el);
    if (!cs || cs.visibility === 'hidden' || cs.display === 'none' ||
        cs.pointerEvents === 'none' || parseFloat(cs.opacity) === 0) return null;
    var node = el.parentElement;
    while (node && node.nodeType === 1) {
      var pcs = window.getComputedStyle(node);
      if (!pcs || pcs.display === 'none' || pcs.visibility === 'hidden' ||
          parseFloat(pcs.opacity) === 0) return null;
      node = node.parentElement;
    }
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

  // =========================================================
  // PLAYER HELPERS
  // =========================================================

  function playerRoot() {
    return document.querySelector('.player-root');
  }

  // Return the visible bottom control bar of the player, or null when the
  // site has hidden it.
  function playerBar() {
    var root = playerRoot();
    if (!root) return null;
    var anchor = root.querySelector(
      'button[aria-label="Servers"],button[aria-label="Subtitles"],' +
      'button[aria-label="Settings"],button[aria-label="Play"],' +
      'button[aria-label="Pause"]'
    );
    if (!anchor) return null;
    var bar = anchor;
    while (bar.parentElement && bar.parentElement !== root) {
      bar = bar.parentElement;
    }
    if (bar === root) bar = anchor;
    return isVisible(bar) ? bar : null;
  }

  // Drag handles inside the player menus are for a mouse. Skip them on TV.
  function isPlayerSkip(el) {
    var label = (el.getAttribute && el.getAttribute('aria-label')) || '';
    return /reorder/i.test(label) || /hold and drag/i.test(label);
  }

  // Visible, focusable controls of the player (top bar and bottom bar).
  function playerControls() {
    var root = playerRoot();
    if (!root) return null;
    if (!playerBar()) return null;
    var nodes = root.querySelectorAll(PLAYER_CONTROL_SELECTOR);
    var items = [];
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (el.closest && el.closest(DIALOG_SELECTOR)) continue;
      if (isPlayerSkip(el)) continue;
      var box = boxOf(el);
      if (!box) continue;
      items.push({ el: el, box: box });
    }
    return items.length ? items : null;
  }

  function defaultControl(items) {
    if (!items || !items.length) return null;
    var play = null;
    var center = null;
    var best = Infinity;
    var vw = window.innerWidth;
    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      var label = (item.el.getAttribute('aria-label') || '');
      if (/^(play|pause)$/i.test(label)) play = item;
      var dist = Math.abs(item.box.cx - vw / 2);
      if (dist < best) {
        best = dist;
        center = item;
      }
    }
    return play || center;
  }

  function keepPlayerControlsAlive() {
    var x = Math.round(window.innerWidth / 2);
    var y = Math.round(window.innerHeight * 0.85);
    try {
      document.dispatchEvent(new MouseEvent('mousemove', {
        bubbles: true, cancelable: true, view: window, clientX: x, clientY: y
      }));
    } catch (err) { /* ignore */ }
    try {
      if (typeof PointerEvent === 'function') {
        document.dispatchEvent(new PointerEvent('pointermove', {
          bubbles: true, cancelable: true, view: window,
          clientX: x, clientY: y, pointerType: 'mouse'
        }));
      }
    } catch (err2) { /* ignore */ }
  }

  function focusPlayerControl(item) {
    if (!item) return false;
    focusEl(item.el);
    keepPlayerControlsAlive();
    return document.activeElement === item.el;
  }

  // =========================================================
  // CANDIDATE COLLECTION AND MOVEMENT
  // =========================================================

  function collectItems(root) {
    var nodes = root.querySelectorAll(SELECTOR);
    var raw = [];
    var nativeSet = new Set();
    var i;

    for (i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (isPlayerSkip(el)) continue;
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
    return items;
  }

  function collect() {
    var root = modalRoot() || document;
    return { root: root, items: collectItems(root) };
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

  // First focus inside a player popup: start near the top of the popup and
  // skip close buttons and text fields.
  function pickDialogFirst(items, dialog) {
    var r = dialog.getBoundingClientRect();
    var best = null;
    var bestScore = Infinity;
    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      var el = item.el;
      var tag = el.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') continue;
      var label = (el.getAttribute('aria-label') || '').toLowerCase();
      if (label === 'close' || label.indexOf('close ') === 0) continue;
      var b = item.box;
      var score = (b.top - r.top) + Math.abs(b.left - r.left) * 0.35;
      if (score < bestScore) {
        bestScore = score;
        best = item;
      }
    }
    return best || pickFirst(items);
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

  // Scroll only the menu that holds the focused item, so the whole menu
  // stays on screen and its lower rows come into view.
  function keepItemInView(el) {
    if (!el) return;
    try {
      el.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    } catch (err) {
      try { el.scrollIntoView(false); } catch (err2) { /* ignore */ }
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

  // =========================================================
  // PLAYER KEY HANDLING
  // =========================================================

  var pendingFocus = false;
  var pendingFocusTimer = null;
  var lastPlayerControl = null;

  function cancelPendingFocus() {
    pendingFocus = false;
    if (pendingFocusTimer) {
      clearTimeout(pendingFocusTimer);
      pendingFocusTimer = null;
    }
  }

  // The site shows the control bar (and changes volume) on Down when the bar
  // is hidden. Wait for it, then put focus on the bar so Left/Right move
  // between the player menus.
  function scheduleFocusControls(delay) {
    cancelPendingFocus();
    pendingFocus = true;
    var tries = 0;
    var tick = function () {
      pendingFocusTimer = null;
      if (!pendingFocus) return;
      if (!isPlayer() || modalRoot()) { pendingFocus = false; return; }
      var items = playerControls();
      if (items) {
        pendingFocus = false;
        var a = document.activeElement;
        if (!a || a === document.body || a === document.documentElement) {
          var def = defaultControl(items);
          if (def) focusPlayerControl(def);
        }
        return;
      }
      tries += 1;
      if (tries < 8) pendingFocusTimer = setTimeout(tick, 60);
      else pendingFocus = false;
    };
    pendingFocusTimer = setTimeout(tick, delay);
  }

  // After the user opens a player popup, put focus on its first item.
  function focusDialogFirstSoon() {
    setTimeout(function () {
      if (!isPlayer()) return;
      var dialog = modalRoot();
      if (!dialog) return;
      var active = document.activeElement;
      if (active && dialog.contains(active)) return;
      var items = collectItems(dialog);
      var first = pickDialogFirst(items, dialog);
      if (first) {
        focusEl(first.el);
        keepItemInView(first.el);
        keepPlayerControlsAlive();
      }
    }, 100);
  }

  // After a popup closes, return focus to the control that opened it.
  function restoreControlSoon() {
    var tries = 0;
    var tick = function () {
      tries += 1;
      if (!isPlayer()) return;
      if (modalRoot()) {
        if (tries < 8) setTimeout(tick, 150);
        return;
      }
      var active = document.activeElement;
      if (active && active !== document.body && active !== document.documentElement) return;
      if (!lastPlayerControl || !lastPlayerControl.isConnected) return;
      var items = playerControls();
      if (!items) return;
      for (var i = 0; i < items.length; i++) {
        if (items[i].el === lastPlayerControl) {
          focusPlayerControl(items[i]);
          return;
        }
      }
    };
    setTimeout(tick, 150);
  }

  function handlePlayerKey(e) {
    var active = document.activeElement;
    var dir = directionOf(e);
    var dialog = modalRoot();
    var code = e.keyCode || e.which;
    var okKey = e.key === 'Enter' || code === 13 || code === 23;

    // ---------- Player popup open ----------
    if (dialog) {
      cancelPendingFocus();

      if (dir) {
        if (isTyping(active)) {
          // Up/Down leave a text field so the user is not trapped in it.
          if (dir === 'up' || dir === 'down') {
            var tbox = boxOf(active);
            if (tbox) {
              var titems = collectItems(dialog);
              var tnext = findNext(titems, active, tbox, dir);
              if (tnext) {
                focusEl(tnext.el);
                keepItemInView(tnext.el);
                e.preventDefault();
                e.stopPropagation();
                keepPlayerControlsAlive();
              }
            }
          }
          return;
        }

        var items = collectItems(dialog);
        var cur = null;
        var curBox = null;
        if (active && active !== document.body &&
            active !== document.documentElement && dialog.contains(active)) {
          cur = active;
          curBox = boxOf(active);
        }
        if (cur && curBox) {
          var next = findNext(items, cur, curBox, dir);
          if (next) {
            focusEl(next.el);
            keepItemInView(next.el);
          }
        } else {
          var first = pickDialogFirst(items, dialog);
          if (first) {
            focusEl(first.el);
            keepItemInView(first.el);
          }
        }
        e.preventDefault();
        e.stopPropagation();
        keepPlayerControlsAlive();
        return;
      }

      if (!okKey) return;

      if (!active || active === document.body ||
          active === document.documentElement || !dialog.contains(active)) {
        var ditems = collectItems(dialog);
        var dfirst = pickDialogFirst(ditems, dialog);
        if (dfirst) {
          focusEl(dfirst.el);
          keepItemInView(dfirst.el);
        }
        e.preventDefault();
        e.stopPropagation();
        return;
      }
      if (isTyping(active)) return;

      e.preventDefault();
      e.stopPropagation();
      try { active.click(); } catch (err) { /* ignore */ }
      restoreControlSoon();
      return;
    }

    // ---------- No popup ----------
    if (pendingFocus) {
      var ready = playerControls();
      if (ready) {
        cancelPendingFocus();
        if (!active || active === document.body ||
            active === document.documentElement) {
          var pendingDefault = defaultControl(ready);
          if (pendingDefault) focusPlayerControl(pendingDefault);
        }
        active = document.activeElement;
      }
    }

    var ctrlItems = playerControls();
    var activeItem = null;
    if (ctrlItems) {
      for (var ci = 0; ci < ctrlItems.length; ci++) {
        if (ctrlItems[ci].el === active) { activeItem = ctrlItems[ci]; break; }
      }
    }

    if (dir) {
      if (isTyping(active)) return;

      // Focus is on a player control: D-pad moves between the controls.
      if (activeItem) {
        var cnext = findNext(ctrlItems, active, activeItem.box, dir);
        if (cnext) {
          focusPlayerControl(cnext);
          e.preventDefault();
          e.stopPropagation();
        } else if (dir === 'down') {
          // Down from the bottom row leaves the controls and goes back to
          // watching (Left/Right seek again).
          try { active.blur(); } catch (err) { /* ignore */ }
          e.preventDefault();
          e.stopPropagation();
        } else {
          e.preventDefault();
          e.stopPropagation();
          keepPlayerControlsAlive();
        }
        return;
      }

      // Controls are visible but nothing is focused yet.
      if (ctrlItems) {
        if (dir === 'up' || dir === 'down') {
          var def = defaultControl(ctrlItems);
          if (def) {
            focusPlayerControl(def);
            e.preventDefault();
            e.stopPropagation();
          }
          return;
        }
        // Left/Right: let the site seek the video.
        return;
      }

      // Controls are hidden: the site handles seek and volume keys.
      if (dir === 'down') {
        scheduleFocusControls(90);
      }
      return;
    }

    if (!okKey) return;

    // OK on a focused player control clicks it.
    if (activeItem) {
      lastPlayerControl = active;
      e.preventDefault();
      e.stopPropagation();
      try { active.click(); } catch (err) { /* ignore */ }
      focusDialogFirstSoon();
      return;
    }

    // OK with no control focused opens the control bar.
    if (!ctrlItems) {
      keepPlayerControlsAlive();
      e.preventDefault();
      e.stopPropagation();
      scheduleFocusControls(120);
      return;
    }
    var odef = defaultControl(ctrlItems);
    if (odef) {
      e.preventDefault();
      e.stopPropagation();
      focusPlayerControl(odef);
    }
  }

  // =========================================================
  // PAGE KEY HANDLING
  // =========================================================

  function onKeyDown(e) {
    ensureStyle();
    if (e.defaultPrevented) return;

    if (isPlayer()) {
      handlePlayerKey(e);
      return;
    }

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
        } else if (modalRoot()) {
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
      } else if (modalRoot()) {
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

  // Called from the Android app when the remote Back key is pressed.
  // Returns true when the page handled it (player popup or control focus).
  window.__cinejoyTvBack = function () {
    if (!isPlayer()) return false;

    var dialog = modalRoot();
    if (dialog) {
      cancelPendingFocus();
      var target = null;
      var root = playerRoot();
      var triggers = root ? root.querySelectorAll(
        'button[aria-label="Servers"],button[aria-label="Subtitles"],' +
        'button[aria-label="Settings"]'
      ) : [];
      for (var i = 0; i < triggers.length; i++) {
        var cls = (triggers[i].className || '').toString();
        if (cls.indexOf('text-white') !== -1 || cls.indexOf('scale-105') !== -1) {
          target = triggers[i];
          break;
        }
      }
      if (!target && lastPlayerControl && lastPlayerControl.isConnected &&
          !dialog.contains(lastPlayerControl)) {
        target = lastPlayerControl;
      }
      if (!target) {
        target = dialog.querySelector(
          'button[aria-label="Close"],button[aria-label="Close menu"]'
        );
      }
      if (target) {
        lastPlayerControl = target;
        try { target.click(); } catch (err) { /* ignore */ }
        restoreControlSoon();
      }
      return true;
    }

    var active = document.activeElement;
    var root = playerRoot();
    if (root && active && active !== document.body &&
        active !== document.documentElement && root.contains(active)) {
      try { active.blur(); } catch (err2) { /* ignore */ }
      return true;
    }
    return false;
  };

  window.addEventListener('keydown', onKeyDown, true);
  ensureStyle();
})();
