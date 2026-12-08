/*
 * Стиль Gemini для сайта Arena AI внутри приложения (выполняется в WebView).
 *
 * 1. Подключает arena_gemini_skin.css: цвета, шрифты и формы как в Gemini. Структура сайта,
 *    расположение кнопок и функционал не меняются.
 * 2. Блокирует горизонтальное движение, как только жест стал вертикальным: прокрутка ответа
 *    не должна «застревать» и открывать боковую панель.
 *
 * Скрипт рассчитан на запуск в самом начале загрузки страницы. Он идемпотентен: повторный
 * запуск ничего не делает. При любой ошибке сайт продолжает работать как обычно.
 */
(function () {
  if (window.__arenaGeminiSkin) return;
  var host = (location.hostname || '').toLowerCase();
  if (host !== 'arena.ai' && !/\.arena\.ai$/.test(host)) return;
  window.__arenaGeminiSkin = true;

  var CSS = /*__ARENA_SKIN_CSS__*/"";
  var STYLE_ID = 'arena-gemini-skin';

  function safely(fn) {
    try {
      fn();
    } catch (error) {
      /* интерфейс сайта важнее оформления */
    }
  }

  // ---------- Селекторы сайта ----------
  //
  // Все точки соприкосновения с разметкой сайта описаны в arena_selectors.js.
  // Здесь только доступ к ним: если конфиг почему-то не загрузился, работают
  // запасные списки, переданные вторым аргументом; иначе скин продолжает жить.

  var SEL = window.ArenaSelectors || null;

  function selCss(key, fallback) {
    if (SEL && typeof SEL.css === 'function') {
      var list = SEL.css(key, fallback);
      if (list && list.length) return list;
    }
    return fallback || [];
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
    for (var i = 0; i < (fallback || []).length; i++) {
      var node = document.querySelector(fallback[i]);
      if (node) return node;
    }
    return null;
  }

  function selQueryAll(root, list) {
    var out = [];
    (list || []).forEach(function (selector) {
      var nodes;
      try {
        nodes = (root || document).querySelectorAll(selector);
      } catch (error) {
        return;
      }
      for (var i = 0; i < nodes.length; i++) {
        if (out.indexOf(nodes[i]) < 0) out.push(nodes[i]);
      }
    });
    return out;
  }

  /** Ближайший предок, подходящий под признаки ключа конфига. */
  function selClosest(node, key, fallback) {
    if (!node || !node.closest) return null;
    var selector = null;
    if (SEL && typeof SEL.closestList === 'function') selector = SEL.closestList(key, fallback);
    if (!selector) selector = (fallback || []).join(', ');
    if (!selector) return null;
    try {
      return node.closest(selector);
    } catch (error) {
      return null;
    }
  }

  /** Подпись элемента похожа на одну из подписей ключа (для кнопок без точного текста). */
  function labelMatches(node, labels) {
    var raw = [
      node.getAttribute('aria-label'),
      node.getAttribute('title'),
      node.textContent
    ].join(' ').replace(/\s+/g, ' ').trim().toLowerCase();
    if (!raw) return false;
    for (var i = 0; i < labels.length; i++) {
      if (raw.indexOf(labels[i]) >= 0) return true;
    }
    return false;
  }

  // ---------- Подключение стилей ----------

  function addStyle() {
    if (!CSS) return true;
    if (document.getElementById(STYLE_ID)) return true;
    var root = document.documentElement;
    if (!root) return false;
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.setAttribute('data-arena', 'gemini-skin');
    style.appendChild(document.createTextNode(CSS));
    (document.head || root).appendChild(style);
    return true;
  }

  if (!addStyle()) {
    // Скрипт выполняется раньше, чем создан <html>: ждём появления корневого элемента.
    try {
      var pending = new MutationObserver(function () {
        if (addStyle()) pending.disconnect();
      });
      pending.observe(document, { childList: true });
    } catch (error) {
      document.addEventListener('DOMContentLoaded', addStyle);
    }
  }

  // ---------- Разметка элементов, которые нельзя отличить по классам ----------

  var LOGIN = /^(log in|sign in|войти)$/i;
  var SIGNUP = /^(sign up for free|sign up|регистрация|бесплатная регистрация)$/i;
  var NOT_MODEL = /^(send|send message|stop|stop generation|отправить|остановить)$/i;
  var seen = typeof WeakSet === 'function' ? new WeakSet() : null;

  function setRole(el, name) {
    if (el.getAttribute('data-arena-role') !== name) el.setAttribute('data-arena-role', name);
  }

  function hasBackground(el) {
    var color = getComputedStyle(el).backgroundColor;
    return !!color && color !== 'transparent' && color !== 'rgba(0, 0, 0, 0)';
  }

  /** «Пузырь» сообщения пользователя: сам элемент или вложенный абзац с фоном. */
  function findBubble(el) {
    var bubbleSelectors = selCss('userBubble', ['p.max-w-prose', 'p.bg-surface-raised', '.max-w-prose', '.w-fit']);
    try {
      if (el.matches(bubbleSelectors.join(', '))) return hasBackground(el) ? el : null;
    } catch (error) {
      /* несовпадение селектора не должно ломать оформление */
    }
    var direct = null;
    for (var b = 0; b < bubbleSelectors.length && !direct; b++) {
      direct = el.querySelector(bubbleSelectors[b]);
    }
    if (direct && hasBackground(direct)) return direct;
    var paragraphs = el.querySelectorAll('p');
    for (var i = 0; i < paragraphs.length; i++) {
      if (hasBackground(paragraphs[i])) return paragraphs[i];
    }
    return null;
  }

  function markModelButton(form) {
    var toolbar = form.querySelector('.border-t');
    var right = toolbar && toolbar.lastElementChild;
    if (!right) return;
    var buttons = right.querySelectorAll('button');
    for (var i = 0; i < buttons.length; i++) {
      var text = (buttons[i].textContent || '').replace(/\s+/g, ' ').trim();
      if (text && !NOT_MODEL.test(text)) {
        setRole(buttons[i], 'model');
        return;
      }
    }
  }

  function decorate() {
    var root = document.documentElement;
    if (!root) return;
    // Сайт умеет светлую тему, приложение всегда тёмное — как Gemini.
    if (!root.classList.contains('dark')) root.classList.add('dark');
    if (!addStyle()) return;

    // Кнопки входа в шапке и в боковой панели: области и подписи — из конфига селекторов.
    var loginLabels = selLabels('loginButtons', ['log in', 'sign in', 'sign up', 'войти', 'регистрация']);
    var scopes = selQueryAll(root, selCss('chromeScopes', ['.grid.min-h-14', '[data-sidebar="sidebar"]']));
    for (var s = 0; s < scopes.length; s++) {
      var buttons = scopes[s].querySelectorAll('button');
      for (var i = 0; i < buttons.length; i++) {
        var text = (buttons[i].textContent || '').replace(/\s+/g, ' ').trim();
        if (!text || !labelMatches(buttons[i], loginLabels)) continue;
        if (LOGIN.test(text)) setRole(buttons[i], 'login');
        else if (SIGNUP.test(text)) setRole(buttons[i], 'signup');
      }
    }

    var form = selFind('inputForm', ['form.relative.w-full']);
    if (form) {
      markModelButton(form);
      watchModelButton(form);
    }

    var messages = selQueryAll(root, selCss('userMessage', ['[data-evaluation-user-message]']));
    for (var j = 0; j < messages.length; j++) {
      var message = messages[j];
      if (seen) {
        if (seen.has(message)) continue;
        seen.add(message);
      }
      var bubble = findBubble(message);
      if (bubble && !bubble.classList.contains('arena-gemini-user-bubble')) {
        bubble.classList.add('arena-gemini-user-bubble');
      }
    }
  }

  /** Сообщение в приложение (если оно слушает) для «Проверки сайта». */
  function report(kind, detail) {
    try {
      if (window.ArenaAndroid && typeof window.ArenaAndroid.report === 'function') {
        window.ArenaAndroid.report(kind, String(detail || '').slice(0, 300));
      }
    } catch (error) {
      /* приложение может быть не готово — не мешаем сайту */
    }
  }

  /** Лист выбора модели: на телефоне это нижняя панель (Vaul), на десктопе — поппер Radix. */
  function modelSheet() {
    var sheet = selFind('modelSheet', ['[data-radix-popper-content-wrapper]', '[role="listbox"]', '[role="menu"]']);
    if (sheet) return sheet;
    var drawers = selQueryAll(document, selCss('drawers', ['[data-vaul-drawer]', '[role="dialog"]']));
    for (var i = drawers.length - 1; i >= 0; i--) {
      var box = drawers[i].getBoundingClientRect();
      if (box.height < 180) continue;
      var text = (drawers[i].textContent || '').toLowerCase();
      if (text.indexOf('search models') >= 0 || text.indexOf('поиск моделей') >= 0 ||
          text.indexOf('top text models') >= 0 || text.indexOf('mention a model') >= 0 ||
          text.indexOf('model') >= 0) {
        return drawers[i];
      }
    }
    return null;
  }

  function menuOpen() {
    return !!modelSheet();
  }

  /** Модели в списке: строки листа и признак «ничего не найдено». */
  function modelRows() {
    var sheet = modelSheet();
    if (!sheet) return { rows: 0, empty: false, search: '', text: '' };
    var inputs = sheet.querySelectorAll('input');
    var search = '';
    for (var i = 0; i < inputs.length; i++) {
      if (inputs[i].value) search += inputs[i].value.slice(0, 40) + ' ';
    }
    var text = (sheet.innerText || '').replace(/\s+/g, ' ');
    var rows = selQueryAll(sheet, selCss('modelRows', ['[role="option"]', 'li', 'a[href*="model"]', 'button[data-model]'])).length;
    var empty = /no models found|модели не найдены|ничего не найдено/i.test(text);
    return { rows: rows, empty: empty, search: search, text: text.slice(0, 160) };
  }

  /** Страховка: если после нажатия «Модель» меню так и не появилось, об этом узнает приложение. */
  function watchModelButton(form) {
    var buttons = form.querySelectorAll('button[data-arena-role="model"]');
    for (var i = 0; i < buttons.length; i++) {
      var button = buttons[i];
      if (button.__arenaModelWatch) continue;
      button.__arenaModelWatch = true;
      button.addEventListener('click', function () {
        setTimeout(function () {
          if (!menuOpen()) {
            report('model', 'меню модели не открылось после нажатия');
            return;
          }
          var state = modelRows();
          if (state.empty) {
            report('model-empty', 'строк: ' + state.rows + ', поиск: «' + state.search.trim() + '», лист: ' + state.text);
          }
        }, 1200);
      }, false);
    }
  }

  // Ошибки самой страницы складываем в журнал приложения: по ним видно, что мешает.
  window.addEventListener('error', function (event) {
    report('js', (event.message || 'error') + ' @ ' + (event.filename || '?') + ':' + (event.lineno || 0));
  }, true);

  /** Сведения для пункта «Проверка сайта» в приложении. */
  window.__arenaGeminiSkinInfo = function () {
    try {
      var model = document.querySelector('[data-arena-role="model"]');
      var controls = selQueryAll(document, selCss('chatControls', ['#chat-area button', '#chat-area [role="combobox"]']));
      var none = 0;
      for (var i = 0; i < controls.length; i++) {
        if (getComputedStyle(controls[i]).touchAction === 'none') none++;
      }
      var sheet = modelSheet();
      var rows = sheet ? modelRows() : null;
      var drawers = selQueryAll(document, selCss('drawers', ['[data-vaul-drawer]', '[role="dialog"]'])).length;
      return [
        'Скин: ' + (document.getElementById(STYLE_ID) ? 'да' : 'нет'),
        'Перевод: ' + (window.__arenaRuTranslator ? 'да' : 'нет'),
        'Кнопка модели: ' + (model ? 'да — ' + (model.textContent || '').trim().slice(0, 24) : 'не найдена'),
        'Лист модели: ' + (sheet ? 'открыт' : 'закрыт') + ', панелей на странице: ' + drawers,
        rows ? 'Строк в листе: ' + rows.rows + ', «ничего не найдено»: ' + (rows.empty ? 'да' : 'нет') : '',
        rows && rows.search ? 'В поиске листа: «' + rows.search.trim() + '»' : '',
        rows && rows.text ? 'Текст листа: ' + rows.text.slice(0, 120) : '',
        'Кнопок в чате: ' + controls.length + ', с touch-action:none: ' + none,
        'Экран: ' + window.innerWidth + '×' + window.innerHeight + ', DPR ' + (window.devicePixelRatio || 1),
      ].filter(Boolean).join('\n');
    } catch (error) {
      return 'Ошибка сбора сведений: ' + error;
    }
  };

  var scheduled = false;
  function schedule() {
    if (scheduled) return;
    scheduled = true;
    var run = function () {
      scheduled = false;
      safely(decorate);
    };
    if (typeof requestAnimationFrame === 'function') requestAnimationFrame(run);
    else setTimeout(run, 16);
  }

  function observe() {
    var root = document.documentElement;
    if (!root) return;
    try {
      new MutationObserver(schedule).observe(root, { childList: true, subtree: true });
    } catch (error) {
      /* без наблюдателя разметка обновится только при следующей загрузке */
    }
  }

  safely(decorate);
  observe();
  document.addEventListener('DOMContentLoaded', function () {
    safely(decorate);
    observe();
  });
  window.addEventListener('load', schedule);

  // ---------- Блокировка горизонтального движения ----------

  var THRESHOLD = 8; // px: после них направление жеста считается выбранным
  var TAP_SLOP = 14; // px: меньше — это нажатие, а не прокрутка
  var gesture = { active: false, touch: false, x: 0, y: 0, axis: null, block: false };

  function coversScreen(el) {
    if (getComputedStyle(el).position !== 'fixed') return false;
    var rect = el.getBoundingClientRect();
    return rect.width >= window.innerWidth * 0.95 && rect.height >= window.innerHeight * 0.95;
  }

  /** Жест начался в области чата? Поля ввода, диалоги и свои обработчики жестов не трогаем. */
  function inChat(target) {
    if (!target || target.nodeType !== 1 || !target.closest) return false;
    if (!target.closest('#chat-area')) return false;
    // Всплывающие слои сайта (диалоги, попперы, нижние панели) — не наша зона.
    if (selClosest(target, 'overlayScopes', ['[role="dialog"]', '[data-radix-popper-content-wrapper]', '[data-vaul-drawer]'])) {
      return false;
    }
    // Поле ввода со всеми кнопками («Модель», «+», режим, «Отправить») и любые выпадающие
    // списки: их нажатия принадлежат сайту, сторож такие жесты не глушит.
    if (selClosest(target, 'inputScopes', ['form', '[contenteditable="true"]', 'input', '[role="combobox"]'])) {
      return false;
    }
    for (var el = target, depth = 0; el && depth < 12; el = el.parentElement, depth++) {
      if (getComputedStyle(el).touchAction === 'none') return false;
      if (depth < 6 && coversScreen(el)) return false;
    }
    return true;
  }

  function begin(x, y, target) {
    gesture.active = true;
    gesture.x = x;
    gesture.y = y;
    gesture.axis = null;
    gesture.block = inChat(target);
  }

  function track(x, y) {
    if (!gesture.active || gesture.axis) return;
    var dx = Math.abs(x - gesture.x);
    var dy = Math.abs(y - gesture.y);
    if (dx < THRESHOLD && dy < THRESHOLD) return;
    // Мелкое дрожание пальца при нажатии — это тап, а не жест: события не глушим.
    if (dx < TAP_SLOP && dy < TAP_SLOP) {
      gesture.axis = 'tap';
      return;
    }
    // При равенстве побеждает вертикаль: прокрутка важнее боковой панели.
    gesture.axis = dy >= dx ? 'y' : 'x';
  }

  /** Жест уже вертикальный — горизонтальное движение запрещено до его конца. */
  function locked() {
    return gesture.active && gesture.block && gesture.axis === 'y';
  }

  function reset() {
    gesture.active = false;
    gesture.touch = false;
    gesture.axis = null;
  }

  function isTouchPointer(e) {
    return e.pointerType === 'touch' || e.pointerType === 'pen';
  }

  function onTouchStart(e) {
    if (!e.touches || e.touches.length !== 1) {
      // Несколько пальцев (масштаб): направление не выбираем.
      gesture.active = false;
      gesture.axis = null;
      gesture.touch = true;
      return;
    }
    gesture.touch = true;
    begin(e.touches[0].clientX, e.touches[0].clientY, e.target);
  }

  function onTouchMove(e) {
    if (!gesture.active || !e.touches || e.touches.length !== 1) return;
    track(e.touches[0].clientX, e.touches[0].clientY);
    if (locked()) e.stopImmediatePropagation();
  }

  function onTouchEnd(e) {
    if (locked()) e.stopImmediatePropagation();
    if (!e.touches || e.touches.length === 0) reset();
  }

  function onPointerDown(e) {
    if (!isTouchPointer(e) || !e.isPrimary) return;
    begin(e.clientX, e.clientY, e.target);
  }

  function onPointerMove(e) {
    if (!isTouchPointer(e) || !e.isPrimary || !gesture.active) return;
    track(e.clientX, e.clientY);
    if (locked()) e.stopImmediatePropagation();
  }

  function onPointerUp(e) {
    if (!isTouchPointer(e) || !e.isPrimary) return;
    if (locked()) e.stopImmediatePropagation();
    // Сенсорные экраны присылают ещё touchend — сбрасываем после него.
    if (!gesture.touch) reset();
  }

  function onPointerCancel(e) {
    if (isTouchPointer(e) && e.isPrimary && !gesture.touch) reset();
  }

  // Слушатели только читают события (passive) и никогда не отменяют прокрутку браузера.
  // capture: true — сторож срабатывает раньше сайта, иначе боковая панель успевает поехать.
  var options = { capture: true, passive: true };
  window.addEventListener('touchstart', onTouchStart, options);
  window.addEventListener('touchmove', onTouchMove, options);
  window.addEventListener('touchend', onTouchEnd, options);
  window.addEventListener('touchcancel', onTouchEnd, options);
  window.addEventListener('pointerdown', onPointerDown, options);
  window.addEventListener('pointermove', onPointerMove, options);
  window.addEventListener('pointerup', onPointerUp, options);
  window.addEventListener('pointercancel', onPointerCancel, options);

  // ---------- Автоскролл к началу готового ответа ----------
  //
  // Пока модель генерирует ответ, сайт сам держит экран у конца текста. Как только ответ
  // готов, приложение перематывает экран к началу этого ответа — не нужно скроллить вручную.
  // Признак генерации не документирован: кнопка «Остановить» появляется на время потока
  // и исчезает, когда ответ закончен. Её появление и исчезновение — сигнал.

  var STOP_TEXT = /^(stop|stop generation|остановить|остановить генерацию|стоп)$/i;

  /**
   * Сообщения чата. Разметка сайта меняется, поэтому перебираем несколько признаков:
   * сначала точные атрибуты, затем крупные блоки внутри прокручиваемой области чата.
   */
  /**
   * Блоки, на которые делится переписка. Порядок — от точных признаков к запасным:
   * сайт может отдавать data-testid="message" или data-turn, а может и ничего — тогда
   * остаётся геометрия. Один и тот же список используют и подъём, и диагностика,
   * поэтому «turns» в отчёте всегда совпадает с тем, по чему прыгает стрелка.
   */
  var TURN_SELECTORS = selCss('turnSelectors', [
    '[data-turn]',
    '[data-message-id]',
    '[data-message-author-role]',
    '[data-evaluation-user-message]',
    '[data-testid="message"]',
    '[data-testid*="conversation-turn"]',
    '[data-testid*="message"]',
    'article',
    '[class*="message"]'
  ]);

  /** Сколько всего прокрутки в элементе. */
  function scrollableBox(el) {
    if (!el || el === document.body || el === document.documentElement) return false;
    try {
      var style = getComputedStyle(el);
      return el.scrollHeight > el.clientHeight + 24 &&
        (style.overflowY === 'auto' || style.overflowY === 'scroll' || style.overflowY === 'overlay');
    } catch (error) {
      return false;
    }
  }

  /** Главная прокручиваемая область чата: ищем по высоте содержимого, а не по id. */
  function chatScroller() {
    var best = null;
    var bestScore = 0;
    var areas = selQueryAll(document, selCss('scrollerAreas', ['main', '#chat-area', '[role="main"]', '[class*="scroll"]', '[class*="chat"]']));
    for (var i = 0; i < areas.length; i++) {
      var el = areas[i];
      if (!scrollableBox(el)) continue;
      var score = el.scrollHeight;
      if (el.id === 'chat-area' || el.getAttribute('role') === 'main' || el.tagName === 'MAIN') score += 10000;
      if (score > bestScore) {
        best = el;
        bestScore = score;
      }
    }
    if (best) return best;
    var doc = document.scrollingElement || document.documentElement;
    return doc;
  }

  /** Все контейнеры, которые надо прокрутить, чтобы сообщение встало к верху. */
  function scrollContainers(node) {
    var containers = [];
    for (var el = node && node.parentElement; el; el = el.parentElement) {
      if (scrollableBox(el)) containers.push(el);
    }
    var main = chatScroller();
    if (main && containers.indexOf(main) < 0) containers.unshift(main);
    var doc = document.scrollingElement || document.documentElement;
    if (containers.indexOf(doc) < 0) containers.push(doc);
    return containers;
  }

  /** Убираем вложенные узлы: остаются только внешние блоки. */
  function outerOnly(list) {
    var outer = [];
    for (var j = 0; j < list.length; j++) {
      var nested = false;
      for (var k = 0; k < list.length; k++) {
        if (j !== k && list[k] !== list[j] && list[k].contains(list[j])) { nested = true; break; }
      }
      if (!nested) outer.push(list[j]);
    }
    return outer;
  }

  /** В блоке есть настоящий текст, а не только подпись или иконка. */
  function hasRealText(node) {
    var text = (node.innerText || '').replace(/\s+/g, ' ').trim();
    if (text.length >= 40) return true;
    return text.length >= 8 && node.getBoundingClientRect().height >= 60;
  }

  /** Видимая область переписки: прокручиваемый контейнер или сам документ. */
  function chatBox() {
    var box = chatScroller();
    if (!box || box === document.scrollingElement || box === document.documentElement) {
      return document.body;
    }
    return box;
  }

  /**
   * Реплики: один блок = одно сообщение чата.
   * 1) точные признаки разметки; 2) если их нет — лента из одинаковых крупных детей
   * одного контейнера (абзацы отсекаются требованием к высоте и похожести блоков).
   * Результат кэшируется на 400 мс: подъём и диагностика не пересчитывают DOM дважды.
   */
  var TURN_CACHE = { at: 0, nodes: [], how: 'none' };

  function turnScan() {
    var box = chatBox();
    if (!box) return { nodes: [], how: 'none' };

    // 1. Лента, размеченная как реплики: сообщение пользователя и ответ модели вместе.
    //    Сайт может отдавать только [data-evaluation-user-message] — это лишь его половина,
    //    такой список берём, только если он покрывает почти всю переписку.
    var official = null;
    for (var c = 0; c < TURN_SELECTORS.length; c++) {
      var list = box.querySelectorAll(TURN_SELECTORS[c]);
      if (list.length < 2) continue;
      var filtered = [];
      for (var i = 0; i < list.length; i++) {
        var node = list[i];
        if (node.closest('form, nav, aside, header, footer')) continue;
        if (node.getBoundingClientRect().height < 40) continue;
        filtered.push(node);
      }
      var outer = outerOnly(filtered).filter(hasRealText);
      if (outer.length < 2) continue;
      var info = { nodes: outer, how: TURN_SELECTORS[c] + ' (' + outer.length + ')' };
      if (c === 0) return info;
      if (!official) official = info;
    }

    // 2. Полная лента: дети одного контейнера, в которых и вопросы, и ответы.
    var listing = conversationListing(box);
    if (listing) {
      // Если «официальный» признак нашёл меньше половины реплик — он покрывает не всё.
      if (!official || official.nodes.length * 2 < listing.nodes.length) return listing;
    }
    if (official) return official;

    // 3. Запасной путь: одинаковые по масштабу крупные блоки.
    var best = [];
    var bestMedian = 0;
    var all = selQueryAll(box, selCss('turnBlocks', ['div', 'section']));
    for (var a = 0; a < all.length; a++) {
      var kids = all[a].children;
      if (!kids || kids.length < 2 || kids.length > 400) continue;
      var heights = [];
      var good = 0;
      for (var k = 0; k < kids.length; k++) {
        var rect = kids[k].getBoundingClientRect();
        var text = (kids[k].innerText || '').replace(/\s+/g, ' ').trim();
        if (rect.height >= 80 && text.length >= 20) {
          good++;
          heights.push(rect.height);
        }
      }
      if (good < 2 || good < kids.length * 0.9) continue;
      heights.sort(function (x, y) { return x - y; });
      var median = heights[Math.floor(heights.length / 2)];
      if (median >= 80 && kids.length > best.length) {
        best = Array.prototype.slice.call(kids, 0, kids.length);
        bestMedian = median;
      }
    }
    if (best.length) {
      return { nodes: outerOnly(best.filter(hasRealText)), how: 'fallback (медиана ' + bestMedian + ')' };
    }
    return { nodes: [], how: 'none' };
  }

  /**
   * Полная переписка: контейнер, среди детей которого есть и сообщения пользователя,
   * и ответы модели. Ответы распознаются по крупному тексту без атрибута пользователя —
   * так в ленте оказываются обе стороны диалога, а не только вопросы.
   */
  function conversationListing(box) {
    var best = null;
    var bestScore = 0;
    var containers = selQueryAll(box, selCss('turnContainers', ['div', 'main', 'section']));
    for (var i = 0; i < containers.length; i++) {
      var kids = containers[i].children;
      if (!kids || kids.length < 2 || kids.length > 400) continue;
      var turns = 0;
      var userTurns = 0;
      var hasAnswers = false;
      for (var k = 0; k < kids.length; k++) {
        var kid = kids[k];
        if (kid.closest('form, nav, aside, header, footer')) continue;
        var rect = kid.getBoundingClientRect();
        var text = (kid.innerText || '').replace(/\s+/g, ' ').trim();
        if (rect.height < 40 || text.length < 4) continue;
        turns++;
        if (kid.querySelector('[data-evaluation-user-message]') ||
            kid.matches('[data-evaluation-user-message]')) {
          userTurns++;
        } else if (text.length >= 40) {
          // Не пользователь, но много текста — это ответ модели.
          hasAnswers = true;
        }
      }
      if (turns < 2 || !hasAnswers) continue;
      // Нужны обе стороны: вопросы и ответы.
      if (userTurns < 1) continue;
      var score = turns * 100 + (userTurns ? 10 : 0);
      if (score > bestScore) {
        bestScore = score;
        best = Array.prototype.slice.call(kids, 0, kids.length).filter(function (n) {
          var t = (n.innerText || '').replace(/\s+/g, ' ').trim();
          return n.getBoundingClientRect().height >= 40 && t.length >= 4 &&
            !n.closest('form, nav, aside, header, footer');
        });
      }
    }
    if (!best || best.length < 2) return null;
    return { nodes: outerOnly(best), how: 'лента диалога (' + best.length + ')' };
  }

  function turnNodes() {
    var now = Date.now();
    if (now - TURN_CACHE.at < 400 && TURN_CACHE.nodes.length) return TURN_CACHE.nodes;
    var scan = turnScan();
    TURN_CACHE = { at: now, nodes: scan.nodes, how: scan.how };
    return scan.nodes;
  }

  /** Для «Проверки сайта»: сколько реплик и каким признаком нашли. */
  function turnReport() {
    var scan = turnScan();
    return { turns: scan.nodes.length, selector: scan.how };
  }

  function lastMessage() {
    var nodes = turnNodes();
    return nodes.length ? nodes[nodes.length - 1] : null;
  }

  // ---------- Плавная прокрутка ----------
  //
  // Рывок на пол-экрана читать невозможно, поэтому прокрутка анимируется вручную:
  // ease-out, ~380 мс. Так же ощущается жест пальцем, но точнее попадает в начало ответа.

  var SCROLL_ANIM = { id: 0 };

  function prefersReducedMotion() {
    try {
      return window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    } catch (error) {
      return false;
    }
  }

  function supportsSmooth() { return !prefersReducedMotion(); }

  function easeOut(t) { return 1 - Math.pow(1 - t, 3); }

  function animateScroll(box, target) {
    var from = box.scrollTop;
    var delta = target - from;
    if (!supportsSmooth() || Math.abs(delta) < 2) {
      box.scrollTop = target;
      return;
    }
    var token = ++SCROLL_ANIM.id;
    var started = 0;
    var duration = Math.min(520, 180 + Math.abs(delta) * 0.35);
    function step(now) {
      if (token !== SCROLL_ANIM.id) return;
      if (!started) started = now;
      var t = Math.min(1, (now - started) / duration);
      box.scrollTop = from + delta * easeOut(t);
      if (t < 1) {
        window.requestAnimationFrame(step);
      } else {
        box.scrollTop = target;
      }
    }
    window.requestAnimationFrame(step);
  }

  /** Прокрутка так, чтобы верх сообщения оказался у верхнего края экрана. */
  function scrollToMessageTop(node) {
    if (!node) return false;
    var moved = false;
    var containers = scrollContainers(node);
    for (var i = 0; i < containers.length; i++) {
      var box = containers[i];
      var rect = node.getBoundingClientRect();
      var boxTop = box === document.scrollingElement || box === document.documentElement
        ? 0
        : box.getBoundingClientRect().top;
      var delta = rect.top - boxTop - 8;
      var from = box.scrollTop;
      animateScroll(box, from + delta);
      if (Math.abs(delta) > 1) moved = true;
    }
    return moved;
  }

  // ---------- Признак генерации ----------
  //
  // Кнопка «Остановить» появляется на время потока и исчезает, когда ответ готов.
  // Её появление и исчезновение — сигнал для автоскролла.

  var STOP_TEXT = /^(stop|stop generation|остановить|остановить генерацию|стоп)$/i;

  function stopButton() {
    var buttons = selQueryAll(document, selCss('stopScope', [
      '#chat-area button', 'main button', 'form button', '[data-testid*="stop"]'
    ]));
    var labels = selLabels('stopLabels', ['stop', 'stop generation', 'остановить', 'стоп']);
    for (var i = 0; i < buttons.length; i++) {
      var text = (buttons[i].textContent || '').replace(/\s+/g, ' ').trim();
      if (text && text.length <= 40 && STOP_TEXT.test(text)) return buttons[i];
      // Подпись из конфига: покрывает aria-label/title, в том числе с суффиксом.
      if (labelMatches(buttons[i], labels)) return buttons[i];
    }
    return null;
  }

  /** Прячем липкую кнопку «вниз» сайта, пока экран едет к началу ответа. */
  function setAutoScrolling(on) {
    try {
      var buttons = selQueryAll(document, selCss('bottomScope', ['#chat-area button', 'main button']));
      var labels = selLabels('scrollToBottomLabels', ['scroll to bottom', 'прокрутить вниз']);
      for (var i = 0; i < buttons.length; i++) {
        var label = [
          buttons[i].getAttribute('aria-label') || '',
          buttons[i].getAttribute('title') || ''
        ].join(' ').toLowerCase();
        var match = false;
        for (var l = 0; l < labels.length; l++) {
          if (label.indexOf(labels[l]) >= 0) { match = true; break; }
        }
        if (match) buttons[i].style.visibility = on ? 'hidden' : '';
      }
    } catch (error) {
      /* оформление сайта важнее */
    }
  }

  var GEN = { active: false, startedAt: 0, finishedAt: 0, timer: null };

  /**
   * Поведение прокрутки из настроек приложения.
   *
   * Значения приходят из приложения при каждой загрузке страницы и — отдельно — при
   * каждом переключении тумблера. Раньше они выставлялись только при загрузке, поэтому
   * настройка «не работала», пока не откроешь чат заново.
   */
  var BEHAVIOR = { autoScroll: true, followAgent: true };

  function applyScrollBehavior(autoScroll, followAgent) {
    if (typeof autoScroll === 'boolean') BEHAVIOR.autoScroll = autoScroll;
    if (typeof followAgent === 'boolean') BEHAVIOR.followAgent = followAgent;
    window.__arenaAutoScroll = BEHAVIOR.autoScroll;
    window.__arenaFollowAgent = BEHAVIOR.followAgent;
    if (window.__arenaDiagnostics && typeof window.__arenaDiagnostics.behavior === 'function') {
      window.__arenaDiagnostics.behavior();
    }
    return BEHAVIOR.autoScroll + ',' + BEHAVIOR.followAgent;
  }

  // Приложение обновляет настройки этим вызовом: перезагрузка страницы не нужна.
  window.__arenaSetBehavior = applyScrollBehavior;
  applyScrollBehavior(window.__arenaAutoScroll, window.__arenaFollowAgent);

  function generationFinished() {
    GEN.active = false;
    GEN.finishedAt = Date.now();
    if (GEN.timer) clearTimeout(GEN.timer);
    // Автоскролл можно выключить в настройках приложения: тогда экран не двигается.
    if (!BEHAVIOR.autoScroll) return;
    // Даём сайту дописать разметку и перемонтировать последнее сообщение.
    GEN.timer = setTimeout(function () {
      GEN.timer = null;
      // Настройки могли переключить, пока шёл ответ: читаем их в момент срабатывания.
      if (!BEHAVIOR.autoScroll) return;
      // Режим «агент»: ответы идут непрерывно, важнее видеть последний — держим низ.
      if (isAgentMode() && BEHAVIOR.followAgent) {
        window.__arenaScrollToEnd();
        return;
      }
      // Обычный чат: если короткий ответ целиком влез на экран — низ совпадает с началом
      // ответа, подниматься некуда и незачем.
      if (scrollRemaining() <= 8) return;
      setAutoScrolling(true);
      resetAscent();
      var moved = ascendToAnswer();
      setTimeout(function () { setAutoScrolling(false); }, moved ? 700 : 0);
    }, 450);
  }

  function watchGeneration() {
    var stop = !!stopButton();
    if (stop && !GEN.active) {
      GEN.active = true;
      GEN.startedAt = Date.now();
      if (GEN.finishedAt && Date.now() - GEN.finishedAt < 2500) GEN.finishedAt = 0;
    } else if (!stop && GEN.active) {
      // Кнопка исчезла — ответ готов. Совсем быстрые ответы (< 400 мс) сайт мог не показать.
      generationFinished();
    }
  }

  // ---------- Название открытого чата ----------
  //
  // Сайт отдаёт название текущего чата в заголовке документа. Скин читает его и передаёт
  // приложению, поэтому шапка показывает актуальное имя без перезагрузки страницы.

  var titleKnown = '';

  function readTitle() {
    var raw = (document.title || '').replace(new RegExp('\\s*[|·—–-]\\s*Arena.*$', 'i'), '').trim();
    if (!raw) {
      var heading = selFind('titleHeading', ['#chat-area h1', 'main h1', '[data-chat-title]']);
      raw = heading ? (heading.textContent || '').trim() : '';
    }
    if (raw && raw !== titleKnown) {
      titleKnown = raw;
      report('title', raw.slice(0, 120));
    }
  }

  if (typeof MutationObserver === 'function') {
    try {
      // Как только панель истории появится в DOM, приложение сразу узнает названия чатов.
      new MutationObserver(function () {
        readTitle();
        maybeReportChats();
      }).observe(document, { childList: true, subtree: true, characterData: true });
    } catch (error) {
      /* без наблюдателя название обновится при следующей загрузке */
    }
  }

  /**
   * Чат, в котором сейчас находится пользователь: путь страницы сравниваем со списком
   * панели. Нужен, когда название в шапке не удаётся прочитать (сайт перерисовал разметку).
   */
  function chatFromList() {
    if (!window.__arenaChats) return '';
    var raw = window.__arenaChats();
    if (!raw) return '';
    try {
      var data = JSON.parse(raw);
      var list = data && data.chats;
      if (!list || !list.length) return '';
      var here = (location.pathname || '').replace(/\/+$/, '');
      for (var i = 0; i < list.length; i++) {
        var path = String(list[i].href || '').replace(/^https?:\/\/[^/]+/, '').replace(/\/+$/, '');
        if (path && path === here) return String(list[i].title || '').trim();
      }
    } catch (error) {
      return '';
    }
    return '';
  }

  /** Название чата по запросу приложения: шапка → список панели → заголовок страницы. */
  window.__arenaChatTitleNow = function () {
    try {
      var fromList = chatFromList();
      if (fromList) return fromList;
      return String(document.title || '')
        .replace(/\s*[|·—–-]\s*Arena.*$/i, '')
        .replace(/\s+/g, ' ')
        .trim();
    } catch (error) {
      return '';
    }
  };

  /** Список чатов из боковой панели — для быстрого переключения в шапке. */
  var chatsKnown = '';
  function maybeReportChats() {
    if (!window.__arenaChats) return;
    var raw = window.__arenaChats();
    if (!raw || raw === chatsKnown) return;
    try {
      var data = JSON.parse(raw);
      if (!data.chats || data.chats.length < 2) return;
    } catch (error) {
      return;
    }
    chatsKnown = raw;
    // Отдельный метод моста: список длиннее лимита журнала диагностики.
    try {
      if (window.ArenaAndroid && typeof window.ArenaAndroid.chats === 'function') {
        window.ArenaAndroid.chats(raw);
      }
    } catch (error) {
      /* приложение старее скрипта — переключение просто не появится */
    }
  }
  safely(readTitle);

  /**
   * Ручной подъём по ответам. Работает от фактической позиции экрана, а не от жёсткого
   * стека: находит ближайшее сообщение выше верхнего края и поднимает к его началу.
   * Поэтому стрелка не «застревает», даже если пользователь сам прокручивал страницу.
   */
  var LAST_ASCEND_AT = 0;

  function resetAscent() {
    LAST_ASCEND_AT = 0;
  }

  /** Верхняя граница видимой части прокручиваемого контейнера. */
  function visibleTop() {
    var box = chatScroller();
    if (!box || box === document.scrollingElement || box === document.documentElement) return 4;
    return box.getBoundingClientRect().top + 4;
  }

  function ascendToAnswer() {
    var nodes = turnNodes();
    if (!nodes.length) return false;
    var limit = visibleTop();
    var now = Date.now();
    var minStep = Math.max(120, window.innerHeight * 0.2);

    // Несколько нажатий подряд идут выше, даже если анимация ещё не доехала.
    var fast = now - LAST_ASCEND_AT < 1600;
    LAST_ASCEND_AT = now;

    // Все реплики, что начинаются выше экрана, и все, что видеод сверху вниз.
    // Цель — самая нижняя из полностью видимых: к её началу и ведёт нажатие.
    var firstVisible = -1;
    for (var i = nodes.length - 1; i >= 0; i--) {
      if (nodes[i].getBoundingClientRect().top < limit + 8) { firstVisible = i; break; }
    }

    var target;
    if (fast) {
      // Быстрое повторное нажатие: строго на реплику выше.
      target = firstVisible - 1;
    } else {
      // Обычное: к началу реплики, которая сейчас начинается выше всех видимых.
      target = firstVisible;
    }
    // Первое нажатие не должно «топтаться» на месте: если верх уже у края — выше.
    if (!fast && target >= 0 &&
        nodes[target].getBoundingClientRect().top >= limit - 12 && target > 0) {
      target -= 1;
    }
    if (target < 0) target = 0;
    if (!nodes[target]) return false;
    // Страховка: шаг меньше пятой части экрана не даёт заметного движения.
    var stepY = nodes[target].getBoundingClientRect().top;
    if (!fast && stepY > limit - minStep && target > 0) target -= 1;

    if (!scrollToMessageTop(nodes[target])) return false;
    return scrollRemaining() > 2 || target > 0;
  }

  // Ручного подъёма больше нет: стрелка вверх убрана как неэффективная. Подъём к началу
  // ответа делает сам скрипт после генерации, когда включён автоскролл.
  window.__arenaResetAscent = resetAscent;

  /** Вниз к концу чата: к последнему сообщению и самому низу полосы прокрутки. */
  window.__arenaScrollToEnd = function () {
    resetAscent();
    // Прокручиваем все контейнеры вокруг последней реплики: сайт может держать
    // переписку и в основном скроллере, и во вложенном. Плюс сам документ.
    var nodes = turnNodes();
    var last = nodes.length ? nodes[nodes.length - 1] : null;
    var boxes = [];
    if (last) {
      for (var el = last.parentElement; el; el = el.parentElement) {
        var style = getComputedStyle(el);
        if (el.scrollHeight > el.clientHeight &&
            (style.overflowY === 'auto' || style.overflowY === 'scroll' || style.overflowY === 'overlay')) {
          boxes.push(el);
        }
      }
    }
    var main = chatScroller();
    if (main && boxes.indexOf(main) < 0) boxes.unshift(main);
    for (var i = 0; i < boxes.length; i++) {
      boxes[i].scrollTop = boxes[i].scrollHeight;
    }
    var root = document.scrollingElement || document.documentElement;
    if (root) root.scrollTop = root.scrollHeight;
    // Полсекунды подтягиваем низ: сайт дописывает блоки после команды.
    var until = Date.now() + 500;
    (function settle() {
      for (var b = 0; b < boxes.length; b++) {
        boxes[b].scrollTop = boxes[b].scrollHeight;
      }
      if (root) root.scrollTop = root.scrollHeight;
      if (Date.now() < until) setTimeout(settle, 60);
    })();
    return true;
  };


  /**
   * Название и список чатов из боковой панели сайта. Приложение использует их для шапки
   * и быстрого переключения. Возвращает JSON-строку: {title, chats: [{title, href}]}.
   */
  window.__arenaChats = function () {
    try {
      var title = titleKnown || '';
      var chats = [];
      var seen = {};
      var links = selQueryAll(document, selCss('chatLinks', ['[data-sidebar="sidebar"] a[href]', 'aside a[href]']));
      for (var i = 0; i < links.length && chats.length < 30; i++) {
        var href = links[i].getAttribute('href') || '';
        var text = (links[i].textContent || '').replace(/\s+/g, ' ').trim();
        if (!href || !text || text.length > 120) continue;
        if (href.indexOf('/chat') < 0 && href.indexOf('/c/') < 0 && href.indexOf('/u/') < 0) continue;
        if (seen[href]) continue;
        seen[href] = true;
        chats.push({ title: text, href: href });
      }
      return JSON.stringify({ title: title, chats: chats });
    } catch (error) {
      return '';
    }
  };

  /** Начать заново: после перехода между чатами. */
  window.__arenaResetAutoScroll = function () {
    GEN.active = false;
    GEN.startedAt = 0;
    GEN.finishedAt = 0;
    if (GEN.timer) clearTimeout(GEN.timer);
    GEN.timer = null;
  };

  function observeGeneration() {
    var root = document.documentElement;
    if (!root) return;
    try {
      new MutationObserver(watchGeneration).observe(root, { childList: true, subtree: true, characterData: true });
    } catch (error) {
      /* без наблюдателя автоскролл просто не сработает */
    }
  }

  // ---------- Состояние прокрутки для стрелок приложения ----------
  //
  // Кнопки рисует само приложение (Compose) поверх WebView: так они не зависят от разметки
  // сайта и не перекрывают текст. Скрипт лишь сообщает, есть ли куда листать, и умеет
  // прокручивать страницу по команде.

  /** Сколько ещё можно листать вниз: максимум по всем прокручиваемым контейнерам. */
  function scrollRemaining() {
    var best = 0;
    var main = chatScroller();
    if (main && main !== document.scrollingElement && main !== document.documentElement) {
      best = Math.max(0, main.scrollHeight - main.scrollTop - main.clientHeight);
    }
    var root = document.scrollingElement || document.documentElement;
    if (root) {
      best = Math.max(best, root.scrollHeight - window.scrollY - window.innerHeight);
    }
    return Math.max(0, Math.round(best));
  }

  function atTop() {
    var box = chatScroller();
    var top = box === document.scrollingElement || box === document.documentElement
      ? (window.scrollY || 0)
      : box.scrollTop;
    return top <= 4;
  }

  /**
   * Состояние навигации для приложения. Возвращаем JSON-строку и читаем её опросом
   * из Kotlin: так состояние доходит даже там, где JS-мост недоступен.
   */
  window.__arenaScrollState = function () {
    try {
      var turns = turnNodes();
      return JSON.stringify({
        down: scrollRemaining() > 8,
        up: !atTop() || turns.length > 1,
        remaining: Math.round(scrollRemaining()),
        messages: turns.length
      });
    } catch (error) {
      return '{"down":false,"up":false,"remaining":0,"messages":0}';
    }
  };

  /** Пересчёт по требованию (после ответа, перехода, поворота). */
  window.__arenaScrollPing = function () { return window.__arenaScrollState(); };

  /** Диагностика для «Проверки сайта»: что нашлось на странице. */
  window.__arenaScrollInfo = function () {
    var box = chatScroller();
    var report = turnReport();
    return JSON.stringify({
      turns: report.turns,
      selector: report.selector,
      smooth: supportsSmooth(),
      scroller: box ? (box.id || box.className || box.tagName) : 'none',
      remaining: Math.round(scrollRemaining())
    });
  };

  /** Режим «агент»: страница агента, а не обычный чат. */
  function isAgentMode() {
    var path = (location.pathname || '').replace(/\/+$/g, '') || '/';
    return path === '/agent' || path.indexOf('/agent/') === 0;
  }

  /**
   * Режим «агент»: пока агент работает, экран остаётся внизу и подтягивается к каждому
   * новому сообщению — не нужно постоянно прокручивать вручную.
   */
  function keepAgentBottom() {
    if (!BEHAVIOR.followAgent) return;
    if (!isAgentMode() || !GEN.active) return;
    window.__arenaScrollToEnd();
  }

  function startNav() {
    setInterval(keepAgentBottom, 900);
    if (typeof MutationObserver === 'function' && document.body) {
      try {
        new MutationObserver(function () {
          keepAgentBottom();
        }).observe(document.body, { childList: true, subtree: true });
      } catch (error) { /* без наблюдателя агент подтянется по таймеру */ }
    }
  }

  if (document.body) startNav();
  else document.addEventListener('DOMContentLoaded', startNav, { once: true });

  // Две проверки в секунду: поток текста не должен дёргать сторож на каждый токен.
  setInterval(watchGeneration, 500);
  safely(observeGeneration);
  window.__arenaAutoScrollReady = true;
})();
