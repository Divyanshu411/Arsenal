// Background DOM price evaluator matching TrackUp's PriceTrackingConfig schema.
// Runtime placeholders: /*CONFIG_JSON*/, /*JS_BUDGET_MS*/
var config = /*CONFIG_JSON*/;
var ctx = config.contextElements || {};
var CFG_STRUCK = String(ctx.isStrikethrough || '') === 'true';
var CFG_SYMBOL = String(ctx.currencySymbol || '');

function safeClosest(el, sel) {
  if (!el || !sel) return null;
  try { return el.closest(sel); } catch (_) { return null; }
}

function firstText(el) {
  if (!el) return '';
  var al = (el.getAttribute ? el.getAttribute('aria-label') : '') || '';
  if (al && /\d/.test(al)) return al.trim();
  var sale = tuSaleText(el);
  if (sale && /\d/.test(sale)) return tuSiblingCents(el, sale);
  return CFG_STRUCK ? tuSiblingCents(el, (el.textContent || '').trim()) : '';
}

function gatherCandidates(cfg) {
  var found = [];
  function pushUnique(node) {
    if (node && node.nodeType === 1 && found.indexOf(node) === -1) found.push(node);
  }
  if (cfg.elementXPath) {
    pushUnique(tuResolveLocator(cfg.elementXPath));
  }
  var selectors = Array.isArray(cfg.cssSelectors) ? cfg.cssSelectors : [];
  for (var i = 0; i < selectors.length; i++) {
    try {
      var list = typeof tuQueryAllDeep === 'function'
        ? tuQueryAllDeep(document, selectors[i])
        : document.querySelectorAll(selectors[i]);
      for (var j = 0; j < list.length && j < 15; j++) {
        pushUnique(list[j]);
      }
    } catch (_) {}
  }
  return found;
}

function scoreCandidate(el, cfg) {
  if (!el) return -1;
  var text = firstText(el);
  if (!/\d/.test(text)) return -1;
  if (tuInOtherProductBlock(el)) return -100;
  if (tuInUnselectedOption(el)) return -100;

  var own = tuPriceTokens(text).filter(function (t) { return t.marked; });
  var isUnit = own.length > 0 && own.every(function (t) { return t.unit; });
  if (!isUnit && own.length > 0) isUnit = tuUnitBeside(el, own[0].raw);
  if (isUnit) return -100;

  if (!CFG_STRUCK && tuIsStruck(el)) return -100;

  var score = 0;
  if (CFG_SYMBOL) {
    var whole = el.textContent || '';
    var readTokens = tuPriceTokens(text);
    var markedHere = readTokens.some(function (t) { return t.marked; }) ||
      (text.indexOf(CFG_SYMBOL) !== -1 && readTokens.length > 0);
    if (!markedHere && !tuPriceTokens(whole).some(function (t) { return t.marked; })) {
      return -1;
    }
  }

  if (cfg.elementXPath && tuResolveLocator(cfg.elementXPath) === el) score += 20;

  var containerSel = ctx.containerSelector || '';
  if (containerSel && safeClosest(el, containerSel)) score += 25;

  var nearbyLabels = (ctx.nearbyLabels || '').toLowerCase().split('|').filter(Boolean);
  var containerText = (
    (safeClosest(el, '[class*="price"]') && safeClosest(el, '[class*="price"]').textContent) ||
    (el.parentElement && el.parentElement.textContent) ||
    ''
  ).toLowerCase();
  var labelMatches = 0;
  for (var i = 0; i < nearbyLabels.length; i++) {
    if (containerText.indexOf(nearbyLabels[i]) !== -1) labelMatches++;
  }
  if (labelMatches > 0) score += Math.min(15, labelMatches * 5);

  var ancestorClasses = (ctx.ancestorClasses || '').split('|').filter(Boolean);
  var ancMatches = 0;
  for (var j = 0; j < ancestorClasses.length; j++) {
    var esc = tuCssEsc(ancestorClasses[j]);
    if (esc && safeClosest(el, '.' + esc)) ancMatches++;
  }
  score += Math.min(20, ancMatches * 7);

  if (tuIsVisible(el)) score += 15;
  if (ctx.elementTag && el.tagName === ctx.elementTag) score += 10;

  try {
    var rect = el.getBoundingClientRect();
    var targetTop = Number(cfg.positionTop || 0);
    if (targetTop > 0 && Math.abs(rect.top - targetTop) < 120) score += 15;
  } catch (_) {}

  return Math.min(120, score);
}

var ORACLE_CACHE = null;
function getOracle() {
  if (!ORACLE_CACHE) ORACLE_CACHE = tuReadJsonLd();
  return ORACLE_CACHE;
}

function pageSaysOutOfStock() {
  var rx = /out of stock|sold out|currently unavailable|stock out/i;
  try {
    if (!document.body || !rx.test(document.body.innerText || document.body.textContent || '')) return false;
    var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
      acceptNode: function (n) {
        var p = n.parentElement;
        if (!p) return NodeFilter.FILTER_REJECT;
        var tag = p.tagName;
        if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'TEMPLATE' || tag === 'NOSCRIPT') {
          return NodeFilter.FILTER_REJECT;
        }
        return rx.test(n.nodeValue || '') ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT;
      }
    });
    var node;
    while ((node = walker.nextNode())) {
      var el = node.parentElement;
      if (el && el.getClientRects().length > 0 && !tuInForeignProductLink(el)) return true;
    }
  } catch (_) {}
  return false;
}

function stockState() {
  var O = getOracle();
  if (O && O.availability) {
    var a = O.availability.toLowerCase();
    if (a.indexOf('outofstock') !== -1 || a.indexOf('soldout') !== -1 || a.indexOf('discontinued') !== -1) {
      return 'OUT_OF_STOCK';
    }
    if (a.indexOf('instock') !== -1 || a.indexOf('limitedavailability') !== -1 || a.indexOf('onlineonly') !== -1) {
      return 'IN_STOCK';
    }
  }
  return pageSaysOutOfStock() ? 'OUT_OF_STOCK' : '';
}

function send(raw, source, symbol, score) {
  var O = getOracle();
  var payload = {
    price: raw || '',
    source: source,
    currency: O ? O.currency : '',
    symbol: symbol || '',
    availability: stockState(),
    score: typeof score === 'number' ? score : -1,
    oraclePrice: O ? String(O.price) : ''
  };
  tuEmitResult(JSON.stringify(payload));
}

var BEST = null;
var startedAtMs = Date.now();
var lastMutationAtMs = startedAtMs;
var didLazyScroll = false;

function findHeuristicFallback() {
  var nodes = typeof tuQueryAllDeep === 'function'
    ? tuQueryAllDeep(document, 'span, div, p, b, strong, ins, bdi, data, td')
    : document.querySelectorAll('span, div, p, b, strong, ins, bdi, data, td');
  var bestFallback = null;
  var bestRank = -1;
  var oracle = getOracle();
  for (var i = 0; i < nodes.length && i < 120; i++) {
    var el = nodes[i];
    if (!tuIsVisible(el) || tuInOtherProductBlock(el) || tuInForeignProductLink(el) || tuInUnselectedOption(el)) continue;
    if (tuIsStruck(el)) continue;
    var t = tuSiblingCents(el, tuSaleText(el));
    if (!t || t.length > 85) continue;
    var toks = tuPriceTokens(t).filter(function (tk) { return tk.marked && !tk.unit && !tk.savings; });
    if (!toks.length || tuUnitBeside(el, toks[0].raw)) continue;
    var owner = tuDeepestOwner(el, toks[0].raw);
    var parsed = tuParsePrice(toks[0].raw);
    if (!isFinite(parsed) || parsed <= 0) continue;
    var r = 45;
    if (/price|amount|big-pr/i.test(tuClass(owner)) || /price/i.test(owner.id || '')) r += 15;
    if (oracle && tuParsePrice(oracle.price) > 0) {
      var ov = tuParsePrice(oracle.price);
      if (Math.abs(parsed - ov) / ov <= 0.02) r += 25;
    }
    if (r > bestRank) {
      bestRank = r;
      bestFallback = { score: r, raw: toks[0].raw, symbol: tuCurrencySymbol(t) };
    }
  }
  return bestFallback;
}

function maybeScrollForLazyContent() {
  if (didLazyScroll || BEST) return;
  try {
    var docH = document.documentElement ? document.documentElement.scrollHeight : 0;
    var winH = window.innerHeight || 915;
    if (docH > winH + 100) {
      didLazyScroll = true;
      window.scrollTo(0, Math.round(docH * 0.65));
      setTimeout(function () {
        try { window.scrollTo(0, docH); } catch (_) {}
        if (!finished) scan();
      }, 180);
    }
  } catch (_) {}
}

function isHydratingNow() {
  try {
    return !!document.querySelector('[data-hydrating="true"]');
  } catch (_) {
    return false;
  }
}

function scan() {
  if (finished) return;
  var candidates = gatherCandidates(config);
  var bestEl = null;
  var bestScore = -1;
  for (var i = 0; i < candidates.length; i++) {
    var sc = scoreCandidate(candidates[i], config);
    if (sc > bestScore) {
      bestScore = sc;
      bestEl = candidates[i];
    }
  }
  if (!bestEl || bestScore < 35) return;
  var text = firstText(bestEl);
  var raw = tuPriceToken(text).trim();
  if (!raw) return;
  var hydratingNow = isHydratingNow();
  if (
    !BEST ||
    (BEST.hydrating && !hydratingNow) ||
    bestEl === BEST.el ||
    bestScore > BEST.score ||
    (bestScore === BEST.score && raw !== BEST.raw)
  ) {
    BEST = {
      el: bestEl,
      hydrating: hydratingNow,
      score: bestScore,
      raw: raw,
      symbol: tuCurrencySymbol(text)
    };
  }
}

var finished = false;
function finish() {
  if (finished) return;
  finished = true;
  clearInterval(pollInterval);
  if (observer) observer.disconnect();
  if (BEST) {
    send(BEST.raw, 'dom', BEST.symbol, BEST.score);
    return;
  }
  var fallback = findHeuristicFallback();
  if (fallback) {
    send(fallback.raw, 'dom', fallback.symbol, fallback.score);
    return;
  }
  var O = getOracle();
  if (O && tuParsePrice(O.price) > 0) {
    send(O.price, 'jsonld', tuCurrencySymbol(O.currency), -1);
    return;
  }
  send('', 'none', '', -1);
}

var challenge = tuChallenge();
if (challenge) {
  send('', 'challenge', '', -1);
} else {
  scan();
  var pollInterval = setInterval(function () {
    if (finished) return;
    scan();
    var now = Date.now();
    if (!BEST && now - startedAtMs >= 450) {
      maybeScrollForLazyContent();
    }
    if (BEST && !isHydratingNow() && (now - startedAtMs >= 1000) && (now - lastMutationAtMs >= 650)) {
      finish();
    }
  }, 200);
  var mutCount = 0;
  var observer = new MutationObserver(function () {
    if (finished) return;
    lastMutationAtMs = Date.now();
    mutCount++;
    if (mutCount > 60) {
      observer.disconnect();
      return;
    }
    scan();
  });
  observer.observe(document, { childList: true, subtree: true, characterData: true });
  setTimeout(finish, Math.max(500, (/*JS_BUDGET_MS*/) - 400));
}
