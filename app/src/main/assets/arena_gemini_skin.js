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
})();
