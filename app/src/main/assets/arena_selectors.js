/*
 * Единый конфиг селекторов сайта Arena AI (выполняется в WebView, раньше остальных скриптов).
 *
 * Зачем: разметка сайта меняется, и раньше селекторы были размазаны по трём файлам
 * (скин, скрипт шапки, строки в SiteViewModel). Теперь все точки соприкосновения с сайтом
 * описаны в одном объекте CONFIG, а код ищет элементы через ArenaSelectors.
 *
 * Правила заполнения:
 *   css  — CSS-селекторы, от устойчивых (data-, aria-, role-) к запасным (классы);
 *   aria — точные значения aria-label в нижнем регистре;
 *   text — видимый текст в нижнем регистре (на сайте и en, и ru: перевод включён по умолчанию);
 *   href — часть адреса ссылки (например, "/leaderboard").
 *
 * CONFIG — обычный JSON без комментариев и висячих запятых: его читает unit-тест
 * (см. app/src/test/.../SiteSelectorsTest.kt) и проверяет, что все ключи,
 * которые просит код, здесь описаны и у каждого есть хотя бы одна стратегия поиска.
 *
 * При обновлении вёрстки сайта правится только этот файл.
 */
(function () {
  if (window.ArenaSelectors) return;

  var CONFIG = {
    "version": 2,
    "keys": {
      "chromeScopes": {
        "comment": "Шапка сайта и боковая панель: области, где ищем кнопки входа и название",
        "css": ["div.grid.min-h-14", "[data-sidebar=\"sidebar\"]", "header.grid"],
        "aria": [],
        "text": [],
        "href": []
      },
      "header": {
        "comment": "Шапка сайта, в которой сайт показывает название открытого чата",
        "css": ["div.grid.min-h-14", "[data-header]", "header.grid", "header"],
        "aria": [],
        "text": [],
        "href": []
      },
      "titleCandidates": {
        "comment": "Кандидаты в название чата внутри шапки (оценка — в arena_chat_title.js)",
        "css": [
          "[data-chat-title]",
          "[data-perf-target*=\"title\"]",
          "h1",
          "h2",
          "h3",
          "[role=\"heading\"]",
          "[class*=\"title\"]",
          "[class*=\"truncate\"]",
          "span",
          "p",
          "button",
          "a",
          "div"
        ],
        "aria": [],
        "text": [],
        "href": []
      },
      "titleHeading": {
        "comment": "Заголовок чата на странице, если шапки нет",
        "css": ["#chat-area h1", "main h1", "[data-chat-title]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "workspaceControl": {
        "comment": "Кнопка рабочей области (файлы агента): ищем по подписи",
        "css": ["[data-perf-target*=\"workspace\"]", "button[aria-label*=\"workspace\" i]", "button[aria-label*=\"област\" i]"],
        "aria": [],
        "text": ["workspace", "working directory", "рабочая область"],
        "href": []
      },
      "menu": {
        "comment": "Контекстное меню сайта (Radix)",
        "css": ["[role=\"menu\"]", "[data-radix-menu-content]", "[data-radix-popper-content-wrapper] [role=\"menu\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "menuItems": {
        "comment": "Пункты контекстного меню",
        "css": ["[role=\"menuitem\"]", "button", "li"],
        "aria": [],
        "text": [],
        "href": []
      },
      "renameItem": {
        "comment": "Пункт «Переименовать»",
        "css": ["[data-perf-target*=\"rename\"]"],
        "aria": ["rename", "rename chat", "переименовать"],
        "text": ["rename", "rename chat", "переименовать", "переименовать чат"],
        "href": []
      },
      "deleteItem": {
        "comment": "Пункт «Удалить»",
        "css": ["[data-perf-target*=\"delete\"]"],
        "aria": ["delete", "delete chat", "удалить"],
        "text": ["delete", "delete chat", "удалить", "удалить чат"],
        "href": []
      },
      "archiveItem": {
        "comment": "Пункт «В архив»",
        "css": ["[data-perf-target*=\"archive\"]"],
        "aria": ["archive", "архив"],
        "text": ["archive", "archive chat", "архив", "в архив", "архивировать"],
        "href": []
      },
      "pinItem": {
        "comment": "Пункт «Закрепить» (свой пункт добавляет приложение)",
        "css": ["[data-arena-role=\"pin\"]"],
        "aria": ["pin", "закрепить"],
        "text": ["pin", "pin chat", "закрепить", "закрепить чат"],
        "href": []
      },
      "unpinItem": {
        "comment": "Пункт «Открепить»",
        "css": ["[data-arena-role=\"unpin\"]"],
        "aria": ["unpin", "открепить"],
        "text": ["unpin", "открепить", "открепить чат"],
        "href": []
      },
      "confirmDelete": {
        "comment": "Кнопка подтверждения удаления в диалоге сайта",
        "css": ["[role=\"dialog\"] [data-perf-target*=\"confirm\"]", "[role=\"alertdialog\"] button"],
        "aria": [],
        "text": ["delete", "удалить", "yes", "да"],
        "href": []
      },
      "overlayScopes": {
        "comment": "Всплывающие слои: их нажатия принадлежат сайту, сторож жестов их не трогает",
        "css": [
          "[role=\"dialog\"]",
          "[role=\"alertdialog\"]",
          "[data-radix-popper-content-wrapper]",
          "[data-vaul-drawer]",
          "[data-vaul-handle]",
          "[role=\"listbox\"]",
          "[role=\"menu\"]"
        ],
        "aria": [],
        "text": [],
        "href": []
      },
      "inputScopes": {
        "comment": "Поля ввода и системные списки: жесты там обрабатывает сайт",
        "css": ["[contenteditable=\"true\"]", "input", "textarea", "select", "[role=\"combobox\"]", "[role=\"option\"]", "[aria-haspopup]", "form"],
        "aria": [],
        "text": [],
        "href": []
      },
      "sidebar": {
        "comment": "Боковая панель сайта",
        "css": ["[data-sidebar=\"sidebar\"]", "aside", "nav[aria-label*=\"sidebar\" i]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "sidebarToggle": {
        "comment": "Кнопка открытия боковой панели",
        "css": [
          "[data-perf-target=\"sidebar_toggle\"]",
          "button[aria-label=\"Open sidebar\"]",
          "button[aria-label*=\"sidebar\" i]",
          "[data-sidebar=\"trigger\"]"
        ],
        "aria": ["open sidebar", "открыть боковую панель", "меню"],
        "text": [],
        "href": []
      },
      "sidebarChatRow": {
        "comment": "Строка чата в боковой панели",
        "css": [
          "[data-sidebar=\"sidebar\"] a[href*=\"/c/\"]",
          "[data-sidebar=\"sidebar\"] a[href*=\"/chat\"]",
          "aside a[href*=\"/c/\"]",
          "[data-sidebar=\"sidebar\"] [data-chat-id]"
        ],
        "aria": [],
        "text": [],
        "href": ["/c/"]
      },
      "sidebarChatMenuButton": {
        "comment": "Кнопка «⋯» у строки чата",
        "css": [
          ".peer\\/menu-button",
          "button[aria-label*=\"more\" i]",
          "button[aria-label*=\"ещё\" i]",
          "button[aria-label*=\"options\" i]",
          "[data-perf-target*=\"chat-menu\"]",
          "[data-sidebar=\"sidebar\"] button[aria-haspopup=\"menu\"]"
        ],
        "aria": ["more", "ещё", "chat options", "действия с чатом"],
        "text": [],
        "href": []
      },
      "sidebarNewChat": {
        "comment": "Пункт «Новый чат» в боковой панели",
        "css": ["[data-perf-target*=\"new-chat\"]", "a[href=\"/chat\"]"],
        "aria": ["new chat", "новый чат"],
        "text": ["new chat", "новый чат"],
        "href": ["/chat"]
      },
      "sidebarMore": {
        "comment": "Пункт «Ещё» в боковой панели",
        "css": ["[data-perf-target*=\"more\"]"],
        "aria": ["see more", "view more", "ещё"],
        "text": ["see more", "view more", "show more", "ещё", "показать ещё"],
        "href": []
      },
      "sidebarRating": {
        "comment": "Пункт «Рейтинг» — его прячем под «Ещё»",
        "css": ["a[href*=\"/leaderboard\"]", "[data-perf-target*=\"leaderboard\"]", "a[href*=\"/rating\"]"],
        "aria": ["leaderboard", "rating", "рейтинг"],
        "text": ["leaderboard", "rating", "рейтинг", "рейтинг моделей"],
        "href": ["/leaderboard", "/rating"]
      },
      "sidebarInbox": {
        "comment": "Пункт «Inbox» — его прячем под «Ещё»",
        "css": ["a[href*=\"/inbox\"]", "[data-perf-target*=\"inbox\"]"],
        "aria": ["inbox", "инбокс", "входящие"],
        "text": ["inbox", "инбокс", "входящие"],
        "href": ["/inbox"]
      },
      "sidebarSearch": {
        "comment": "Пункт «Поиск» — его прячем под «Ещё»",
        "css": ["a[href*=\"/search\"]", "[data-perf-target*=\"search\"]"],
        "aria": ["search", "поиск"],
        "text": ["search", "поиск"],
        "href": ["/search"]
      },
      "chatLinks": {
        "comment": "Ссылки на чаты в боковой панели (список для шапки и закреплённых)",
        "css": ["[data-sidebar=\"sidebar\"] a[href]", "aside a[href]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "chatArea": {
        "comment": "Область чата",
        "css": ["#chat-area", "main", "[role=\"main\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "scrollerAreas": {
        "comment": "Потенциальные прокручиваемые контейнеры страницы",
        "css": ["main", "#chat-area", "[role=\"main\"]", "[class*=\"scroll\"]", "[class*=\"chat\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "inputForm": {
        "comment": "Форма поля ввода (в ней кнопка выбора модели)",
        "css": ["form.relative.w-full", "#chat-area form", "main form"],
        "aria": [],
        "text": [],
        "href": []
      },
      "modelSheet": {
        "comment": "Лист выбора модели: нижняя панель на телефоне, поппер на десктопе",
        "css": ["[data-radix-popper-content-wrapper]", "[role=\"listbox\"]", "[role=\"menu\"]", "[data-vaul-drawer]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "drawers": {
        "comment": "Все нижние панели и диалоги сайта",
        "css": ["[data-vaul-drawer]", "[role=\"dialog\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "modelRows": {
        "comment": "Строки в листе выбора модели",
        "css": ["[role=\"option\"]", "li", "a[href*=\"model\"]", "button[data-model]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "chatControls": {
        "comment": "Кнопки и списки в области чата (для диагностики)",
        "css": ["#chat-area button", "#chat-area [role=\"combobox\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "stopScope": {
        "comment": "Где искать кнопку «Остановить» — признак идущей генерации",
        "css": ["#chat-area button", "main button", "form button", "[data-testid*=\"stop\"]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "stopLabels": {
        "comment": "Подписи кнопки остановки генерации",
        "css": [],
        "aria": ["stop", "stop generation", "остановить", "остановить генерацию"],
        "text": ["stop", "stop generation", "остановить", "остановить генерацию", "стоп"],
        "href": []
      },
      "bottomScope": {
        "comment": "Где искать липкую кнопку «вниз», которую прячем на время перемотки",
        "css": ["#chat-area button", "main button"],
        "aria": [],
        "text": [],
        "href": []
      },
      "scrollToBottomLabels": {
        "comment": "Подписи кнопки «вниз» сайта",
        "css": [],
        "aria": ["scroll to bottom", "прокрутить вниз", "к последнему сообщению"],
        "text": ["scroll to bottom", "прокрутить вниз", "к последнему сообщению"],
        "href": []
      },
      "loginButtons": {
        "comment": "Кнопки входа и регистрации",
        "css": ["[data-perf-target*=\"login\"]", "[data-perf-target*=\"signup\"]"],
        "aria": ["log in", "sign in", "sign up", "войти", "регистрация"],
        "text": ["log in", "sign in", "sign up", "sign up for free", "войти", "регистрация", "бесплатная регистрация"],
        "href": []
      },
      "userMessage": {
        "comment": "Сообщения пользователя",
        "css": ["[data-evaluation-user-message]"],
        "aria": [],
        "text": [],
        "href": []
      },
      "userBubble": {
        "comment": "«Пузырь» сообщения пользователя",
        "css": ["p.max-w-prose", "p.bg-surface-raised", ".max-w-prose", ".w-fit"],
        "aria": [],
        "text": [],
        "href": []
      },
      "turnSelectors": {
        "comment": "Блоки переписки: от точных признаков к эвристике (используется стрелками)",
        "css": [
          "[data-turn]",
          "[data-message-id]",
          "[data-message-author-role]",
          "[data-evaluation-user-message]",
          "[data-testid=\"message\"]",
          "[data-testid*=\"conversation-turn\"]",
          "[data-testid*=\"message\"]",
          "article",
          "[class*=\"message\"]"
        ],
        "aria": [],
        "text": [],
        "href": []
      },
      "turnContainers": {
        "comment": "Контейнеры переписки для поиска «ленты диалога»",
        "css": ["div", "main", "section"],
        "aria": [],
        "text": [],
        "href": []
      },
      "turnBlocks": {
        "comment": "Запасной поиск реплик по геометрии",
        "css": ["div", "section"],
        "aria": [],
        "text": [],
        "href": []
      },
      "greeting": {
        "comment": "Приветствие на пустом экране нового чата",
        "css": ["h1.header-5xl", ".header-5xl", "p.text-2xl.sm\\:text-5xl", "[data-greeting]"],
        "aria": [],
        "text": ["what would you like to do?", "how can i help you today?"],
        "href": []
      }
    }
  };

  /** Подписи кнопок, которые приложение ищет по тексту. */
  var KEYS = CONFIG.keys;

  function norm(node) {
    var raw = node && (node.innerText || node.textContent) || '';
    return String(raw).replace(/\s+/g, ' ').trim().toLowerCase();
  }

  function entry(key) {
    return KEYS[key] || null;
  }

  /** CSS-селекторы ключа (или запасной список, если ключа нет). */
  function css(key, fallback) {
    var e = entry(key);
    if (e && e.css && e.css.length) return e.css.slice();
    return (fallback || []).slice();
  }

  /** Подписи (aria-label и текст) в нижнем регистре. */
  function labels(key, fallback) {
    var e = entry(key);
    var out = [];
    if (e) {
      if (e.aria) out = out.concat(e.aria);
      if (e.text) out = out.concat(e.text);
    }
    return (out.length ? out : (fallback || [])).map(function (item) {
      return String(item).toLowerCase();
    });
  }

  function textLabels(key, fallback) {
    var e = entry(key);
    if (e && e.text && e.text.length) return e.text.map(function (item) { return String(item).toLowerCase(); });
    return (fallback || []).map(function (item) { return String(item).toLowerCase(); });
  }

  function hrefs(key, fallback) {
    var e = entry(key);
    if (e && e.href && e.href.length) return e.href.slice();
    return (fallback || []).slice();
  }

  function safeQuery(scope, selector) {
    try {
      return scope.querySelector(selector);
    } catch (error) {
      return null;
    }
  }

  function safeQueryAll(scope, selector, limit) {
    var out = [];
    try {
      var list = scope.querySelectorAll(selector);
      for (var i = 0; i < list.length && out.length < (limit || 500); i++) out.push(list[i]);
    } catch (error) {
      /* некорректный селектор после обновления сайта не должен ломать страницу */
    }
    return out;
  }

  /** Первое совпадение по css → aria-label → тексту → адресу ссылки. */
  function find(key, scope) {
    var root = scope || document;
    var list = css(key);
    for (var i = 0; i < list.length; i++) {
      var node = safeQuery(root, list[i]);
      if (node) return node;
    }
    var found = byLabel(key, root);
    if (found) return found;
    return byText(key, root) || byHref(key, root);
  }

  /** Все совпадения по любому из признаков, без дублей. */
  function findAll(key, scope) {
    var root = scope || document;
    var out = [];
    var seen = [];
    function add(node) {
      if (!node || seen.indexOf(node) >= 0) return;
      seen.push(node);
      out.push(node);
    }
    css(key).forEach(function (selector) {
      safeQueryAll(root, selector).forEach(add);
    });
    byLabelAll(key, root).forEach(add);
    byTextAll(key, root).forEach(add);
    byHrefAll(key, root).forEach(add);
    return out;
  }

  function byLabelAll(key, root) {
    var out = [];
    labels(key).forEach(function (label) {
      safeQueryAll(root, '[aria-label="' + String(label).replace(/"/g, '\\"') + '" i]').forEach(function (node) {
        out.push(node);
      });
      safeQueryAll(root, '[title="' + String(label).replace(/"/g, '\\"') + '" i]').forEach(function (node) {
        out.push(node);
      });
    });
    return out;
  }

  function byLabel(key, root) {
    var all = byLabelAll(key, root);
    return all.length ? all[0] : null;
  }

  /** Сравнение подписи: точное совпадение или подпись с числом/суффиксом. */
  function textMatches(node, phrase) {
    var text = norm(node);
    if (!text) return false;
    if (text === phrase) return true;
    if (text.indexOf(phrase) !== 0) return false;
    // «Inbox 3», «Рейтинг • 12» — подпись с продолжением, но не другое слово.
    var rest = text.charAt(phrase.length);
    return !/[a-zа-яё]/.test(rest);
  }

  function clickable(list) {
    var tags = ['button', 'a', '[role="menuitem"]', '[role="button"]', '[role="option"]', '[role="tab"]', 'li', 'span', 'div'];
    var out = [];
    tags.forEach(function (tag) {
      safeQueryAll(list, tag, 2000).forEach(function (node) { out.push(node); });
    });
    return out;
  }

  function byTextAll(key, root) {
    var phrases = textLabels(key);
    if (!phrases.length) return [];
    var nodes = clickable(root);
    var matched = [];
    for (var i = 0; i < nodes.length; i++) {
      var node = nodes[i];
      for (var p = 0; p < phrases.length; p++) {
        if (textMatches(node, phrases[p])) {
          matched.push(node);
          break;
        }
      }
    }
    // Оставляем самые «внутренние» совпадения: контейнер с тем же текстом не нужен.
    return matched.filter(function (node) {
      for (var j = 0; j < matched.length; j++) {
        if (matched[j] !== node && node.contains(matched[j])) return false;
      }
      return true;
    }).sort(function (a, b) {
      return norm(a).length - norm(b).length;
    });
  }

  function byText(key, root) {
    var all = byTextAll(key, root);
    return all.length ? all[0] : null;
  }

  function byHrefAll(key, root) {
    return hrefs(key).reduce(function (acc, part) {
      return acc.concat(safeQueryAll(root, 'a[href*="' + String(part).replace(/"/g, '\\"') + '"]'));
    }, []);
  }

  function byHref(key, root) {
    var all = byHrefAll(key, root);
    return all.length ? all[0] : null;
  }

  /** Строка CSS для closest(): все признаки ключа сразу. */
  function closestList(key, fallback) {
    var parts = css(key);
    labels(key).forEach(function (label) {
      parts.push('[aria-label="' + String(label).replace(/"/g, '\\"') + '" i]');
    });
    return (parts.length ? parts : (fallback || [])).join(', ');
  }

  /** Гарантированная строка CSS (для querySelector) — без пустого значения. */
  function cssList(key, fallback) {
    var list = css(key, fallback);
    return list.filter(function (item) { return !!item; });
  }

  /** Диагностика: сколько элементов нашлось по каждому ключу конфига. */
  function report() {
    var found = {};
    var missing = [];
    var out = [];
    Object.keys(KEYS).forEach(function (key) {
      var count = findAll(key).length;
      found[key] = count;
      if (!count) missing.push(key);
      out.push(key + '=' + count);
    });
    return JSON.stringify({
      version: CONFIG.version,
      total: Object.keys(KEYS).length,
      missing: missing,
      found: found,
      summary: out.join(' ')
    });
  }

  window.ArenaSelectors = {
    version: CONFIG.version,
    raw: CONFIG,
    keys: function () { return Object.keys(KEYS); },
    entry: entry,
    css: cssList,
    labels: labels,
    text: textLabels,
    hrefs: hrefs,
    find: find,
    findAll: findAll,
    byText: byText,
    closestList: closestList,
    normalize: norm,
    report: report
  };

  /** Строковый отчёт для «Проверки сайта». */
  window.__arenaSelectorsReport = function () {
    try {
      return window.ArenaSelectors.report();
    } catch (error) {
      return '';
    }
  };
})();
