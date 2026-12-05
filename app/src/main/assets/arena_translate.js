/*
 * Перевод интерфейса сайта Arena AI на русский (выполняется внутри WebView).
 *
 * Заменяются только точные совпадения строк из словаря: кнопки, меню, заголовки, подсказки.
 * Сообщения чатов не трогаются: отдельные слова переводятся лишь в элементах управления,
 * а код, поля ввода и списки моделей пропускаются. Сайт работает как обычно — при любой
 * ошибке перевод просто отключается.
 */
(function () {
  if (window.__arenaRuTranslator) return;
  window.__arenaRuTranslator = true;

  var DICT = /*__ARENA_DICT__*/null;
  if (!DICT) return;

  var SKIP_TAGS = {
    SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, TEXTAREA: 1, INPUT: 1, SELECT: 1, OPTION: 1,
    CODE: 1, PRE: 1, SVG: 1, CANVAS: 1, IFRAME: 1
  };
  var CONTROL_TAGS = {
    BUTTON: 1, A: 1, LABEL: 1, TH: 1, SUMMARY: 1, LEGEND: 1, CAPTION: 1,
    H1: 1, H2: 1, H3: 1, H4: 1, H5: 1, H6: 1
  };
  var CONTROL_ROLES = {
    button: 1, link: 1, tab: 1, menuitem: 1, option: 1, columnheader: 1,
    rowheader: 1, heading: 1, checkbox: 1, radio: 1, switch: 1
  };
  var ATTRS = ['placeholder', 'title', 'aria-label', 'alt'];

  function split(text) {
    var parts = /^(\s*)([\s\S]*?)(\s*)$/.exec(text);
    return parts ? [parts[1], parts[2], parts[3]] : ['', text, ''];
  }

  function isControl(el) {
    if (!el || el.nodeType !== 1) return false;
    if (CONTROL_TAGS[el.tagName]) return true;
    var role = el.getAttribute ? el.getAttribute('role') : null;
    return !!(role && CONTROL_ROLES[role.toLowerCase()]);
  }

  function hasControlAncestor(el) {
    for (var node = el; node && node.nodeType === 1; node = node.parentNode) {
      if (isControl(node)) return true;
    }
    return false;
  }

  function lookup(key, inControl) {
    var value = DICT[key];
    if (value === undefined) return null;
    // Отдельные слова — только в кнопках, ссылках и заголовках, чтобы не переводить сообщения.
    if (!inControl && key.indexOf(' ') < 0) return null;
    return value;
  }

  function translateText(node) {
    var parts = split(node.nodeValue || '');
    var value = DICT[parts[1]];
    if (value === undefined) return;
    if (parts[1].indexOf(' ') < 0 && !hasControlAncestor(node.parentNode)) return;
    var next = parts[0] + value + parts[2];
    if (next !== node.nodeValue) node.nodeValue = next;
  }

  function translateAttributes(el) {
    for (var i = 0; i < ATTRS.length; i++) {
      var name = ATTRS[i];
      if (!el.hasAttribute(name)) continue;
      var raw = el.getAttribute(name) || '';
      var parts = split(raw);
      var value = lookup(parts[1], true);
      if (value === null) continue;
      var next = parts[0] + value + parts[2];
      if (next !== raw) el.setAttribute(name, next);
    }
  }

  function translateNode(node) {
    if (node.nodeType === 3) {
      translateText(node);
      return;
    }
    if (node.nodeType !== 1) return;
    translateAttributes(node);
    if (SKIP_TAGS[node.tagName]) return;
    if (node.isContentEditable) return;
    if (node.getAttribute('translate') === 'no') return;
    for (var child = node.firstChild; child; child = child.nextSibling) {
      translateNode(child);
    }
  }

  function safely(fn, arg) {
    try {
      fn(arg);
    } catch (error) {
      /* интерфейс сайта важнее перевода */
    }
  }

  function run() {
    if (document.body) safely(translateNode, document.body);
  }

  function observe() {
    try {
      new MutationObserver(function (records) {
        for (var i = 0; i < records.length; i++) {
          var record = records[i];
          if (record.type === 'childList') {
            for (var j = 0; j < record.addedNodes.length; j++) {
              safely(translateNode, record.addedNodes[j]);
            }
          } else if (record.type === 'characterData') {
            safely(translateText, record.target);
          } else if (record.type === 'attributes') {
            safely(translateAttributes, record.target);
          }
        }
      }).observe(document.documentElement, {
        childList: true,
        subtree: true,
        characterData: true,
        attributes: true,
        attributeFilter: ATTRS
      });
    } catch (error) {
      /* без наблюдателя переводится только то, что уже на экране */
    }
  }

  function start() {
    run();
    observe();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start);
  } else {
    start();
  }
})();
