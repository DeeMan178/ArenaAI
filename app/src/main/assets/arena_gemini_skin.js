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
    if (el.matches('p, .max-w-prose, .w-fit')) return hasBackground(el) ? el : null;
    var direct = el.querySelector('p.max-w-prose, p.bg-surface-raised, .max-w-prose, .w-fit');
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

    // Кнопки входа в шапке и в боковой панели.
    var scopes = root.querySelectorAll('.grid.min-h-14, [data-sidebar="sidebar"]');
    for (var s = 0; s < scopes.length; s++) {
      var buttons = scopes[s].querySelectorAll('button');
      for (var i = 0; i < buttons.length; i++) {
        var text = (buttons[i].textContent || '').replace(/\s+/g, ' ').trim();
        if (LOGIN.test(text)) setRole(buttons[i], 'login');
        else if (SIGNUP.test(text)) setRole(buttons[i], 'signup');
      }
    }

    var form = root.querySelector('form.relative.w-full');
    if (form) {
      markModelButton(form);
      watchModelButton(form);
    }

    var messages = root.querySelectorAll('[data-evaluation-user-message]');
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
    var sheet = document.querySelector('[data-radix-popper-content-wrapper], [role="listbox"], [role="menu"]');
    if (sheet) return sheet;
    var drawers = document.querySelectorAll('[data-vaul-drawer], [role="dialog"]');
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
    var rows = sheet.querySelectorAll('[role="option"], li, a[href*="model"], button[data-model]').length;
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
      var controls = document.querySelectorAll('#chat-area button, #chat-area [role="combobox"]');
      var none = 0;
      for (var i = 0; i < controls.length; i++) {
        if (getComputedStyle(controls[i]).touchAction === 'none') none++;
      }
      var sheet = modelSheet();
      var rows = sheet ? modelRows() : null;
      var drawers = document.querySelectorAll('[data-vaul-drawer], [role="dialog"]').length;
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
    if (target.closest('[contenteditable="true"], input, textarea, select, [role="dialog"], [data-radix-popper-content-wrapper], [data-vaul-drawer], [data-vaul-handle]')) {
      return false;
    }
    // Поле ввода со всеми кнопками («Модель», «+», режим, «Отправить») и любые выпадающие
    // списки: их нажатия принадлежат сайту, сторож такие жесты не глушит.
    if (target.closest('form, [role="combobox"], [role="listbox"], [role="option"], [aria-haspopup]')) {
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
  var MESSAGE_SELECTOR = '[data-evaluation-user-message], [data-message-author-role], [data-testid*="message"], .prose';

  function stopButton() {
    var buttons = document.querySelectorAll('#chat-area button, main button');
    for (var i = 0; i < buttons.length; i++) {
      var text = (buttons[i].textContent || '').replace(/\s+/g, ' ').trim();
      if (!text || text.length > 40) continue;
      if (STOP_TEXT.test(text)) return buttons[i];
      var label = buttons[i].getAttribute('aria-label') || '';
      if (label && STOP_TEXT.test(label.trim())) return buttons[i];
    }
    return null;
  }

  /** Прячем липкую кнопку «вниз», пока экран едет к началу ответа. */
  function setAutoScrolling(on) {
    try {
      var buttons = document.querySelectorAll('#chat-area button, main button');
      for (var i = 0; i < buttons.length; i++) {
        var label = (buttons[i].getAttribute('aria-label') || '').toLowerCase();
        if (label.indexOf('scroll to bottom') >= 0 || label.indexOf('прокрутить вниз') >= 0) {
          buttons[i].style.visibility = on ? 'hidden' : '';
        }
      }
    } catch (error) {
      /* оформление сайта важнее */
    }
  }

  /** Сообщения страницы в порядке появления (сверху вниз). */
  function messageNodes() {
    var nodes = document.querySelectorAll(MESSAGE_SELECTOR);
    var result = [];
    for (var i = 0; i < nodes.length; i++) {
      if (nodes[i].closest('form, nav, aside')) continue;
      result.push(nodes[i]);
    }
    return result;
  }

  function lastMessage() {
    var nodes = messageNodes();
    return nodes.length ? nodes[nodes.length - 1] : null;
  }

  /** Прокрутка всех контейнеров так, чтобы верх сообщения оказался у верхнего края экрана. */
  function scrollToMessageTop(node) {
    if (!node) return false;
    var rect = node.getBoundingClientRect();
    var delta = rect.top - 8;
    var containers = [];
    for (var el = node.parentElement; el; el = el.parentElement) {
      var style = getComputedStyle(el);
      if (el.scrollHeight > el.clientHeight &&
          (style.overflowY === 'auto' || style.overflowY === 'scroll' || style.overflowY === 'overlay')) {
        containers.push(el);
      }
    }
    containers.push(document.scrollingElement || document.documentElement);
    var moved = false;
    for (var i = 0; i < containers.length; i++) {
      var box = containers[i];
      var before = box.scrollTop;
      box.scrollTop = before + delta;
      if (Math.abs(box.scrollTop - before) > 1) moved = true;
    }
    return moved;
  }

  var GEN = { active: false, startedAt: 0, finishedAt: 0, timer: null };

  function generationFinished() {
    GEN.active = false;
    GEN.finishedAt = Date.now();
    if (GEN.timer) clearTimeout(GEN.timer);
    // Автоскролл можно выключить в настройках приложения.
    if (window.__arenaAutoScroll === false) return;
    // Даём сайту дописать разметку и перемонтировать последнее сообщение.
    GEN.timer = setTimeout(function () {
      GEN.timer = null;
      // Режим «агент»: ответы идут непрерывно, важнее видеть последний — держим низ.
      if (isAgentMode() && window.__arenaFollowAgent !== false) {
        window.__arenaScrollToEnd();
        return;
      }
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
      var heading = document.querySelector('#chat-area h1, main h1, [data-chat-title]');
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
   * Ручной подъём к началу ответа. Каждое следующее нажатие поднимает на один ответ выше:
   * стек сбрасывается, когда пользователь сам прокручивает страницу вниз к концу.
   */
  var ASCEND = { index: -1 };

  function resetAscent() {
    ASCEND.index = -1;
  }

  function ascendToAnswer() {
    var nodes = messageNodes();
    if (!nodes.length) return false;
    // Первый шаг — начало последнего ответа; дальше — предыдущий ответ.
    var index = ASCEND.index < 0 ? nodes.length - 1 : ASCEND.index - 1;
    if (index < 0) return false;
    if (!scrollToMessageTop(nodes[index])) return false;
    ASCEND.index = index;
    return true;
  }

  window.__arenaScrollToAnswer = ascendToAnswer;
  window.__arenaResetAscent = resetAscent;

  /** Вниз к концу чата: к последнему сообщению и самому низу полосы прокрутки. */
  window.__arenaScrollToEnd = function () {
    resetAscent();
    var nodes = messageNodes();
    var last = nodes.length ? nodes[nodes.length - 1] : null;
    if (last) {
      var rect = last.getBoundingClientRect();
      var delta = rect.bottom - window.innerHeight + 24;
      for (var el = last.parentElement; el; el = el.parentElement) {
        var style = getComputedStyle(el);
        if (el.scrollHeight > el.clientHeight &&
            (style.overflowY === 'auto' || style.overflowY === 'scroll' || style.overflowY === 'overlay')) {
          el.scrollTop = el.scrollTop + delta;
        }
      }
      var root = document.scrollingElement || document.documentElement;
      if (root) root.scrollTop = root.scrollHeight;
    }
    var doc = document.scrollingElement || document.documentElement;
    if (doc) doc.scrollTop = doc.scrollHeight;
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
      var links = document.querySelectorAll('[data-sidebar="sidebar"] a[href], aside a[href]');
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

  // ---------- Плавающие стрелки: вверх к ответу и вниз к концу чата ----------
  //
  // Кнопки живут внутри страницы, а не в Compose: так они не перекрывают текст — держатся
  // в полях по краям и скрываются, когда ответ занимает весь экран. Полупрозрачные,
  // с мягкой тенью и размытием, чтобы не мешать читать.

  function isAgentMode() {
    var path = (location.pathname || '').replace(/\/+$/g, '') || '/';
    return path === '/agent' || path.indexOf('/agent/') === 0;
  }

  var NAV_STYLE_ID = 'arena-scroll-nav-style';

  function navStyles() {
    if (document.getElementById(NAV_STYLE_ID)) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var style = document.createElement('style');
    style.id = NAV_STYLE_ID;
    style.textContent = [
      '.arena-nav-btn{position:fixed;z-index:2147482000;width:40px;height:40px;border-radius:9999px;',
      'display:flex;align-items:center;justify-content:center;cursor:pointer;',
      'background:rgba(32,33,36,.55);border:1px solid rgba(255,255,255,.14);',
      'color:rgba(235,236,240,.92);backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);',
      'box-shadow:0 4px 16px rgba(0,0,0,.35);opacity:.55;transition:opacity .18s ease,transform .18s ease;',
      '-webkit-tap-highlight-color:transparent;touch-action:manipulation;',
      'right:max(10px, env(safe-area-inset-right));}',
      '.arena-nav-btn:active{transform:scale(.92);opacity:.95;}',
      '.arena-nav-btn.arena-nav-hidden{opacity:0;pointer-events:none;transform:scale(.85);}',
      '.arena-nav-btn svg{width:20px;height:20px;display:block;}',
      '.arena-nav-up{top:calc(env(safe-area-inset-top, 0px) + 56px);}',
      '.arena-nav-down{bottom:calc(env(safe-area-inset-bottom, 0px) + 96px);}'
    ].join('');
    parent.appendChild(style);
  }

  var UP_ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" ' +
    'stroke-linecap="round" stroke-linejoin="round"><path d="M6 15l6-6 6 6"/></svg>';
  var DOWN_ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" ' +
    'stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6"/></svg>';

  function makeNavButton(kind, label, onClick) {
    var button = document.createElement('div');
    button.className = 'arena-nav-btn arena-nav-' + kind;
    button.setAttribute('role', 'button');
    button.setAttribute('aria-label', label);
    button.innerHTML = kind === 'up' ? UP_ICON : DOWN_ICON;
    button.addEventListener('click', function (event) {
      event.preventDefault();
      event.stopPropagation();
      onClick();
    }, { passive: false });
    return button;
  }

  var NAV = { installed: false, up: null, down: null, timer: null };

  function ensureNav() {
    if (NAV.installed || !document.body) return;
    navStyles();
    NAV.up = makeNavButton('up', 'К началу ответа', function () {
      if (!ascendToAnswer()) {
        // Выше ответов нет — просто в начало чата.
        var nodes = messageNodes();
        if (nodes.length && scrollToMessageTop(nodes[0])) return;
        var doc = document.scrollingElement || document.documentElement;
        if (doc) doc.scrollTop = 0;
      }
    });
    NAV.down = makeNavButton('down', 'В конец чата', function () {
      window.__arenaScrollToEnd();
    });
    document.body.appendChild(NAV.up);
    document.body.appendChild(NAV.down);
    NAV.installed = true;
  }

  /** Стрелка вниз — только когда внизу есть что смотреть; вверх скрываем у самого верха. */
  function updateNav() {
    try {
      ensureNav();
      if (!NAV.installed) return;
      var doc = document.scrollingElement || document.documentElement;
      var panels = document.querySelectorAll('#chat-area, main');
      var box = panels.length ? panels[panels.length - 1] : doc;
      var scroller = doc;
      for (var i = 0; i < panels.length; i++) {
        var style = getComputedStyle(panels[i]);
        if (panels[i].scrollHeight > panels[i].clientHeight &&
            (style.overflowY === 'auto' || style.overflowY === 'scroll' || style.overflowY === 'overlay')) {
          scroller = panels[i];
          break;
        }
      }
      var remaining = (scroller ? scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight : 0);
      var atTop = (scroller ? scroller.scrollTop : 0) <= 4 && (window.scrollY || 0) <= 4;
      var generating = GEN.active;
      if (NAV.down) NAV.down.classList.toggle('arena-nav-hidden', remaining < 120 || generating);
      if (NAV.up) NAV.up.classList.toggle('arena-nav-hidden', atTop && !generating);
    } catch (error) {
      /* стрелки не должны ломать страницу */
    }
  }

  function scheduleNav() {
    if (NAV.timer) return;
    NAV.timer = setTimeout(function () {
      NAV.timer = null;
      updateNav();
    }, 200);
  }

  /**
   * Режим «агент»: пока агент работает, экран остаётся внизу и подтягивается к каждому
   * новому сообщению — не нужно постоянно прокручивать вручную.
   */
  function keepAgentBottom() {
    if (window.__arenaFollowAgent === false) return;
    if (!isAgentMode() || !GEN.active) return;
    window.__arenaScrollToEnd();
  }

  window.addEventListener('scroll', function () {
    if ((window.scrollY || 0) < 8) resetAscent();
    scheduleNav();
  }, { passive: true });
  document.addEventListener('scroll', function (event) {
    try {
      if (event.target && event.target.scrollTop !== undefined && event.target.scrollTop <= 0) resetAscent();
    } catch (error) { /* ignore */ }
    scheduleNav();
  }, { capture: true, passive: true });
  window.addEventListener('resize', scheduleNav, { passive: true });

  function startNav() {
    ensureNav();
    scheduleNav();
    setInterval(function () {
      updateNav();
      keepAgentBottom();
    }, 900);
    if (typeof MutationObserver === 'function') {
      try {
        new MutationObserver(function () {
          keepAgentBottom();
          scheduleNav();
        }).observe(document.body, { childList: true, subtree: true });
      } catch (error) { /* без наблюдателя стрелки обновятся по таймеру */ }
    }
  }

  if (document.body) startNav();
  else document.addEventListener('DOMContentLoaded', startNav, { once: true });

  // Две проверки в секунду: поток текста не должен дёргать сторож на каждый токен.
  setInterval(watchGeneration, 500);
  safely(observeGeneration);
  window.__arenaAutoScrollReady = true;
})();
