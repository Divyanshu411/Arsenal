// Dismisses common cookie consent banners and newsletter/promo backdrops.
(function () {
  var acceptRx = /^(accept all|accept cookies|accept|agree|i agree|got it|allow all|ok|continue|close)$/i;
  var buttons = document.querySelectorAll('button, [role="button"], a');
  for (var i = 0; i < buttons.length; i++) {
    var btn = buttons[i];
    var label = (btn.innerText || btn.textContent || btn.getAttribute('aria-label') || '').trim();
    if (label && acceptRx.test(label)) {
      var overlay = btn.closest('[role="dialog"], [class*="cookie" i], [id*="cookie" i], [class*="consent" i], [id*="consent" i], [class*="modal" i]');
      if (overlay) {
        try { btn.click(); } catch (_) {}
      }
    }
  }

  var fixedNodes = document.querySelectorAll('div, section, aside');
  for (var j = 0; j < fixedNodes.length; j++) {
    var el = fixedNodes[j];
    try {
      var st = window.getComputedStyle(el);
      if (st.position === 'fixed' || st.position === 'sticky') {
        var tagText = (el.id + ' ' + (typeof el.className === 'string' ? el.className : '')).toLowerCase();
        if (/cookie|consent|gdpr|privacy|newsletter|subscribe|backdrop|modal/.test(tagText)) {
          el.style.setProperty('display', 'none', 'important');
        }
      }
    } catch (_) {}
  }

  try {
    document.documentElement.style.overflow = 'auto';
    if (document.body) document.body.style.overflow = 'auto';
  } catch (_) {}
})();
