/* Native chat-title bridge for the Arena AI WebView. */
(function () {
  var host = (location.hostname || '').toLowerCase();
  if (host !== 'arena.ai' && !/\.arena\.ai$/.test(host)) return;
  if (window.__arenaNativeChatTitle) return;
  window.__arenaNativeChatTitle = true;

  var STYLE_ID = 'arena-native-chat-header';

  // ---------- Селекторы сайта ----------
  // Разметка сайта меняется: все точки поиска описаны в arena_selectors.js.
  // Здесь только доступ к конфигу, с запасными списками на случай его отсутствия.
  var SEL = window.ArenaSelectors || null;

  function selCss(key, fallback) {
    if (SEL && typeof SEL.css === 'function') {
      var list = SEL.css(key, fallback);
      if (list && list.length) return list.join(', ');
    }
    return (fallback || []).join(', ');
  }

  function selQuery(scope, key, fallback) {
    var selector = selCss(key, fallback);
    if (!selector) return null;
    try {
      return (scope || document).querySelector(selector);
    } catch (error) {
      return null;
    }
  }

  function selLabels(key, fallback) {
    if (SEL && typeof SEL.labels === 'function') {
      var list = SEL.labels(key, fallback);
      if (list && list.length) return list;
    }
    return (fallback || []).map(function (item) { return String(item).toLowerCase(); });
  }

  function selFind(key, fallback) {
    if (SEL && typeof SEL.find === 'function') return SEL.find(key);
    return selQuery(document, key, fallback);
  }

  /** Шапка сайта: блок, в котором сайт показывает название открытого чата. */
  function siteHeader() {
    return selQuery(document, 'header', ['div.grid.min-h-14']);
  }
  var currentHeader = null;
  var headerObserver = null;
  var rootObserver = null;
  var lastTitle = null;
  var lastWorkspaceAvailable = null;
  var scheduled = false;

  function hideDuplicateHeader() {
    if (document.getElementById(STYLE_ID)) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    // Шапку сайта прячем, но из DOM не убираем: в ней живёт название чата и меню.
    style.textContent = selCss('header', ['div.grid.min-h-14']) + ' { display: none !important; }';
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

  function findTitleCandidate(header) {
    if (!header) return null;

    var selector = selCss('titleCandidates', [
      '[data-chat-title]', '[data-perf-target*="title"]', 'h1', 'h2', 'h3', '[role="heading"]',
      '[class*="title"]', '[class*="truncate"]', 'span', 'p', 'button', 'a', 'div'
    ]);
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
      candidates.push({ element: element, text: text, score: score });
    }

    candidates.sort(function (a, b) {
      return b.score - a.score || a.text.length - b.text.length;
    });
    return candidates.length ? candidates[0] : null;
  }

  function titleFromHeader() {
    var candidate = findTitleCandidate(siteHeader());
    return candidate ? candidate.text : '';
  }

  /** Заголовок со страницы, когда шапки нет: крупный заголовок чата. */
  function titleFromPage() {
    var heading = selQuery(document, 'titleHeading', ['#chat-area h1', 'main h1', '[data-chat-title]']);
    return normalize(heading ? heading.textContent : '');
  }

  function workspaceControl(header) {
    if (!header) return null;
    var controls = header.querySelectorAll('button, [role="button"], a, [data-perf-target]');
    var pattern = /\b(workspace|work\s+space|sandbox|explorer|artifacts?|folder|files?|file\s+(browser|panel|explorer))\b|рабоч(?:ая|ую|ей)\s+област|песочниц|папк|файл/i;
    var best = null;
    var bestScore = 0;

    for (var i = 0; i < controls.length; i++) {
      var control = controls[i];
      var iconLabels = Array.prototype.map.call(control.querySelectorAll('svg'), function (svg) {
        return [svg.getAttribute('aria-label'), svg.getAttribute('class'), svg.getAttribute('data-lucide')].join(' ');
      }).join(' ');
      var label = [
        control.getAttribute('aria-label'),
        control.getAttribute('title'),
        control.getAttribute('data-testid'),
        control.getAttribute('data-perf-target'),
        control.innerText || control.textContent,
        String(control.className || ''),
        iconLabels
      ].join(' ').replace(/[_-]+/g, ' ').toLowerCase();
      if (!pattern.test(label)) continue;
      if (/add|upload|attach|choose|browse|select|загруз|добав|прикреп|выбер|влож/i.test(label) &&
          !/workspace|sandbox|artifact|рабоч|песочниц/i.test(label)) continue;

      var score = 10;
      if (/\b(workspace|work\s+space|sandbox)\b|рабоч(?:ая|ую|ей)\s+област|песочниц/i.test(label)) score += 100;
      if (/\b(explorer|artifacts?)\b/i.test(label)) score += 50;
      if (/\b(folder|files?)\b|папк|файл/i.test(label)) score += 30;
      if (control.matches('button, [role="button"]')) score += 20;
      if (score > bestScore) {
        best = control;
        bestScore = score;
      }
    }
    return best;
  }

  function findWorkspaceControl() {
    var direct = selFind('workspaceControl', [
      '[data-perf-target*="workspace"]', 'button[aria-label*="workspace" i]'
    ]);
    if (direct) return direct;
    return workspaceControl(siteHeader()) || workspaceControl(document);
  }

  function isAgentPage() {
    var path = (location.pathname || '').replace(/\/+$/g, '') || '/';
    return path === '/agent' || path.indexOf('/agent/') === 0;
  }

  function openRename() {
    var candidate = findTitleCandidate(siteHeader());
    if (!candidate) return false;
    var target = candidate.element.closest('button, [role="button"], a, [tabindex]') || candidate.element;
    if (typeof target.click !== 'function') return false;
    target.click();
    return true;
  }

  /**
   * Удаление текущего чата: на Arena это пункт в меню названия. Открываем то же меню,
   * что и при переименовании, и ищем в нём пункт удаления.
   */
  function openMenu() {
    return selFind('menu', ['[role="menu"]', '[data-radix-menu-content]']);
  }

  function deleteChat() {
    var menu = openMenu();
    if (menu && clickDeleteItem(menu)) return true;
    if (!openRename()) return false;
    var started = Date.now();
    var wait = function () {
      var opened = openMenu();
      if (opened && clickDeleteItem(opened)) return;
      if (Date.now() - started < 1500) return setTimeout(wait, 120);
    };
    setTimeout(wait, 120);
    return true;
  }

  /** Пункт меню по подписям из конфига: точный текст, aria-label или title. */
  function clickDeleteItem(scope) {
    var labels = selLabels('deleteItem', ['delete', 'delete chat', 'удалить', 'удалить чат']);
    var items = [];
    try {
      items = scope.querySelectorAll(selCss('menuItems', ['[role="menuitem"]', 'button', 'li']));
    } catch (error) {
      items = scope.querySelectorAll('[role="menuitem"], button, li');
    }
    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      var text = (item.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
      var label = (item.getAttribute && (item.getAttribute('aria-label') || item.getAttribute('title')) || '')
        .trim().toLowerCase();
      for (var l = 0; l < labels.length; l++) {
        if (text === labels[l] || label === labels[l]) {
          if (typeof item.click === 'function') {
            item.click();
            return true;
          }
        }
      }
    }
    return false;
  }

  function openWorkspace() {
    var control = findWorkspaceControl();
    if (!control || typeof control.click !== 'function') return false;
    control.click();
    return true;
  }

  window.__arenaNativeChatHeaderActions = {
    openRename: openRename,
    openWorkspace: openWorkspace,
    deleteChat: deleteChat
  };

  /**
   * Название из списка чатов боковой панели.
   *
   * [paths] — чем ещё может быть текущий чат, кроме адреса страницы: сайт открывает новый
   * чат на `/chat`, а в истории он потом живёт под `/c/<id>`. При смене чата без
   * перезагрузки старый название ещё висит в шапке, поэтому добавлено правило
   * «первый чат списка, если адрес страницы — общий /chat».
   */
  function chatFromListAt(source, paths) {
    if (!source) return '';
    try {
      var data = JSON.parse(source);
      var list = data && data.chats;
      if (!list || !list.length) return '';
      var here = (location.pathname || '').replace(/\/+$/, '') || '/';
      var wanted = paths && paths.length ? paths : [here];
      for (var w = 0; w < wanted.length; w++) {
        for (var i = 0; i < list.length; i++) {
          var path = String(list[i].href || '').replace(/^https?:\/\/[^/]+/, '').replace(/\/+$/, '');
          if (path && path === wanted[w]) return normalize(list[i].title);
        }
      }
      // Новый чат: адрес ещё общий, а в истории он уже первый — берём его название,
      // иначе в шапке останется имя прошлого чата.
      if ((here === '/chat' || here === '/') && list[0]) return normalize(list[0].title);
    } catch (error) {
      return '';
    }
    return '';
  }

  /** Чат, в котором сейчас пользователь: путь страницы сравниваем со списком панели. */
  function chatFromList() {
    if (!window.__arenaChats) return '';
    return chatFromListAt(window.__arenaChats(), null);
  }

  /**
   * Кэш последнего известного названия и его чата.
   *
   * Сайт на время перерисовки шапки и подгрузки списка оставляет пустоту — раньше это
   * уходило в приложение как пустая строка, и название «слетало». Теперь пустое значение
   * для того же чата не отправляется, а для нового чата берётся из списка.
   */
  var KNOWN = { path: '', title: '', at: 0 };

  /** Приложение может сообщить название раньше сайта: например, из списка чатов. */
  window.__arenaRememberTitle = function (path, title) {
    var clean = normalize(title);
    if (!path || !clean) return false;
    KNOWN = { path: String(path), title: clean, at: Date.now() };
    if (typeof window.ArenaAndroid === 'object' && window.ArenaAndroid &&
        typeof window.ArenaAndroid.setChatTitle === 'function') {
      window.ArenaAndroid.setChatTitle(clean);
    }
    return true;
  };

  /**
   * Название открытого чата прямо сейчас — без ожидания наблюдателя.
   * Приложение спрашивает его при каждом переходе между чатами.
   */
  function currentPath() {
    return (location.pathname || '/').replace(/\/+$/, '') || '/';
  }

  function currentTitle() {
    var path = currentPath();
    // Новый чат открыт на общем адресе /chat: имя в шапке может быть от прошлого чата,
    // поэтому сначала список истории (он обновляется сайтом) и только потом шапка.
    var narrow = path === '/chat' || path === '/';
    var fromList = narrow ? chatFromList() : '';
    if (fromList) return fromList;

    var fromHeader = titleFromHeader();
    if (fromHeader) return fromHeader;

    var fromListAgain = narrow ? '' : chatFromList();
    if (fromListAgain) return fromListAgain;

    var fromPage = titleFromPage();
    if (fromPage) return fromPage;

    // Кэш помогает только для своего чата: чужое название в шапке хуже пустого.
    if (KNOWN.title && KNOWN.path === path && Date.now() - KNOWN.at < 10 * 60 * 1000) {
      return KNOWN.title;
    }
    return normalize(document.title);
  }

  window.__arenaChatTitleNow = function () {
    try {
      return currentTitle();
    } catch (error) {
      return '';
    }
  };

  function readTitle() {
    hideDuplicateHeader();
    var bridge = window.ArenaAndroid;
    if (bridge && typeof bridge.setWorkspaceAvailable === 'function') {
      var header = siteHeader();
      var workspaceAvailable = !!workspaceControl(header) || isAgentPage();
      if (workspaceAvailable !== lastWorkspaceAvailable) {
        lastWorkspaceAvailable = workspaceAvailable;
        bridge.setWorkspaceAvailable(workspaceAvailable);
      }
    }

    var title = currentTitle();
    if (title === lastTitle) return;
    if (!bridge || typeof bridge.setChatTitle !== 'function') return;
    // Пустое значение приходит, пока сайт перерисовывает шапку. Приложению оно не нужно:
    // там уже может быть верное имя — не затираем его.
    if (!title) return;
    lastTitle = title;
    KNOWN = { path: currentPath(), title: title, at: Date.now() };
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
    var nextHeader = siteHeader();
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
