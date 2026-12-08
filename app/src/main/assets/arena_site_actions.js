/*
 * Действия приложения с сайтом Arena AI: заголовок чата, переименование, удаление,
 * закрепление и пункты боковой панели под «Ещё».
 *
 * Загружается после arena_selectors.js: все селекторы берутся из конфига, здесь — только
 * логика. Ничего не ломает, если сайт изменился: каждое действие возвращает false,
 * и приложение говорит пользователю, что именно недоступно.
 */
(function () {
  if (window.__arenaSiteActions) return;
  var host = (location.hostname || '').toLowerCase();
  if (host !== 'arena.ai' && !/\.arena\.ai$/.test(host)) return;
  window.__arenaSiteActions = true;

  var SEL = window.ArenaSelectors || null;

  function norm(value) {
    return String(value || '').replace(/\s+/g, ' ').trim();
  }

  function lower(value) {
    return norm(value).toLowerCase();
  }

  function css(key, fallback) {
    if (SEL && typeof SEL.css === 'function') {
      var list = SEL.css(key, fallback);
      if (list && list.length) return list;
    }
    return fallback || [];
  }

  function labels(key, fallback) {
    if (SEL && typeof SEL.labels === 'function') {
      var list = SEL.labels(key, fallback);
      if (list && list.length) return list;
    }
    return (fallback || []).map(function (item) { return String(item).toLowerCase(); });
  }

  function textLabels(key, fallback) {
    if (SEL && typeof SEL.text === 'function') {
      var list = SEL.text(key, fallback);
      if (list && list.length) return list;
    }
    return (fallback || []).map(function (item) { return String(item).toLowerCase(); });
  }

  function find(key, fallback) {
    if (SEL && typeof SEL.find === 'function') {
      var node = SEL.find(key);
      if (node) return node;
    }
    var list = css(key, fallback);
    for (var i = 0; i < list.length; i++) {
      var found = null;
      try {
        found = document.querySelector(list[i]);
      } catch (error) {
        found = null;
      }
      if (found) return found;
    }
    return null;
  }

  function findAll(key, fallback) {
    var out = [];
    function add(node) {
      if (node && out.indexOf(node) < 0) out.push(node);
    }
    if (SEL && typeof SEL.findAll === 'function') SEL.findAll(key).forEach(add);
    if (out.length) return out;
    var list = css(key, fallback);
    list.forEach(function (selector) {
      var nodes;
      try {
        nodes = document.querySelectorAll(selector);
      } catch (error) {
        return;
      }
      for (var i = 0; i < nodes.length; i++) add(nodes[i]);
    });
    return out;
  }

  /** Путь страницы без домена и параметров: по нему сравниваем чаты. */
  function currentPath() {
    return (location.pathname || '/').replace(/\/+$/, '') || '/';
  }

  function pathOf(href) {
    return String(href || '')
      .replace(/^https?:\/\/[^/]+/, '')
      .split('?')[0]
      .split('#')[0]
      .replace(/\/+$/, '');
  }

  /** Сайт рисует меню в портале: ищем его по всему документу. */
  function menu() {
    return find('menu', ['[role="menu"]', '[data-radix-menu-content]']);
  }

  function menuItems(scope) {
    var list = css('menuItems', ['[role="menuitem"]', 'button', 'li']);
    var out = [];
    list.forEach(function (selector) {
      var nodes;
      try {
        nodes = (scope || document).querySelectorAll(selector);
      } catch (error) {
        return;
      }
      for (var i = 0; i < nodes.length; i++) {
        if (out.indexOf(nodes[i]) < 0) out.push(nodes[i]);
      }
    });
    return out;
  }

  /** Пункт меню по ключу конфига: точный текст, aria-label или title. */
  function menuItem(key, fallback) {
    var scope = menu();
    if (!scope) return null;
    var texts = textLabels(key, fallback);
    var aria = labels(key, fallback);
    var items = menuItems(scope);
    for (var i = 0; i < items.length; i++) {
      var item = items[i];
      var text = lower(item.textContent);
      var label = lower(item.getAttribute && (item.getAttribute('aria-label') || item.getAttribute('title')));
      for (var t = 0; t < texts.length; t++) {
        if (text === texts[t]) return item;
      }
      for (var a = 0; a < aria.length; a++) {
        if (label === aria[a]) return item;
      }
    }
    return null;
  }

  function click(node) {
    if (!node || typeof node.click !== 'function') return false;
    node.click();
    return true;
  }

  /** Строка чата в боковой панели: сначала по пути, затем по названию. */
  function chatRow(path, title) {
    var rows = findAll('sidebarChatRow', [
      '[data-sidebar="sidebar"] a[href*="/c/"]',
      'aside a[href*="/c/"]',
    ]);
    var wanted = pathOf(path);
    for (var i = 0; i < rows.length; i++) {
      var href = rows[i].getAttribute('href') || (rows[i].querySelector('a[href]') || {}).href || '';
      if (pathOf(href) && pathOf(href) === wanted) return rows[i];
    }
    var text = lower(title);
    if (!text) return null;
    for (var j = 0; j < rows.length; j++) {
      if (lower(rows[j].textContent).indexOf(text) === 0) return rows[j];
    }
    return null;
  }

  /** Кнопка «⋯» в строке чата: в самой строке или рядом с ней. */
  function chatRowMenuButton(row) {
    if (!row) return null;
    var direct = row.querySelector('button[aria-label*="more" i], button[aria-haspopup="menu"], .peer\\/menu-button, [data-perf-target*="chat-menu"]');
    if (direct) return direct;
    var parent = row.closest('[data-sidebar="sidebar"] li, [data-sidebar="sidebar"] div, aside li, aside div') || row.parentElement;
    if (!parent) return null;
    return parent.querySelector('button[aria-label*="more" i], button[aria-haspopup="menu"], .peer\\/menu-button, [data-perf-target*="chat-menu"]');
  }

  function waitForMenu(callback, timeout) {
    var started = Date.now();
    (function poll() {
      var opened = menu();
      if (opened) {
        callback(opened);
        return;
      }
      if (Date.now() - started < (timeout || 1500)) setTimeout(poll, 100);
    })();
  }

  /** Название открытого чата: шапка → список панели → заголовок страницы. */
  function chatTitleNow() {
    if (typeof window.__arenaChatTitleNow === 'function') {
      var value = '';
      try {
        value = window.__arenaChatTitleNow();
      } catch (error) {
        value = '';
      }
      if (value) return value;
    }
    return norm(document.title)
      .replace(/\s*[|·—–-]\s*Arena.*$/i, '')
      .trim();
  }

  // ---------- Переименование и удаление ----------

  /** Меню действий с чатом: у строки в панели (надёжно) или у названия в шапке. */
  function openChatActions() {
    var row = chatRow(currentPath(), chatTitleNow());
    var button = chatRowMenuButton(row);
    if (button && click(button)) return true;
    // Запасной путь: меню сайта открывается кликом по названию в шапке.
    var header = find('header', ['div.grid.min-h-14']);
    if (!header) return false;
    var candidates = header.querySelectorAll('button, [role="button"], [tabindex]');
    for (var i = 0; i < candidates.length; i++) {
      if (click(candidates[i])) return true;
    }
    return false;
  }

  function openRename() {
    // Меню уже открыто — сразу жмём пункт.
    if (menuItem('renameItem', ['rename', 'rename chat', 'переименовать'])) {
      return click(menuItem('renameItem', ['rename', 'rename chat', 'переименовать']));
    }
    if (!openChatActions()) return false;
    waitForMenu(function () {
      var item = menuItem('renameItem', ['rename', 'rename chat', 'переименовать']);
      if (item) {
        click(item);
      } else {
        report('rename', 'в меню чата нет пункта «Переименовать»: ' + menuText());
      }
    });
    return true;
  }

  function openDelete() {
    var existing = menuItem('deleteItem', ['delete', 'delete chat', 'удалить', 'удалить чат']);
    if (existing) return click(existing);
    if (!openChatActions()) return false;
    waitForMenu(function () {
      var item = menuItem('deleteItem', ['delete', 'delete chat', 'удалить', 'удалить чат']);
      if (item) {
        click(item);
      } else {
        report('delete', 'в меню чата нет пункта «Удалить»: ' + menuText());
      }
    });
    return true;
  }

  /** Что было в меню: помогает починить селекторы после обновления сайта. */
  function menuText() {
    var scope = menu();
    if (!scope) return '(меню не открылось)';
    var items = menuItems(scope).slice(0, 8).map(function (item) { return norm(item.textContent).slice(0, 24); });
    return items.filter(Boolean).join(' | ') || '(пусто)';
  }

  function report(kind, detail) {
    try {
      if (window.ArenaAndroid && typeof window.ArenaAndroid.report === 'function') {
        window.ArenaAndroid.report(kind, String(detail || '').slice(0, 300));
      }
    } catch (error) {
      /* приложение может быть не готово */
    }
  }

  // ---------- Закрепление ----------

  /**
   * Пункт «Закрепить» / «Открепить» в меню строки чата. Пункт добавляет приложение:
   * сайт о закреплении не знает, список хранится локально.
   */
  function decorateChatMenu() {
    var scope = menu();
    if (!scope || scope.getAttribute('data-arena-decorated') === '1') return;
    var items = menuItems(scope).filter(function (item) {
      return norm(item.textContent).length > 0;
    });
    if (!items.length) return;
    scope.setAttribute('data-arena-decorated', '1');
    var template = items[0];
    var title = chatTitleNow();
    var path = currentPath();
    var pinnedNow = !!(window.__arenaPinned && window.__arenaPinned.indexOf(path) >= 0);

    var pin = template.cloneNode(true);
    pin.setAttribute('data-arena-role', pinnedNow ? 'unpin' : 'pin');
    pin.style.cursor = 'pointer';
    setItemText(pin, pinnedNow ? 'Открепить' : 'Закрепить');
    pin.addEventListener('click', function (event) {
      event.preventDefault();
      event.stopPropagation();
      togglePin(path, title);
      closeMenu();
    }, true);
    scope.insertBefore(pin, scope.firstChild);
  }

  /** Меняем подпись пункта, не теряя иконку сайта. */
  function setItemText(item, text) {
    var target = null;
    var nodes = item.querySelectorAll('span, div, p');
    for (var i = 0; i < nodes.length; i++) {
      if (norm(nodes[i].textContent)) {
        target = nodes[i];
        if (nodes[i].children.length === 0) break;
      }
    }
    if (target && target.children.length === 0) {
      target.textContent = text;
    } else if (!target) {
      item.textContent = text;
    } else {
      target.appendChild(document.createTextNode(text));
    }
    item.setAttribute('aria-label', text);
  }

  function closeMenu() {
    try {
      document.body.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    } catch (error) {
      /* меню закроется само после клика */
    }
    var scope = menu();
    if (scope) scope.removeAttribute('data-arena-decorated');
  }

  function togglePin(path, title) {
    try {
      if (window.ArenaAndroid && typeof window.ArenaAndroid.togglePin === 'function') {
        // Время передаём строкой: числа из JS приходят в мост как double.
        window.ArenaAndroid.togglePin(
          path,
          'https://arena.ai' + path,
          String(title || '').slice(0, 120),
          String(Date.now())
        );
      }
    } catch (error) {
      /* приложение старее скрипта: закрепление просто не появится */
    }
  }

  /** Приложение передаёт список закреплённых путей: по нему подпись пункта «Открепить». */
  window.__arenaSetPinned = function (list) {
    try {
      var parsed = typeof list === 'string' ? JSON.parse(list) : list;
      window.__arenaPinned = Array.isArray(parsed) ? parsed : [];
    } catch (error) {
      window.__arenaPinned = [];
    }
    return true;
  };

  // ---------- Боковая панель: «Новый чат» и «Ещё» ----------

  var MORE_STYLE_ID = 'arena-sidebar-more';

  function ensureMoreStyle() {
    if (document.getElementById(MORE_STYLE_ID)) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var style = document.createElement('style');
    style.id = MORE_STYLE_ID;
    // Скрываем вторичные пункты панели, пока «Ещё» не нажато. Классы ставит скрипт ниже.
    style.textContent =
      '[data-sidebar="sidebar"] .arena-sidebar-secondary { display: none !important; }\n' +
      '[data-sidebar="sidebar"].arena-more-open .arena-sidebar-secondary { display: flex !important; }\n' +
      '[data-sidebar="sidebar"] .arena-more-toggle { cursor: pointer; }\n';
    parent.appendChild(style);
  }

  /**
   * Родитель-список пунктов панели: тот, где лежит «Новый чат».
   * Если селектор «Нового чата» не сработал, ищем по тексту — сайт меняет разметку чаще,
   * чем подпись пункта.
   */
  function sidebarList() {
    var newChat = find('sidebarNewChat', ['a[href="/chat"]', '[data-perf-target*="new-chat"]']);
    if (!newChat) {
      var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
      if (!sidebar) return null;
      var links = sidebar.querySelectorAll('a, button');
      var wanted = textLabels('sidebarNewChat', ['new chat', 'новый чат']);
      for (var i = 0; i < links.length; i++) {
        var href = pathOf(links[i].getAttribute('href') || '');
        var text = lower(links[i].textContent);
        if (href === '/chat' || wanted.indexOf(text) >= 0) {
          newChat = links[i];
          break;
        }
      }
    }
    if (newChat && newChat.parentElement) return newChat.parentElement;
    var box = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    return box || null;
  }

  /** Помечаем вторичные пункты (рейтинг, inbox, поиск) и прячем их под «Ещё». */
  function markSecondary() {
    var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    if (!sidebar) return;
    var secondary = [];
    ['sidebarRating', 'sidebarInbox', 'sidebarSearch'].forEach(function (key) {
      findAll(key, []).forEach(function (node) {
        if (!sidebar.contains(node)) return;
        var row = node.closest('a, button, li') || node;
        if (row && secondary.indexOf(row) < 0) secondary.push(row);
      });
    });
    if (!secondary.length) return;
    var list = sidebarList();
    if (!list) return;
    // Кнопка «Ещё» — одна на панель, ставится сразу после вторичных пунктов.
    var toggle = list.querySelector('.arena-more-toggle');
    if (!toggle) {
      toggle = document.createElement('button');
      toggle.type = 'button';
      toggle.className = 'arena-more-toggle arena-sidebar-secondary-toggle';
      toggle.setAttribute('data-arena-role', 'more');
      toggle.style.cssText =
        'display:flex;align-items:center;gap:12px;width:100%;min-height:44px;padding:0 16px;' +
        'margin:2px 0;border:0;border-radius:9999px;background:transparent;color:inherit;' +
        'font:inherit;text-align:left;';
      toggle.addEventListener('click', function (event) {
        event.preventDefault();
        event.stopPropagation();
        var sidebarNode = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
        if (!sidebarNode) return;
        var open = sidebarNode.classList.toggle('arena-more-open');
        var label = toggle.querySelector('span');
        if (label) label.textContent = open ? 'Свернуть' : 'Ещё';
        toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      }, true);
      var icon = document.createElement('span');
      icon.setAttribute('aria-hidden', 'true');
      icon.style.cssText = 'display:inline-flex;width:20px;justify-content:center;opacity:.85;';
      icon.textContent = '⋯';
      var text = document.createElement('span');
      text.textContent = 'Ещё';
      toggle.appendChild(icon);
      toggle.appendChild(text);
      toggle.setAttribute('aria-label', 'Ещё разделы');
      toggle.setAttribute('aria-expanded', 'false');
    }
    secondary.forEach(function (row) {
      if (row.classList.contains('arena-sidebar-secondary')) return;
      row.classList.add('arena-sidebar-secondary');
    });
    var anchor = secondary[secondary.length - 1];
    if (anchor && anchor.parentElement === list && toggle.parentElement !== list) {
      list.insertBefore(toggle, anchor.nextSibling);
    } else if (!toggle.parentElement) {
      list.appendChild(toggle);
    }
  }

  // ---------- Наблюдатель ----------

  function run() {
    try {
      ensureMoreStyle();
      markSecondary();
      decorateChatMenu();
    } catch (error) {
      /* сайт важнее наших правок */
    }
  }

  var scheduled = false;
  function schedule() {
    if (scheduled) return;
    scheduled = true;
    var fire = function () {
      scheduled = false;
      run();
    };
    if (typeof requestAnimationFrame === 'function') requestAnimationFrame(fire);
    else setTimeout(fire, 16);
  }

  function start() {
    run();
    if (typeof MutationObserver === 'function' && document.documentElement) {
      try {
        new MutationObserver(schedule).observe(document.documentElement, {
          childList: true,
          subtree: true,
        });
      } catch (error) {
        /* без наблюдателя правки применятся при следующем запуске */
      }
    }
    // Меню и панель перерисовываются часто: дешёвая проверка по таймеру как страховка.
    setInterval(schedule, 1200);
  }

  if (document.body) start();
  else document.addEventListener('DOMContentLoaded', start, { once: true });

  window.__arenaNativeChatHeaderActions = {
    openRename: openRename,
    deleteChat: openDelete,
    openWorkspace: function () {
      var control = find('workspaceControl', [
        '[data-perf-target*="workspace"]',
        'button[aria-label*="workspace" i]',
      ]);
      return click(control);
    },
    chatTitle: chatTitleNow,
    menuText: menuText,
  };
})();
