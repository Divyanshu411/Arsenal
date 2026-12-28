// Resolves ranked product image URLs via hero DOM selectors, meta tags, JSON-LD,
// and visible product <img> fallback. Populates window.__trackupCandidateImages__.
(function () {
  var candidates = [];
  var bestByUrl = {};

  var NOISE_RX = /^(?:data:|blob:|javascript:)|\.svg(?:$|\?)|transparent-pixel|grey-pixel|1x1|sprite|spinner|loading-icon|play-button-overlay|pkmb-play-button|\/favicon|favicon\.ico/i;

  function normalizeUrl(raw) {
    var s = String(raw || '').trim();
    if (!s || NOISE_RX.test(s)) return '';
    try {
      var abs = new URL(s, location.href).href;
      if (/^https?:\/\//i.test(abs) && !NOISE_RX.test(abs)) return abs;
    } catch (_) {}
    return '';
  }

  function addCandidate(rawUrl, score) {
    var u = normalizeUrl(rawUrl);
    if (!u) return;
    if (bestByUrl[u] === undefined || score > bestByUrl[u]) {
      bestByUrl[u] = score;
    }
  }

  function parseDynamicImageAttr(raw) {
    if (!raw) return '';
    try {
      var obj = JSON.parse(raw);
      if (!obj || typeof obj !== 'object') return '';
      var best = '';
      var bestPixels = -1;
      for (var key in obj) {
        if (!Object.prototype.hasOwnProperty.call(obj, key)) continue;
        var norm = normalizeUrl(key);
        if (!norm) continue;
        var dims = obj[key];
        var pixels = (Array.isArray(dims) && dims.length >= 2)
          ? (Number(dims[0]) || 0) * (Number(dims[1]) || 0)
          : 0;
        if (pixels >= bestPixels) {
          bestPixels = pixels;
          best = norm;
        }
      }
      return best;
    } catch (_) {
      return '';
    }
  }

  function parseSrcset(raw) {
    if (!raw) return '';
    var parts = String(raw).split(',');
    var best = '';
    var bestWeight = -1;
    for (var i = 0; i < parts.length; i++) {
      var entry = parts[i].trim();
      if (!entry) continue;
      var tokens = entry.split(/\s+/);
      var candidate = normalizeUrl(tokens[0]);
      if (!candidate) continue;
      var weight = 0;
      if (tokens.length > 1) {
        var m = tokens[1].match(/^(\d+(?:\.\d+)?)(w|x)$/i);
        if (m) weight = Number(m[1]) || 0;
      }
      if (weight >= bestWeight) {
        bestWeight = weight;
        best = candidate;
      }
    }
    return best;
  }

  function resolveImgUrl(im) {
    if (!im) return '';
    var dyn = parseDynamicImageAttr(im.getAttribute('data-a-dynamic-image'));
    var directAttrs = [
      im.getAttribute('data-old-hires'),
      dyn,
      im.getAttribute('data-zoom-image'),
      im.getAttribute('data-large-image'),
      im.getAttribute('data-src'),
      im.getAttribute('data-lazy-src'),
      im.getAttribute('data-original')
    ];
    for (var i = 0; i < directAttrs.length; i++) {
      var resolved = normalizeUrl(directAttrs[i]);
      if (resolved) return resolved;
    }
    var fromSrcset = parseSrcset(im.getAttribute('data-srcset') || im.getAttribute('srcset'));
    if (fromSrcset) return fromSrcset;
    return normalizeUrl(im.currentSrc || im.getAttribute('src'));
  }

  function isInBadSection(el) {
    var cur = el;
    while (cur && cur !== document.body && cur !== document.documentElement) {
      var tag = (cur.tagName || '').toUpperCase();
      if (tag === 'HEADER' || tag === 'NAV' || tag === 'FOOTER' || tag === 'ASIDE') {
        return true;
      }
      var cls = typeof cur.className === 'string' ? cur.className : '';
      var id = cur.id || '';
      if (/sponsor|related|carousel-card|nav-logo|header-logo/i.test(cls + ' ' + id)) {
        return true;
      }
      cur = cur.parentElement;
    }
    return false;
  }

  function isHiddenEl(el, allowLanding) {
    if (!el) return true;
    var cls = typeof el.className === 'string' ? el.className : '';
    if (!allowLanding && (/\ba-hidden\b/i.test(cls) || el.getAttribute('aria-hidden') === 'true')) {
      return true;
    }
    try {
      var st = window.getComputedStyle(el);
      if (st && (st.display === 'none' || st.visibility === 'hidden' || Number(st.opacity) === 0)) {
        return true;
      }
    } catch (_) {}
    return false;
  }

  function aspectScore(rect) {
    if (!rect || rect.width <= 0 || rect.height <= 0) return 0;
    var ratio = rect.width / rect.height;
    if (ratio > 2.8 || ratio < 0.32) return -45;
    if (ratio >= 0.55 && ratio <= 1.8) return 15;
    return 0;
  }

  // 1. Explicit hero / product gallery selectors (covers Amazon mobile/desktop & major storefronts).
  var heroSelectors = [
    '#landingImage',
    '#imgBlkFront',
    '#main-image',
    '#ebooksImgBlkFront',
    'img[data-old-hires]',
    'img[data-a-dynamic-image]',
    '#image-block img',
    '#imageBlock img',
    '#imgTagWrapperId img',
    '[data-testid*="product-image" i] img',
    '[data-testid*="hero-image" i] img',
    '[class*="product-image" i] img',
    '[class*="pdp-image" i] img',
    '[class*="gallery" i] img',
    '[itemprop="image"]'
  ];
  try {
    var heroImgs = document.querySelectorAll(heroSelectors.join(', '));
    for (var hi = 0; hi < heroImgs.length; hi++) {
      var him = heroImgs[hi];
      var url = him.tagName === 'IMG'
        ? resolveImgUrl(him)
        : normalizeUrl(him.getAttribute('content') || him.getAttribute('src') || him.getAttribute('href'));
      if (!url) continue;
      if (isInBadSection(him)) continue;
      var isPriorityId = him.id === 'landingImage' || him.id === 'main-image' || him.id === 'imgBlkFront' ||
        !!him.getAttribute('data-old-hires') || !!him.getAttribute('data-a-dynamic-image');
      if (isHiddenEl(him, isPriorityId)) continue;
      var hScore = 120 + (isPriorityId ? 30 : 0);
      try {
        var hr = him.getBoundingClientRect();
        if (hr.width >= 100 && hr.height >= 100 && hr.top >= -40 && hr.top < 950) {
          hScore += 20;
        }
        hScore += aspectScore(hr);
      } catch (_) {}
      addCandidate(url, hScore);
    }
  } catch (_) {}

  // Changed for Arsenal: Amazon's own photo wins. It sits in a carousel that the
  // checks above skip, which left the Prime logo as the best picture on the page.
  var own = document.querySelector('#landingImage, #main-image, #imgBlkFront');
  if (own) addCandidate(resolveImgUrl(own), 1000);

  // 2. Meta tags.
  var metaSelectors = [
    'meta[property="og:image:secure_url"]',
    'meta[property="og:image"]',
    'meta[name="twitter:image"]',
    'meta[itemprop="image"]'
  ];
  for (var i = 0; i < metaSelectors.length; i++) {
    var m = document.querySelector(metaSelectors[i]);
    if (m) addCandidate(m.getAttribute('content') || m.getAttribute('src'), 110);
  }

  // 3. JSON-LD Product image(s), including @graph & { url } objects.
  var scripts = document.querySelectorAll('script[type="application/ld+json"]');
  for (var s = 0; s < scripts.length; s++) {
    try {
      var parsed = JSON.parse(scripts[s].textContent || '{}');
      var list = Array.isArray(parsed)
        ? parsed
        : (parsed && Array.isArray(parsed['@graph']) ? parsed['@graph'] : [parsed]);
      for (var k = 0; k < list.length; k++) {
        var item = list[k];
        if (!item || !item.image) continue;
        var imgsList = Array.isArray(item.image) ? item.image : [item.image];
        for (var li = 0; li < imgsList.length; li++) {
          var imgVal = imgsList[li];
          if (typeof imgVal === 'string') {
            addCandidate(imgVal, 105 - li);
          } else if (imgVal && typeof imgVal.url === 'string') {
            addCandidate(imgVal.url, 105 - li);
          }
        }
      }
    } catch (_) {}
  }

  // 4. General visible <img> fallback with aspect, fold, and alt-title relevance scoring.
  var h1El = document.querySelector('h1');
  var titleRef = ((h1El && h1El.textContent) || document.title || '').toLowerCase();
  var titleWords = titleRef.split(/[^a-z0-9]+/).filter(function (w) { return w.length >= 4; });

  var imgs = document.querySelectorAll('img');
  for (var idx = 0; idx < imgs.length && idx < 180; idx++) {
    var im = imgs[idx];
    if (isInBadSection(im) || isHiddenEl(im, false)) continue;
    var imUrl = resolveImgUrl(im);
    if (!imUrl) continue;
    try {
      var r = im.getBoundingClientRect();
      if (r.width < 110 || r.height < 110) continue;
      var ratio = r.width / r.height;
      if (ratio > 2.8 || ratio < 0.32) continue;

      var fScore = 40;
      if (r.top >= -40 && r.top < 900) fScore += 25;
      fScore += aspectScore(r);
      var area = r.width * r.height;
      fScore += Math.min(20, Math.round(area / 12000));

      var alt = String(im.getAttribute('alt') || '').toLowerCase();
      if (alt && titleWords.length) {
        var hits = 0;
        for (var tw = 0; tw < titleWords.length && tw < 8; tw++) {
          if (alt.indexOf(titleWords[tw]) !== -1) hits++;
        }
        if (hits >= 2) fScore += 20;
        else if (hits === 1) fScore += 10;
      }
      addCandidate(imUrl, fScore);
    } catch (_) {}
  }

  for (var uKey in bestByUrl) {
    if (Object.prototype.hasOwnProperty.call(bestByUrl, uKey)) {
      candidates.push({ url: uKey, score: bestByUrl[uKey] });
    }
  }
  candidates.sort(function (a, b) { return b.score - a.score; });

  var finalUrls = [];
  for (var ci = 0; ci < candidates.length && finalUrls.length < 12; ci++) {
    finalUrls.push(candidates[ci].url);
  }
  window.__trackupCandidateImages__ = finalUrls;
  return finalUrls.length ? finalUrls[0] : '';
})();
