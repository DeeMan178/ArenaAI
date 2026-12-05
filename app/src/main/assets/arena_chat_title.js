/* Native chat-title bridge for the Arena AI WebView. */
(function () {
  var host = (location.hostname || '').toLowerCase();
  if (host !== 'arena.ai' && !/\.arena\.ai$/.test(host)) return;
  if (window.__arenaNativeChatTitle) return;
  window.__arenaNativeChatTitle = true;

  var STYLE_ID = 'arena-native-chat-header';
  var currentHeader = null;
  var headerObserver = null;
  var rootObserver = null;
  var lastTitle = null;
  var scheduled = false;

  function hideDuplicateHeader() {
    if (document.getElementById(STYLE_ID)) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent = 'div.grid.min-h-14 { display: none !important; }';
    parent.appendChild(style);
  }

  function normalize(value) {
    var text = String(value || '').replace(/\s+/g, ' ').trim();
    if (!text) return '';

    var lower = text.toLowerCase();
    var brand = 'arena ai';
    if (lower === brand) return '';
    if (lower.endsWith(brand)) {
      var prefix = text.slice(0, -brand.length).replace(/[\s|:–—-]+$/g, '').trim();
      if (prefix) text = prefix;
    } else if (lower.startsWith(brand)) {
      var suffix = text.slice(brand.length).replace(/^[\s|:–—-]+/g, '').trim();
      if (suffix) text = suffix;
    }

    if (/^(log in|sign in|sign up|sign up for free|войти|регистрация|бесплатная регистрация)$/i.test(text)) {
      return '';
    }
    return text.length <= 120 ? text : '';
  }

  function titleFromHeader() {
    var header = document.querySelector('div.grid.min-h-14');
    if (!header) return '';

    var selector = '[data-chat-title], [data-perf-target*="title"], h1, h2, h3, [role="heading"], ' +
      '[class*="title"], [class*="truncate"], span, p, button, a, div';
    var elements = header.querySelectorAll(selector);
    var candidates = [];

    for (var i = 0; i < elements.length; i++) {
      var element = elements[i];
      if (element.closest('[aria-hidden="true"], [data-arena-role="login"], [data-arena-role="signup"]')) {
        continue;
      }

      var raw = element.getAttribute('data-chat-title') || element.textContent;
      var text = normalize(raw);
      if (!text) continue;

      var score = 0;
      if (element.hasAttribute('data-chat-title')) score += 1000;
      if (element.matches('h1, h2, h3, [role="heading"]')) score += 500;
      if (element.matches('[data-perf-target*="title"], [class*="title"], [class*="truncate"]')) score += 100;
      if (element.children.length === 0) score += 50;
      if (element.matches('button, a')) score -= 10;
      if (element.hasAttribute('data-arena-role')) score -= 100;
      candidates.push({ text: text, score: score });
    }

    candidates.sort(function (a, b) {
      return b.score - a.score || a.text.length - b.text.length;
    });
    return candidates.length ? candidates[0].text : '';
  }

  function readTitle() {
    hideDuplicateHeader();
    var title = normalize(titleFromHeader() || document.title);
    if (title === lastTitle) return;

    var bridge = window.ArenaAndroid;
    if (!bridge || typeof bridge.setChatTitle !== 'function') return;
    lastTitle = title;
    bridge.setChatTitle(title);
  }

  function scheduleRead() {
    if (scheduled) return;
    scheduled = true;
    var run = function () {
      scheduled = false;
      readTitle();
    };
    if (typeof requestAnimationFrame === 'function') requestAnimationFrame(run);
    else setTimeout(run, 16);
  }

  function observeHeader() {
    var nextHeader = document.querySelector('div.grid.min-h-14');
    if (nextHeader === currentHeader) return;

    if (headerObserver) headerObserver.disconnect();
    currentHeader = nextHeader;
    if (currentHeader) {
      headerObserver = new MutationObserver(scheduleRead);
      headerObserver.observe(currentHeader, { childList: true, subtree: true, characterData: true });
    }
    scheduleRead();
  }

  function start() {
    hideDuplicateHeader();
    observeHeader();
    if (!document.documentElement) return;

    rootObserver = new MutationObserver(function () {
      if (!currentHeader || !currentHeader.isConnected) observeHeader();
      scheduleRead();
    });
    rootObserver.observe(document.documentElement, { childList: true, subtree: true, characterData: true });
    scheduleRead();
  }

  if (document.documentElement) start();
  else document.addEventListener('DOMContentLoaded', start, { once: true });
})();
