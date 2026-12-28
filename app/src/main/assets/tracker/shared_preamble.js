// Shared DOM extraction & price analysis helpers for TrackUp.
// Runtime placeholder: /*CURRENCY_RX*/ is replaced with the longest-first RegExp literal.
var TU_CURRENCY_RX = /*CURRENCY_RX*/;

function tuEmitResult(payloadJson) {
  try {
    if (window.flutter_inappwebview && window.flutter_inappwebview.callHandler) {
      window.flutter_inappwebview.callHandler('onPriceResult', payloadJson);
      return;
    }
  } catch (_) {}
  try {
    if (window.PriceBridge && typeof window.PriceBridge.onPriceResult === 'function') {
      window.PriceBridge.onPriceResult(payloadJson);
    }
  } catch (_) {}
}

function tuEmitSelected(configJson) {
  window.__trackupPickedConfig__ = configJson;
  try {
    if (window.flutter_inappwebview && window.flutter_inappwebview.callHandler) {
      window.flutter_inappwebview.callHandler('onPriceSelected', configJson);
      return;
    }
  } catch (_) {}
  try {
    if (window.PriceTracker && typeof window.PriceTracker.onPriceSelected === 'function') {
      window.PriceTracker.onPriceSelected(configJson);
    }
  } catch (_) {}
}

function tuCurrencySymbol(text) {
  var s = String(text || '');
  for (var guard = 0; guard < 12; guard++) {
    var m = s.match(TU_CURRENCY_RX);
    if (!m) return '';
    var sym = m[0];
    var at = m.index;
    var before = at > 0 ? s.charAt(at - 1) : '';
    var after = s.charAt(at + sym.length);
    var lettersOnly = /^[A-Za-z]+$/.test(sym);
    if (!lettersOnly || (!/[A-Za-z]/.test(before) && !/[A-Za-z]/.test(after))) {
      return sym;
    }
    s = s.slice(at + sym.length);
  }
  return '';
}

function tuCurrencyMarked(text, at, len) {
  var before = text.slice(Math.max(0, at - 14), at);
  var after = text.slice(at + len, at + len + 10);
  if (tuCurrencySymbol(before)) return true;
  if (tuCurrencySymbol(after)) return true;
  return !!tuCurrencySymbol(text.slice(at, at + len));
}

function tuStoredText(text) {
  var s = String(text || '').replace(/\s+/g, ' ').trim();
  if (s.length <= 300) return s;
  var cut = s.slice(0, 300);
  var trimmed = cut.replace(/[\d.,\s]+$/, '');
  return trimmed.length > 0 ? trimmed : cut;
}

function tuCssEsc(s) {
  try {
    if (window.CSS && CSS.escape) return CSS.escape(s);
    return String(s).replace(/([^A-Za-z0-9_-])/g, '\\$1');
  } catch (_) {
    return '';
  }
}

function tuClass(el) {
  return el && typeof el.className === 'string' ? el.className : '';
}

var TU_OLD_PRICE_RX = new RegExp(
  '(old|was|original|regular|compare|list|strike|del|mrp)[-_ ]?(at[-_ ])?(price|amount|cost)' +
  '|(price|amount|cost)[-_ ]{0,2}(old|was|original|regular|compare|strike|del|mrp)' +
  '|line[-_]?through|strike[-_]?through',
  'i'
);

function tuIsSrOnly(el) {
  if (/screen-reader|sr-only|visually-hidden|a-offscreen/i.test(tuClass(el))) return true;
  try {
    var r = el.getBoundingClientRect();
    if (r.width > 2 || r.height > 2) return false;
    var s = window.getComputedStyle(el);
    if (s.display === 'contents') return false;
    return s.position === 'absolute' || s.position === 'fixed' ||
      s.overflow === 'hidden' ||
      (s.clip && s.clip !== 'auto') ||
      (s.clipPath && s.clipPath !== 'none');
  } catch (_) {
    return false;
  }
}

function tuIsVisible(el) {
  if (!el || el.nodeType !== 1) return false;
  if (tuIsSrOnly(el)) return false;
  try {
    var s = window.getComputedStyle(el);
    if (s.display === 'none' || s.visibility === 'hidden' || Number(s.opacity) === 0) {
      return false;
    }
    var vw = window.innerWidth || (document.documentElement && document.documentElement.clientWidth) || 0;
    if (vw === 0) return true;
    var r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  } catch (_) {
    return false;
  }
}

function tuStruckSelf(el) {
  if (!el || el.nodeType !== 1) return false;
  var t = el.tagName;
  if (t === 'DEL' || t === 'S' || t === 'STRIKE') return true;
  if (TU_OLD_PRICE_RX.test(tuClass(el))) return true;
  try {
    var s = window.getComputedStyle(el);
    var d = String(s.textDecorationLine || s.textDecoration || '');
    if (d.indexOf('line-through') !== -1) return true;
  } catch (_) {}
  return false;
}

function tuIsStruck(el) {
  var cur = el;
  for (var i = 0; i < 4 && cur && cur.nodeType === 1; i++, cur = cur.parentElement) {
    if (tuStruckSelf(cur)) return true;
  }
  return false;
}

function tuSaleText(el) {
  if (!el) return '';
  if (tuStruckSelf(el) || tuIsSrOnly(el)) return '';
  if (!el.childNodes || el.childNodes.length === 0) {
    return (el.textContent || '').trim();
  }
  var out = [];
  for (var i = 0; i < el.childNodes.length; i++) {
    var n = el.childNodes[i];
    if (n.nodeType === 3) {
      var tv = (n.nodeValue || '').trim();
      if (tv) out.push(tv);
    } else if (n.nodeType === 1) {
      var st = tuSaleText(n);
      if (st) out.push(st);
    }
  }
  return out.join(' ').replace(/\s+/g, ' ').replace(/(\d)\s+\.\s+(\d{1,2})\b/g, '$1.$2').trim();
}

function tuSiblingCents(el, text) {
  var base = String(text || '').trim();
  if (!base || /[.,]\d{1,2}$/.test(base) || !el || !el.nextElementSibling) return base;
  try {
    var sib = (el.nextElementSibling.textContent || '').trim();
    if (/^\d{2}$/.test(sib)) {
      // Changed for Arsenal: Amazon's pounds end in their own point ("29." then "99").
      return base.replace(/\s*[.,]$/, '') + '.' + sib;
    }
  } catch (_) {}
  return base;
}

var TU_UNIT_AFTER_RX = /^[\s\u00A0]*(?:%|percent\b|off\b|ratings?\b|reviews?\b|stars?\b|left\b|sold\b|bought\b|(?:\/|per\b)[\s\u00A0]*\d*[\s\u00A0]*(?:g|gm|gms|gram|grams|kg|mg|ml|l|ltr|litre|litres|liter|liters|oz|fl[\s.]*oz|lb|lbs|count|ct|unit|units|item|items|piece|pieces|pc|pcs|sheet|sheets|wash|washes|load|loads|tablet|tablets|capsule|capsules|mo|month|months|wk|week|yr|year)\b)/i;
var TU_SAVINGS_BEFORE_RX = /(?:you\s+save|save|saving|discount|mrp|was|regular|list)\s*[:\-]?\s*$/i;

function tuIsUnitPrice(text, end) {
  return TU_UNIT_AFTER_RX.test(String(text || '').slice(end, end + 28));
}

function tuPriceRx() {
  return /\d{1,3}(?:['’]\d{3})+(?:[.,]\d{1,2})?|\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d{1,3}(?:,\d{2,3})+(?:\.\d{1,3})?|\d{1,3}(?:[\s\u00A0\u202F]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,3})?/g;
}

function tuPriceTokens(text) {
  var s = String(text || '');
  var rx = tuPriceRx();
  var out = [];
  var m;
  while ((m = rx.exec(s))) {
    var before = s.slice(Math.max(0, m.index - 24), m.index);
    var unit = tuIsUnitPrice(s, m.index + m[0].length);
    if (unit) continue;
    var cleanBefore = before.replace(TU_CURRENCY_ALL_RX, '').trim();
    var savings = TU_SAVINGS_BEFORE_RX.test(cleanBefore);
    out.push({
      raw: m[0],
      at: m.index,
      marked: tuCurrencyMarked(s, m.index, m[0].length),
      unit: false,
      savings: savings
    });
  }
  return out;
}

function tuPriceToken(text) {
  var all = tuPriceTokens(text);
  for (var i = 0; i < all.length; i++) {
    if (all[i].marked && !all[i].savings) return all[i].raw;
  }
  for (var j = 0; j < all.length; j++) {
    if (!all[j].savings) return all[j].raw;
  }
  return all.length ? all[0].raw : '';
}

function tuParsePrice(raw) {
  if (raw === null || raw === undefined) return NaN;
  var s = tuPriceToken(raw).replace(/[\s'’\u00A0\u202F]+/g, '');
  if (!s) return NaN;
  while (s.length && (s.charAt(s.length - 1) === '.' || s.charAt(s.length - 1) === ',')) {
    s = s.substring(0, s.length - 1);
  }
  var lastDot = s.lastIndexOf('.');
  var lastComma = s.lastIndexOf(',');
  var norm;
  if (lastDot < 0 && lastComma < 0) {
    norm = s;
  } else if (lastDot < 0) {
    norm = (s.length - lastComma - 1) <= 2
      ? s.replace(/,/g, '.').replace(/\.(?=.*\.)/g, '')
      : s.replace(/,/g, '');
  } else if (lastComma < 0) {
    norm = (s.length - lastDot - 1) <= 2
      ? s.replace(/\.(?=.*\.)/g, '')
      : s.replace(/\./g, '');
  } else if (lastDot > lastComma) {
    norm = s.replace(/,/g, '');
  } else {
    norm = s.replace(/\./g, '').replace(',', '.');
  }
  var n = parseFloat(norm);
  return isFinite(n) ? n : NaN;
}

var TU_CURRENCY_ALL_RX = new RegExp(TU_CURRENCY_RX.source, 'g');

function tuUnitBeside(node, raw) {
  var value = tuParsePrice(raw);
  if (!isFinite(value)) return false;
  for (var a = node && node.parentElement, i = 0; a && i < 3; i++, a = a.parentElement) {
    var t = a.textContent || '';
    if (t.length > 600) break;
    var rx = tuPriceRx();
    var from = 0;
    var m;
    while ((m = rx.exec(t))) {
      var gap = t.slice(from, m.index).replace(TU_CURRENCY_ALL_RX, '');
      if (!/^[\s\u00A0(]*$/.test(gap) || tuParsePrice(m[0]) !== value) break;
      from = m.index + m[0].length;
      var u = TU_UNIT_AFTER_RX.exec(t.slice(from));
      if (u) {
        if (/^[\s\u00A0)]*$/.test(t.slice(from + u[0].length))) return true;
        break;
      }
    }
  }
  return false;
}

function tuInOtherProductBlock(el) {
  var badAttr = function (s) {
    return /sponsor|sponsored|related|carousel|p13n|recommend|ad_|ads_|adBanner/i.test(s || '');
  };
  try {
    if (el.closest(
      '[role="complementary"],aside,[aria-label*="sponsor" i],[data-ad],[data-sponsored],' +
      '[class*="sponsor" i],[id*="sponsor" i],[class*="related" i],[id*="related" i],' +
      '[class*="carousel" i],[id*="carousel" i],[data-component-type*="sponsored"]'
    )) return true;
  } catch (_) {}
  var p = el;
  for (var i = 0; i < 5 && p; i++, p = p.parentElement) {
    var cls = typeof p.className === 'string' ? p.className : (p.getAttribute && p.getAttribute('class')) || '';
    if (badAttr(p.id || '') || badAttr(cls)) return true;
  }
  return false;
}

function tuInForeignProductLink(el) {
  try {
    var a = el.closest && el.closest('a[href]');
    if (!a) return false;
    var href = a.getAttribute('href') || '';
    if (!href || href.charAt(0) === '#') return false;
    var u = new URL(href, location.href);
    if (u.origin !== location.origin) return true;
    return u.pathname !== location.pathname;
  } catch (_) {
    return false;
  }
}

var TU_CHOICE = '[role="radio"],[role="option"],[role="tab"],[role="menuitemradio"],input[type="radio"]';

function tuChoiceState(c) {
  var s = c.getAttribute('aria-checked');
  if (s === null) s = c.getAttribute('aria-selected');
  if (s === null && c.tagName === 'INPUT') s = c.checked ? 'true' : 'false';
  return s;
}

var TU_CHOICE_IDX = null;
function tuChoiceIdx() {
  if (TU_CHOICE_IDX) return TU_CHOICE_IDX;
  var count = new Map();
  var first = new Map();
  var all = document.querySelectorAll(TU_CHOICE);
  for (var i = 0; i < all.length; i++) {
    for (var a = all[i].parentElement; a; a = a.parentElement) {
      count.set(a, (count.get(a) || 0) + 1);
      if (!first.has(a)) first.set(a, all[i]);
    }
  }
  TU_CHOICE_IDX = { count: count, first: first };
  Promise.resolve().then(function () { TU_CHOICE_IDX = null; });
  return TU_CHOICE_IDX;
}

function tuInUnselectedOption(el) {
  try {
    var opt = null;
    var control = null;
    var own = el.closest && el.closest(TU_CHOICE);
    if (own && tuChoiceState(own) === null) own = null;
    if (own) {
      opt = own;
      control = own;
    }
    var idx = control ? null : tuChoiceIdx();
    for (var a = el, i = 0; !control && a && i < 10; i++, a = a.parentElement) {
      var n = idx.count.get(a) || 0;
      if (n === 1) {
        opt = a;
        control = idx.first.get(a);
      } else if (n > 1) {
        return false;
      }
    }
    if (!control || tuChoiceState(control) !== 'false') return false;
    var group = opt.parentElement;
    for (var j = 0; j < 4 && group; j++, group = group.parentElement) {
      var peers = group.querySelectorAll(TU_CHOICE);
      for (var k = 0; k < peers.length; k++) {
        if (!opt.contains(peers[k]) && tuChoiceState(peers[k]) === 'true') return true;
      }
    }
    return false;
  } catch (_) {
    return false;
  }
}

function tuDeepestOwner(el, needle) {
  var cur = el;
  for (var i = 0; i < 12 && cur && cur.children; i++) {
    var kids = Array.prototype.filter.call(cur.children, function (c) {
      return (c.textContent || '').indexOf(needle) !== -1;
    });
    var vis = kids.filter(function (c) { return !tuIsSrOnly(c); });
    if (vis.length) kids = vis;
    if (kids.length !== 1) break;
    cur = kids[0];
  }
  return cur;
}

function tuResolveLocator(path) {
  if (!path) return null;
  if (/^(\/[A-Za-z][A-Za-z0-9-]*\[\d+\])+$/.test(path)) {
    var el = document;
    var steps = path.split('/');
    for (var i = 1; i < steps.length; i++) {
      var m = steps[i].match(/^([A-Za-z][A-Za-z0-9-]*)\[(\d+)\]$/);
      var next = el.children ? el.children[Number(m[2]) - 1] : null;
      if (!next || next.tagName.toUpperCase() !== m[1].toUpperCase()) return null;
      el = next;
    }
    return el;
  }
  var real = path.indexOf('\\"') !== -1 ? path.replace(/\\"/g, '"') : path;
  try {
    return document.evaluate(real, document, null, XPathResult.FIRST_ORDERED_NODE_TYPE, null).singleNodeValue;
  } catch (_) {
    return null;
  }
}

function tuBuildXPath(el) {
  if (!el || el.nodeType !== 1) return '';
  if (el.id) return '//*[@id="' + el.id.replace(/"/g, '\\"') + '"]';
  var parts = [];
  var cur = el;
  while (cur && cur.nodeType === 1 && cur !== document) {
    var parent = cur.parentElement;
    if (!parent) {
      parts.unshift('/' + cur.tagName + '[1]');
      break;
    }
    var idx = 1;
    for (var i = 0; i < parent.children.length; i++) {
      if (parent.children[i] === cur) {
        idx = i + 1;
        break;
      }
    }
    parts.unshift('/' + cur.tagName + '[' + idx + ']');
    cur = parent;
  }
  return parts.join('');
}

function tuIsVolatileClass(c) {
  if (!c) return true;
  if (/^(?:css|sc|jsx|tw|pr|box|style|emotion)-[a-z0-9]{4,}$/i.test(c)) return true;
  if (/(?:^|[-_])[0-9a-f]{6,}$/i.test(c)) return true;
  if (/^_[A-Za-z0-9]{5,}$/.test(c)) return true;
  return false;
}

function tuQueryAllDeep(root, selector) {
  var results = [];
  if (!root || !selector) return results;
  var roots = [root];
  var seen = [];
  for (var r = 0; r < roots.length && r < 40; r++) {
    var curRoot = roots[r];
    if (!curRoot || seen.indexOf(curRoot) !== -1) continue;
    seen.push(curRoot);
    try {
      var list = curRoot.querySelectorAll(selector);
      for (var i = 0; i < list.length; i++) {
        results.push(list[i]);
      }
      var all = curRoot.querySelectorAll('*');
      for (var j = 0; j < all.length && roots.length < 40; j++) {
        if (all[j].shadowRoot) {
          roots.push(all[j].shadowRoot);
        }
      }
    } catch (_) {}
  }
  return results;
}

function tuWalkParentOrHost(el) {
  if (!el) return null;
  if (el.parentElement) return el.parentElement;
  if (el.parentNode && el.parentNode.nodeType === 11 && el.parentNode.host) {
    return el.parentNode.host;
  }
  return null;
}

function tuBuildCssSelectors(el) {
  var selectors = [];
  if (!el || el.nodeType !== 1) return selectors;
  if (el.id) selectors.push('#' + tuCssEsc(el.id));

  var attrs = ['data-testid', 'data-test', 'itemprop', 'data-price', 'name'];
  for (var i = 0; i < attrs.length; i++) {
    var aVal = el.getAttribute(attrs[i]);
    if (aVal) selectors.push(el.tagName.toLowerCase() + '[' + attrs[i] + '="' + aVal.replace(/"/g, '\\"') + '"]');
  }

  var cls = tuClass(el).trim().split(/\s+/).filter(Boolean);
  var stableCls = cls.filter(function (c) { return !tuIsVolatileClass(c); });
  if (stableCls.length) {
    var stableSel = stableCls.slice(0, 3).map(function (c) { return '.' + tuCssEsc(c); }).join('');
    if (stableSel) selectors.push(el.tagName.toLowerCase() + stableSel);
    for (var sc = 0; sc < stableCls.length && sc < 2; sc++) {
      selectors.push('.' + tuCssEsc(stableCls[sc]));
    }
  } else if (cls.length) {
    var clsSel = cls.slice(0, 3).map(function (c) { return '.' + tuCssEsc(c); }).join('');
    if (clsSel) selectors.push(el.tagName.toLowerCase() + clsSel);
  }

  var chain = [];
  var cur = el;
  for (var depth = 0; depth < 4 && cur && cur.nodeType === 1 && cur.tagName !== 'BODY'; depth++, cur = cur.parentElement) {
    if (cur.id) {
      chain.unshift('#' + tuCssEsc(cur.id));
      break;
    }
    var curAttrs = ['data-testid', 'itemprop'];
    var curStep = cur.tagName.toLowerCase();
    var addedAttr = false;
    for (var ca = 0; ca < curAttrs.length; ca++) {
      var av = cur.getAttribute(curAttrs[ca]);
      if (av) {
        curStep += '[' + curAttrs[ca] + '="' + av.replace(/"/g, '\\"') + '"]';
        addedAttr = true;
        break;
      }
    }
    if (!addedAttr) {
      var curCls = tuClass(cur).trim().split(/\s+/).filter(function (c) { return !tuIsVolatileClass(c); });
      if (curCls.length) {
        curStep += '.' + tuCssEsc(curCls[0]);
      }
    }
    chain.unshift(curStep);
  }
  if (chain.length) selectors.push(chain.join(' > '));

  var dedup = [];
  for (var j = 0; j < selectors.length; j++) {
    if (selectors[j] && dedup.indexOf(selectors[j]) === -1) dedup.push(selectors[j]);
  }
  return dedup;
}

function tuReadJsonLd() {
  try {
    var scripts = document.querySelectorAll('script[type="application/ld+json"]');
    for (var sIdx = 0; sIdx < scripts.length; sIdx++) {
      var parsed;
      try {
        parsed = JSON.parse(scripts[sIdx].textContent || '{}');
      } catch (_) {
        continue;
      }
      var items = Array.isArray(parsed)
        ? parsed
        : (parsed && Array.isArray(parsed['@graph']) ? parsed['@graph'] : [parsed]);
      for (var i = 0; i < items.length; i++) {
        var it = items[i];
        if (!it) continue;
        var typeVal = it['@type'];
        var isProduct = typeVal === 'Product' || (Array.isArray(typeVal) && typeVal.indexOf('Product') !== -1);
        if (!isProduct || !it.offers || typeof it.offers !== 'object') continue;
        var offers = Array.isArray(it.offers) ? it.offers : [it.offers];
        for (var k = 0; k < offers.length; k++) {
          var ofr = offers[k];
          if (!ofr) continue;
          var price = ofr.price || (ofr.priceSpecification && ofr.priceSpecification.price) || ofr.lowPrice;
          if (!price && price !== 0) continue;
          return {
            price: String(price),
            currency: String(ofr.priceCurrency || (ofr.priceSpecification && ofr.priceSpecification.priceCurrency) || ''),
            availability: String(ofr.availability || '')
          };
        }
      }
    }
  } catch (_) {}

  try {
    var ogAmount = document.querySelector('meta[property="product:price:amount"], meta[property="og:price:amount"], meta[itemprop="price"]');
    var ogCurrency = document.querySelector('meta[property="product:price:currency"], meta[property="og:price:currency"], meta[itemprop="priceCurrency"]');
    var rawMeta = ogAmount ? (ogAmount.getAttribute('content') || ogAmount.textContent || '') : '';
    if (rawMeta && tuParsePrice(rawMeta) > 0) {
      return {
        price: rawMeta.trim(),
        currency: ogCurrency ? (ogCurrency.getAttribute('content') || '').trim() : '',
        availability: ''
      };
    }
  } catch (_) {}
  return null;
}

function tuChallenge() {
  var form = document.querySelector('form[action*="validateCaptcha"]');
  if (!form) return null;
  var needsHuman = !!form.querySelector('#captchacharacters, img[src*="captcha"]');
  return { form: form, needsHuman: needsHuman };
}

function tuDetectCurrencyCode(rawText, pageUrl) {
  var text = String(rawText || '');
  var host = '';
  try {
    host = (pageUrl ? new URL(pageUrl).hostname : location.hostname || '').toLowerCase();
  } catch (_) {}

  var exact = [
    ['AU$', 'AUD'], ['CA$', 'CAD'], ['NZ$', 'NZD'], ['HK$', 'HKD'],
    ['SG$', 'SGD'], ['MX$', 'MXN'], ['NT$', 'TWD'], ['US$', 'USD'],
    ['A$', 'AUD'], ['C$', 'CAD'], ['S$', 'SGD'], ['R$', 'BRL'],
    ['₹', 'INR'], ['€', 'EUR'], ['£', 'GBP'], ['₩', 'KRW'],
    ['₺', 'TRY'], ['₽', 'RUB'], ['₫', 'VND'], ['₱', 'PHP'],
    ['฿', 'THB'], ['zł', 'PLN'], ['CHF', 'CHF'], ['AED', 'AED'],
    ['SAR', 'SAR'], ['PKR', 'PKR'], ['INR', 'INR'], ['EUR', 'EUR'],
    ['GBP', 'GBP'], ['USD', 'USD'], ['JPY', 'JPY'], ['CNY', 'CNY']
  ];
  for (var i = 0; i < exact.length; i++) {
    if (text.indexOf(exact[i][0]) !== -1) return exact[i][1];
  }
  if (/(?:^|\s)Rs\.?(?=\s|\d)/i.test(text)) {
    return /\.pk$/i.test(host) ? 'PKR' : 'INR';
  }
  if (text.indexOf('¥') !== -1 || text.indexOf('￥') !== -1) {
    return /\.cn$/i.test(host) ? 'CNY' : 'JPY';
  }
  if (text.indexOf('$') !== -1) {
    if (/\.ca$/i.test(host)) return 'CAD';
    if (/\.au$/i.test(host)) return 'AUD';
    if (/\.sg$/i.test(host)) return 'SGD';
    if (/\.mx$/i.test(host)) return 'MXN';
    return 'USD';
  }
  if (/\.(?:in)$/i.test(host) || /(?:flipkart\.com|myntra\.com|amazon\.in|croma\.com|nykaa\.com)$/i.test(host)) return 'INR';
  if (/\.uk$/i.test(host)) return 'GBP';
  if (/\.(?:de|fr|it|es|nl|be|at|ie)$/i.test(host)) return 'EUR';
  if (/\.jp$/i.test(host)) return 'JPY';
  if (/\.ca$/i.test(host)) return 'CAD';
  if (/\.au$/i.test(host)) return 'AUD';
  return '';
}

function tuCleanProductTitle(raw) {
  var s = String(raw || '').replace(/\s+/g, ' ').trim();
  s = s.replace(/\s*[:|\-–—]\s*(?:Buy\s+Online.*|Amazon(?:\.[a-z.]+)?|Flipkart(?:\.com)?|Walmart(?:\.com)?|Best\s*Buy|Target|eBay|Myntra|Croma)\s*$/i, '').trim();
  return s;
}

function tuIsInsideChrome(el) {
  var cur = el;
  while (cur && cur !== document.body && cur !== document.documentElement) {
    var tag = (cur.tagName || '').toUpperCase();
    if (tag === 'HEADER' || tag === 'NAV' || tag === 'FOOTER' || tag === 'ASIDE') {
      return true;
    }
    var role = cur.getAttribute ? (cur.getAttribute('role') || '').toLowerCase() : '';
    if (role === 'banner' || role === 'navigation' || role === 'contentinfo') {
      return true;
    }
    var cls = typeof tuClass === 'function' ? tuClass(cur) : (cur.className || '');
    if (/(?:breadcrumb|navbar|site-header|site-footer|header-logo)/i.test(String(cls))) {
      return true;
    }
    cur = cur.parentElement;
  }
  return false;
}

function tuIsValidTitleText(text) {
  var s = String(text || '').replace(/\s+/g, ' ').trim();
  if (s.length < 2 || s.length > 220) return false;
  if (/^[\s₹$€£¥₩.,0-9%+\-–—★☆()\/]+$/.test(s)) return false;
  if (/^(?:[₹$€£¥₩]|rs\.?|inr|usd|eur|gbp)\s*[\d,.\s]+$/i.test(s)) return false;
  if (/^(?:buy now|add to cart|out of stock|in stock|free delivery|sold out|reviews?|\d+%?\s*off)$/i.test(s)) {
    return false;
  }
  return true;
}

function tuIsVisibleTitleEl(el) {
  if (!el || tuIsInsideChrome(el)) return false;
  try {
    var style = window.getComputedStyle ? window.getComputedStyle(el) : null;
    if (style && (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0')) {
      return false;
    }
    if (el.getBoundingClientRect) {
      var rect = el.getBoundingClientRect();
      if (!(rect.width > 0 && rect.height > 0)) return false;
    }
  } catch (_) {}
  return true;
}

function tuExtractProductTitleNear(el) {
  if (!el) return '';
  var primarySel = '#productTitle, [data-testid*="product-title" i], [data-testid*="productTitle" i], [itemprop="name"], h1, [class*="product-title" i], [class*="product_title" i], [class*="productTitle" i], [class*="pdp-title" i], [class*="item-title" i], [class*="shadow-title" i]';
  var secondarySel = 'h2, h3, .nm, [class*="prod-name" i], [class*="product-name" i], [class*="item-name" i], [class*="card-title" i]';
  var cur = el.parentNode && el.parentNode.nodeType === 11 ? el.parentNode : el;
  for (var depth = 0; depth < 8 && cur && cur !== document.body && cur !== document.documentElement; depth++, cur = tuWalkParentOrHost(cur)) {
    try {
      var primaryList = tuQueryAllDeep(cur, primarySel);
      for (var i = 0; i < primaryList.length; i++) {
        var cand = primaryList[i];
        if ((cand.tagName || '').toUpperCase() === 'META') continue;
        if (tuIsVisibleTitleEl(cand) && tuIsValidTitleText(cand.textContent)) {
          return tuCleanProductTitle(cand.textContent);
        }
      }
      var secondaryList = tuQueryAllDeep(cur, secondarySel);
      for (var j = 0; j < secondaryList.length; j++) {
        var sec = secondaryList[j];
        if ((sec.tagName || '').toUpperCase() === 'META') continue;
        if (tuIsVisibleTitleEl(sec) && tuIsValidTitleText(sec.textContent)) {
          return tuCleanProductTitle(sec.textContent);
        }
      }
    } catch (_) {}
  }
  return '';
}

function tuExtractPageMetadata() {
  var title = '';
  var imageUrl = '';
  var logoUrl = '';
  var currencyCode = '';

  try {
    var ld = tuReadJsonLd();
    var ldCurr = ld && (ld.currency || ld.priceCurrency);
    if (ldCurr) currencyCode = String(ldCurr).toUpperCase();
  } catch (_) {}

  var scripts = document.querySelectorAll('script[type="application/ld+json"]');
  for (var s = 0; s < scripts.length; s++) {
    try {
      var parsed = JSON.parse(scripts[s].textContent || '{}');
      var list = Array.isArray(parsed) ? parsed : (parsed && Array.isArray(parsed['@graph']) ? parsed['@graph'] : [parsed]);
      for (var k = 0; k < list.length; k++) {
        var item = list[k];
        if (!item) continue;
        if (!title && item.name && /product/i.test(String(item['@type'] || ''))) {
          var ldName = String(item.name).trim();
          if (tuIsValidTitleText(ldName)) title = ldName;
        }
        if (!imageUrl && item.image) {
          var img = Array.isArray(item.image) ? item.image[0] : item.image;
          if (typeof img === 'string') imageUrl = img;
          else if (img && img.url) imageUrl = String(img.url);
        }
      }
    } catch (_) {}
  }

  if (!title) {
    try {
      var explicitEls = tuQueryAllDeep(document, '#productTitle, [data-testid*="product-title" i], [data-testid*="productTitle" i], [itemprop="name"], [class*="product-title" i], [class*="product_title" i], [class*="productTitle" i], [class*="pdp-title" i], [class*="shadow-title" i]');
      for (var e = 0; e < explicitEls.length; e++) {
        var el = explicitEls[e];
        if ((el.tagName || '').toUpperCase() === 'META') continue;
        if (tuIsVisibleTitleEl(el) && tuIsValidTitleText(el.textContent)) {
          title = el.textContent;
          break;
        }
      }
    } catch (_) {}
  }
  if (!title) {
    var h1List = tuQueryAllDeep(document, 'h1');
    for (var h = 0; h < h1List.length; h++) {
      var h1 = h1List[h];
      if (!tuIsInsideChrome(h1) && tuIsVisibleTitleEl(h1) && tuIsValidTitleText(h1.textContent)) {
        title = h1.textContent;
        break;
      }
    }
  }
  if (!title) {
    var ogT = document.querySelector('meta[property="og:title"]');
    if (ogT) title = (ogT.getAttribute('content') || '').trim();
  }
  if (!title) {
    var twT = document.querySelector('meta[name="twitter:title"]');
    if (twT) title = (twT.getAttribute('content') || '').trim();
  }
  if (!title) {
    title = (document.title || '').replace(/\s+/g, ' ').trim();
  }
  title = tuCleanProductTitle(title);

  if (!imageUrl) {
    var metaImg = document.querySelector('meta[property="og:image:secure_url"], meta[property="og:image"], meta[name="twitter:image"]');
    if (metaImg) imageUrl = (metaImg.getAttribute('content') || '').trim();
  }

  var logoEl = document.querySelector('link[rel="apple-touch-icon"], link[rel="icon"], link[rel="shortcut icon"]');
  if (logoEl && logoEl.getAttribute('href')) {
    try {
      logoUrl = new URL(logoEl.getAttribute('href'), location.href).href;
    } catch (_) {}
  } else {
    try {
      logoUrl = location.origin + '/favicon.ico';
    } catch (_) {}
  }

  if (!currencyCode) {
    var bodyText = document.body ? (document.body.innerText || document.body.textContent || '') : '';
    currencyCode = tuDetectCurrencyCode(bodyText.slice(0, 1500), location.href);
  }

  return {
    title: title,
    imageUrl: imageUrl,
    logoUrl: logoUrl,
    currencyCode: currencyCode
  };
}

function tuBuildPriceConfig(el, confidenceScore) {
  var rawText = tuSiblingCents(el, tuSaleText(el) || (el.textContent || '').trim());
  var token = tuPriceToken(rawText) || rawText;
  var parsed = tuParsePrice(token);
  var sym = tuCurrencySymbol(rawText);
  var detectedCurrency = tuDetectCurrencyCode(rawText, location.href);
  var cleanOriginal = sym ? (sym + ' ' + token).trim() : token;
  var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : { top: 0, left: 0, width: 0, height: 0 };
  var style = {};
  try {
    style = window.getComputedStyle(el);
  } catch (_) {}

  var ancestorClasses = [];
  var containerSelector = '';
  var cur = el.parentElement;
  for (var i = 0; i < 4 && cur; i++, cur = cur.parentElement) {
    var c = tuClass(cur).trim();
    if (c) {
      var firstCls = c.split(/\s+/)[0];
      if (!containerSelector && /price|buy|offer|product/i.test(c)) {
        containerSelector = cur.tagName.toLowerCase() + '.' + tuCssEsc(firstCls);
      }
      ancestorClasses.push(firstCls);
    }
  }

  var nearbyText = '';
  try {
    nearbyText = tuStoredText((el.parentElement && el.parentElement.textContent) || '').slice(0, 80);
  } catch (_) {}
  var nearbyProductTitle = '';
  try {
    nearbyProductTitle = tuExtractProductTitleNear(el);
  } catch (_) {}

  var vh = Math.max(window.innerHeight || 915, 1);
  return {
    elementXPath: tuBuildXPath(el),
    cssSelectors: tuBuildCssSelectors(el),
    textSignature: tuStoredText(cleanOriginal).slice(0, 50),
    positionHash: Math.round(rect.top) + '|' + Math.round(rect.left) + '|' + Math.round(rect.width) + '|' + Math.round(rect.height),
    pricePattern: '',
    contextElements: {
      nearbyLabels: nearbyText,
      containerSelector: containerSelector,
      ancestorClasses: ancestorClasses.join('|'),
      currencySymbol: sym,
      currencyCode: detectedCurrency,
      confidence: String(typeof confidenceScore === 'number' ? confidenceScore : 75),
      isStrikethrough: String(tuIsStruck(el)),
      relativeTop: (rect.top / vh).toFixed(3),
      elementTag: el.tagName,
      productTitle: nearbyProductTitle
    },
    originalPriceText: cleanOriginal,
    positionTop: Math.round(rect.top),
    positionLeft: Math.round(rect.left),
    fontSize: parseFloat(style.fontSize) || 14,
    fontWeight: parseInt(style.fontWeight, 10) || 400,
    color: String(style.color || ''),
    price: isFinite(parsed) ? String(parsed) : token
  };
}
