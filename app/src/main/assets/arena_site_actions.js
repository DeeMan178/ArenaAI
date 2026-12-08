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

  /**
   * Передаёт закрепление в приложение.
   *
   * Мост вызывается в try/catch, а результат пишется в журнал проверки сайта: раньше сбой
   * здесь был неотличим от «кнопка не нажимается». Если метод не найден (старая сборка),
   * событие всё равно уходит — его ловит слушатель документа.
   */
  function togglePin(path, title) {
    var sent = false;
    try {
      if (window.ArenaAndroid && typeof window.ArenaAndroid.togglePin === 'function') {
        // Время передаём строкой: числа из JS приходят в мост как double.
        window.ArenaAndroid.togglePin(
          path,
          'https://arena.ai' + path,
          String(title || '').slice(0, 120),
          String(Date.now())
        );
        sent = true;
      }
    } catch (error) {
      sent = false;
      report('pin', 'мост недоступен: ' + (error && error.message));
    }
    try {
      document.dispatchEvent(new CustomEvent('arena-pin', {
        detail: { path: path, title: String(title || '').slice(0, 120) },
      }));
    } catch (error) {
      /* без CustomEvent остаётся только мост */
    }
    if (!sent) report('pin', 'закрепление ' + path + ' отправлено событием arena-pin');
    return sent;
  }

  /** Приложение передаёт список закреплённых путей: по нему подпись пункта «Открепить». */
  window.__arenaSetPinned = function (list) {
    try {
      var parsed = typeof list === 'string' ? JSON.parse(list) : list;
      window.__arenaPinned = Array.isArray(parsed) ? parsed : [];
    } catch (error) {
      window.__arenaPinned = [];
    }
    if (typeof schedule === 'function') schedule();
    return true;
  };

  // ---------- Боковая панель: закреплённые, «Ещё», меню чатов ----------

  var PANEL_STYLE_ID = 'arena-sidebar-panel';

  function ensurePanelStyle() {
    if (document.getElementById(PANEL_STYLE_ID)) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var style = document.createElement('style');
    style.id = PANEL_STYLE_ID;
    style.textContent = [
      // Наша секция закреплённых повторяет вид строк панели сайта.
      '.arena-pinned-block { display: block; margin: 2px 0 10px; }',
      '.arena-pinned-title { display: flex; align-items: center; gap: 6px; padding: 6px 12px;',
      '  font-size: 11px; font-weight: 600; letter-spacing: .06em; text-transform: uppercase;',
      '  opacity: .55; }',
      '.arena-pinned-row { display: flex; align-items: center; gap: 10px; padding: 8px 12px;',
      '  border-radius: 9999px; cursor: pointer; text-decoration: none; color: inherit; }',
      '.arena-pinned-row:hover { background: rgba(255,255,255,.06); }',
      '.arena-pinned-row .arena-pinned-name { flex: 1; min-width: 0; overflow: hidden;',
      '  text-overflow: ellipsis; white-space: nowrap; font-size: 14px; }',
      '.arena-pinned-row .arena-unpin { border: 0; background: transparent; color: inherit;',
      '  opacity: .5; font-size: 16px; line-height: 1; padding: 4px 6px; border-radius: 9999px;',
      '  cursor: pointer; }',
      '.arena-pinned-row .arena-unpin:hover { opacity: 1; background: rgba(255,255,255,.08); }',
      // Строка чата — ссылка на всю ширину: её слой не должен накрывать нашу «⋯».
      '[data-arena-role="row-menu"] { pointer-events: auto; }',
      '[data-sidebar="sidebar"] a[href*="/c/"] { position: relative; }',
    ].join('\n');
    parent.appendChild(style);
  }

  /** Свободная строка панели: родитель списка чатов или сам список. */
  function sidebarList() {
    var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    if (!sidebar) return null;
    var rows = findAll('sidebarChatRow', ['[data-sidebar="sidebar"] a[href*="/c/"]', 'aside a[href*="/c/"]']);
    if (rows.length && rows[0].parentElement && sidebar.contains(rows[0].parentElement)) {
      return rows[0].parentElement;
    }
    var newChat = find('sidebarNewChat', ['a[href="/chat"]', '[data-perf-target*="new-chat"]']);
    if (newChat && newChat.parentElement && sidebar.contains(newChat.parentElement)) {
      return newChat.parentElement;
    }
    return sidebar;
  }

  /** Блок заголовка группы чатов («TODAY», «YESTERDAY»): выше него закреплённые не ставим. */
  function firstGroupHeader(list) {
    if (!list) return null;
    var nodes = list.querySelectorAll('h1, h2, h3, h4, [role="heading"], div, span, p');
    var rows = findAll('sidebarChatRow', []);
    var firstRow = rows.length ? rows[0] : null;
    for (var i = 0; i < nodes.length; i++) {
      var node = nodes[i];
      if (firstRow && !(node.compareDocumentPosition(firstRow) & 4)) continue;
      var text = norm(node.textContent);
      // «TODAY», «Вчера», «РАНЕЕ» — короткая подпись без ссылок.
      if (text && text.length <= 24 && !node.querySelector('a, button') && /^[A-ZА-ЯЁ][A-ZА-ЯЁa-zа-яё ]{2,23}$/.test(text)) {
        return node;
      }
    }
    return null;
  }

  /**
   * Секция «Закреплённые» в панели сайта.
   *
   * Закрепления хранит приложение: сайт о них не знает. Порядок списка чатов сайта не
   * меняем — своя группа вставляется выше первой группы истории, поэтому подгрузка
   * истории порциями её не ломает.
   */
  function renderPinned(list) {
    var pinned = Array.isArray(window.__arenaPinned) ? window.__arenaPinned : [];
    var existing = document.querySelector('.arena-pinned-block');
    if (!list || !pinned.length) {
      if (existing) existing.remove();
      return;
    }
    var block = existing;
    if (!block) {
      block = document.createElement('div');
      block.className = 'arena-pinned-block';
    }
    var signature = pinned.join('|');
    if (block.getAttribute('data-arena-signature') !== signature) {
      block.setAttribute('data-arena-signature', signature);
      block.innerHTML = '';
      var title = document.createElement('div');
      title.className = 'arena-pinned-title';
      title.textContent = 'Закреплённые';
      block.appendChild(title);
      pinned.forEach(function (item) {
        var path = typeof item === 'string' ? item : item.path;
        var name = typeof item === 'string' ? item : item.title;
        if (!path) return;
        var row = document.createElement('div');
        row.className = 'arena-pinned-row';
        row.setAttribute('data-arena-role', 'pinned-chat');
        row.setAttribute('data-path', path);
        var pin = document.createElement('span');
        pin.textContent = '\uD83D\uDCCC';
        pin.setAttribute('aria-hidden', 'true');
        var label = document.createElement('span');
        label.className = 'arena-pinned-name';
        label.textContent = name || path;
        var unpin = document.createElement('button');
        unpin.type = 'button';
        unpin.className = 'arena-unpin';
        unpin.setAttribute('aria-label', 'Открепить');
        unpin.textContent = '\u00D7';
        unpin.addEventListener('click', function (event) {
          event.preventDefault();
          event.stopPropagation();
          togglePin(path, name);
        }, true);
        row.addEventListener('click', function (event) {
          // Крестик открепления живёт внутри строки: его нажатие не должно открывать чат.
          var target = event.target;
          if (target && target.closest && target.closest('.arena-unpin')) return;
          event.preventDefault();
          event.stopPropagation();
          location.href = path;
        }, true);
        row.appendChild(pin);
        row.appendChild(label);
        row.appendChild(unpin);
        block.appendChild(row);
      });
    }
    // Место: перед первой группой истории, сразу после «Нового чата».
    var header = firstGroupHeader(list);
    if (header && header.parentElement) {
      if (block.nextElementSibling !== header) header.parentElement.insertBefore(block, header);
    } else if (block.parentElement !== list) {
      list.insertBefore(block, list.firstChild);
    }
  }

  /** «Ещё» сайта раскрывает пункты на месте: подпись сайта остаётся единственной. */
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

  /** Помечаем вторичные пункты (рейтинг, inbox, поиск) и слушаем штатное «Ещё» сайта. */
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

    // Своё «Ещё» больше не создаём: на сайте она уже есть, а вторая кнопка путает.
    var more = find('sidebarMore', ['[data-perf-target*="more"]']);
    if (more && more.getAttribute('data-arena-more') !== '1') {
      more.setAttribute('data-arena-more', '1');
      more.addEventListener('click', function (event) {
        // Раскрываем свои пункты на месте: переход на страницу «Ещё» не нужен.
        event.preventDefault();
        event.stopPropagation();
        secondaryOpen = !secondaryOpen;
        applySecondary();
        more.setAttribute('aria-expanded', secondaryOpen ? 'true' : 'false');
      }, true);
    }
    // Уже созданная ранее кнопка удаляется: обновление поверх прошлой сборки.
    document.querySelectorAll('.arena-more-toggle').forEach(function (node) { node.remove(); });
  }

  /** Кнопка «⋯» в каждой строке чата: меню открывается сразу, без поиска. */
  var DOTS_LABEL = 'Действия с чатом';

  function decorateChatRows() {
    var sidebar = find('sidebar', ['[data-sidebar="sidebar"]', 'aside']);
    if (!sidebar) return;
    var rows = findAll('sidebarChatRow', ['[data-sidebar="sidebar"] a[href*="/c/"]', 'aside a[href*="/c/"]']);
    rows.forEach(function (row) {
      var host = row;
      if (row.tagName === 'A' && row.parentElement && row.parentElement !== sidebar) host = row.parentElement;
      if (!host || host.querySelector('.arena-row-menu')) return;
      var path = pathOf(row.getAttribute('href') || '');
      if (!path) return;
      if (getComputedStyle(host).position === 'static') host.style.position = 'relative';
      var button = document.createElement('button');
      button.type = 'button';
      button.className = 'arena-row-menu';
      button.setAttribute('aria-label', DOTS_LABEL);
      button.setAttribute('data-arena-role', 'row-menu');
      button.textContent = '\u22EF';
      button.style.cssText =
        'position:absolute;right:6px;top:50%;transform:translateY(-50%);border:0;' +
        'background:transparent;color:inherit;opacity:.55;font-size:18px;line-height:1;' +
        'padding:6px;border-radius:9999px;cursor:pointer;z-index:2;';
      button.addEventListener('click', function (event) {
        event.preventDefault();
        event.stopPropagation();
        openRowActions(path, row);
      }, true);
      host.appendChild(button);
    });
  }

  /**
   * Меню действий с чатом. Если сайт отдал своё меню — работаем с ним (там живут
   * «Переименовать» и «Удалить»); если нет — показываем своё с закреплением.
   */
  function openRowActions(path, row) {
    var siteButton = chatRowMenuButton(row);
    if (siteButton) {
      click(siteButton);
      waitForMenu(function (scope) {
        decorateChatMenu();
        if (!menuItem('renameItem', ['rename', 'rename chat', 'переименовать'])) {
          addOwnMenuItem(scope, path);
        }
      });
      return true;
    }
    showOwnMenu(path);
    return true;
  }

  /** Своё меню: только те действия, которые приложение умеет само. */
  function showOwnMenu(path) {
    document.querySelectorAll('.arena-own-menu').forEach(function (node) { node.remove(); });
    var menuBox = document.createElement('div');
    menuBox.className = 'arena-own-menu';
    menuBox.setAttribute('role', 'menu');
    menuBox.style.cssText =
      'position:fixed;z-index:2147483000;min-width:200px;padding:6px;border-radius:14px;' +
      'background:#2a2a2e;color:#e8eaed;box-shadow:0 10px 30px rgba(0,0,0,.5);' +
      'font:14px system-ui,sans-serif;';
    var anchor = (row || {}).getBoundingClientRect ? row.getBoundingClientRect() : null;
    if (anchor) {
      menuBox.style.top = Math.min(anchor.bottom + 4, window.innerHeight - 120) + 'px';
      menuBox.style.right = '12px';
    } else {
      menuBox.style.top = '120px';
      menuBox.style.right = '12px';
    }
    var title = chatTitleFor(path);
    addOwnItem(menuBox, 'Закрепить чат', function () {
      togglePin(path, title);
      closeOwnMenu();
    });
    var copy = document.createElement('a');
    copy.href = path;
    copy.textContent = 'Открыть чат';
    copy.style.cssText = 'display:block;padding:10px 12px;border-radius:10px;color:inherit;text-decoration:none;';
    menuBox.appendChild(copy);
    document.body.appendChild(menuBox);
    setTimeout(function () {
      document.addEventListener('click', closeOwnMenu, { once: true, capture: true });
    }, 0);
  }

  function addOwnItem(box, text, action) {
    var item = document.createElement('button');
    item.type = 'button';
    item.setAttribute('role', 'menuitem');
    item.textContent = text;
    item.style.cssText =
      'display:block;width:100%;text-align:left;padding:10px 12px;border:0;border-radius:10px;' +
      'background:transparent;color:inherit;font:inherit;cursor:pointer;';
    item.addEventListener('click', function (event) {
      event.preventDefault();
      event.stopPropagation();
      action();
    }, true);
    box.appendChild(item);
  }

  /** В чужое меню добавляем закрепление, если сайт не дал ничего полезного. */
  function addOwnMenuItem(scope, path) {
    if (scope.querySelector('[data-arena-role="pin"], [data-arena-role="unpin"]')) return;
    var item = document.createElement('button');
    item.type = 'button';
    item.setAttribute('role', 'menuitem');
    item.setAttribute('data-arena-role', 'pin');
    item.textContent = 'Закрепить чат';
    item.style.cssText = 'display:block;width:100%;text-align:left;padding:10px 12px;border:0;' +
      'background:transparent;color:inherit;font:inherit;cursor:pointer;';
    item.addEventListener('click', function (event) {
      event.preventDefault();
      event.stopPropagation();
      togglePin(path, chatTitleFor(path));
      closeMenu();
    }, true);
    scope.insertBefore(item, scope.firstChild);
  }

  function closeOwnMenu() {
    document.querySelectorAll('.arena-own-menu').forEach(function (node) { node.remove(); });
  }

  /** Название чата по пути: из списка сайта, иначе из заголовка страницы. */
  function chatTitleFor(path) {
    var rows = findAll('sidebarChatRow', ['[data-sidebar="sidebar"] a[href*="/c/"]', 'aside a[href*="/c/"]']);
    for (var i = 0; i < rows.length; i++) {
      if (pathOf(rows[i].getAttribute('href') || '') === pathOf(path)) {
        return norm(rows[i].textContent).replace(/…$/, '').trim() || chatTitleNow();
      }
    }
    return chatTitleNow();
  }

  // ---------- Наблюдатель ----------

  function run() {
    try {
      ensurePanelStyle();
      markSecondary();
      renderPinned(sidebarList());
      decorateChatRows();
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
