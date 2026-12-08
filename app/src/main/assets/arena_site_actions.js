/*
 * Действия приложения с сайтом Arena AI: переименование и удаление чата, рабочая область
 * и сворачивание вторичных пунктов панели под штатную кнопку «Ещё».
 *
 * Загружается после arena_selectors.js: все селекторы берутся из конфига, здесь — только
 * логика. Ничего не добавляет в панель сайта: ни секций, ни кнопок в строках чатов.
 * Если сайт изменился, каждое действие возвращает false, и приложение сообщает об этом.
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

  /** Кнопка «⋯» самой строки чата: её рисует сайт, мы только нажимаем. */
  function chatRowMenuButton(row) {
    if (!row) return null;
    var direct = row.querySelector('button[aria-label*="more" i], button[aria-haspopup="menu"], .peer\\/menu-button');
    if (direct) return direct;
    var parent = row.closest('[data-sidebar="sidebar"] li, [data-sidebar="sidebar"] div, aside li, aside div') || row.parentElement;
    if (!parent) return null;
    return parent.querySelector('button[aria-label*="more" i], button[aria-haspopup="menu"], .peer\\/menu-button');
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
    var existing = menuItem('renameItem', ['rename', 'rename chat', 'переименовать']);
    if (existing) return click(existing);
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

  // ---------- Панель: «Ещё» ----------
  //
  // Свою кнопку не создаём: на сайте «Ещё» уже есть, а вторая такая же путает.
  // Нажатие сайтовой «Ещё» раскрывает «Рейтинг», «Inbox» и «Поиск» на месте.

  var secondaryOpen = false;

  function applySecondary() {
    var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    if (!sidebar) return;
    var rows = document.querySelectorAll('[data-arena-secondary="1"]');
    for (var i = 0; i < rows.length; i++) {
      if (!sidebar.contains(rows[i])) continue;
      rows[i].style.display = secondaryOpen ? '' : 'none';
    }
  }

  function markSecondary() {
    var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    if (!sidebar) return;
    var count = 0;
    ['sidebarRating', 'sidebarInbox', 'sidebarSearch'].forEach(function (key) {
      findAll(key, []).forEach(function (node) {
        if (!sidebar.contains(node)) return;
        var row = node.closest('a, button, li') || node;
        if (!row || row.getAttribute('data-arena-secondary') === '1') return;
        row.setAttribute('data-arena-secondary', '1');
        count++;
      });
    });
    if (count) applySecondary();

    var more = find('sidebarMore', ['[data-perf-target*="more"]']);
    if (more && more.getAttribute('data-arena-more') !== '1') {
      more.setAttribute('data-arena-more', '1');
      more.addEventListener('click', function (event) {
        event.preventDefault();
        event.stopPropagation();
        secondaryOpen = !secondaryOpen;
        applySecondary();
        more.setAttribute('aria-expanded', secondaryOpen ? 'true' : 'false');
      }, true);
    }
  }

  // ---------- Наблюдатель ----------

  function run() {
    try {
      markSecondary();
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
    // Панель перерисовывается часто: дешёвая проверка по таймеру как страховка.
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
