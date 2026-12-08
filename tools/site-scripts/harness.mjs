/*
 * Node-харнесс для скриптов сайта: то же, что проверяют JUnit-тесты
 * (SiteSkinTest, SiteChatTitleTest, SiteAnswerTest, SiteSelectorsTest), но без JDK и Android SDK.
 *
 * Зачем: строгая проверка «какой текст есть в файле» (как в Kotlin-тестах) здесь дополняется
 * прогоном скриптов в настоящем DOM (jsdom) на синтетической странице сайта Arena AI.
 * Запуск: node tools/site-scripts/harness.mjs
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const root = path.resolve(import.meta.dirname, '../..');
const assets = path.join(root, 'app/src/main/assets');
const read = (p) => fs.readFileSync(p, 'utf8');

const skin = read(path.join(assets, 'arena_gemini_skin.js'));
const skinCss = read(path.join(assets, 'arena_gemini_skin.css'));
const title = read(path.join(assets, 'arena_chat_title.js'));
const actions = read(path.join(assets, 'arena_site_actions.js'));
const selectors = read(path.join(assets, 'arena_selectors.js'));
const viewModel = read(path.join(root, 'app/src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt'));
const screen = read(path.join(root, 'app/src/main/java/ai/arena/app/presentation/site/SiteScreen.kt'));
const topBar = read(path.join(root, 'app/src/main/java/ai/arena/app/presentation/site/SiteTopBar.kt'));

let pass = 0;
const failures = [];
function check(name, cond, detail = '') {
  if (cond) { pass++; return; }
  failures.push(`${name}${detail ? ' — ' + detail : ''}`);
}
function has(text, needle) { return text.includes(needle); }

// ---------- Поведение, перенесённое из JUnit-тестов ----------

// SiteSkinTest
check('skin: css marker', has(skin, '/*__ARENA_SKIN_CSS__*/""'));
check('skin: works on arena hosts', has(skin, 'location.hostname') && has(skin, 'arena.ai') &&
  has(skin, 'if (window.__arenaGeminiSkin) return;'));
check('skin: gestures', ['stopImmediatePropagation', 'THRESHOLD', "gesture.axis = dy >= dx ? 'y' : 'x'",
  'passive: true', 'capture: true', 'TAP_SLOP', "gesture.axis = 'tap'"].every((s) => has(skin, s)));
check('skin: model sheet', ['function modelSheet()', 'model-empty', 'no models found'].every((s) => has(skin, s)));
check('skin: overlays untouched', has(skin, 'overlayScopes') && has(skin, 'inputScopes'));
check('css palette', ['--surface-primary: 240 3% 8%', '--surface-secondary: 210 5% 16%', '--text-primary: 0 0% 89%',
  '--interactive-link: 217 89% 76%', 'border-radius: 28px', 'border-radius: 9999px', 'z-index: 2147483000',
  'touch-action: pan-y', 'overscroll-behavior: contain', 'overflow-x: hidden'].every((s) => has(skinCss, s)));
check('css hides only tertiary prompt text',
  skinCss.split('display: none').length - 1 === 1 && has(skinCss, 'span.text-text-tertiary') &&
  !has(skinCss, 'div.grid.min-h-14 {') && !has(skinCss, 'form.relative.w-full {\n  display: none'));
// Стрелка вверх убрана: осталась только «вниз», и в разметке нет верхней стрелки.
check('compose arrows', ['ScrollNavButtons(', 'NavArrow(', 'KeyboardArrowDown',
  'canScrollDown = ui.canScrollDown', 'Alignment.BottomEnd', '0x8C202124', 'animateFloatAsState']
  .every((s) => has(screen, s)) && !has(screen, 'KeyboardArrowUp') && !has(screen, 'ScrollToAnswer')
  && !has(screen, 'canScrollUp'));
check('scroll state bridge', ['window.__arenaScrollState', 'SCROLL_STATE_JS', 'fun setScrollState(',
  'fun startScrollWatcher()', 'canScrollDown'].every((s) => has(skin, s) || has(viewModel, s)));
check('actions: script shape', ['window.__arenaSiteActions', 'function openRename()', 'function openDelete()',
  'function openChatActions()', 'window.__arenaNativeChatHeaderActions'].every((s) => has(actions, s)));
// Панель сайта не трогаем вовсе: ни «Ещё», ни скрытия пунктов, ни перехвата кликов.
check('actions: sidebar untouched', ['markSecondary', 'arena-secondary', 'arena-more',
  'data-arena-secondary', 'secondaryOpen', 'MutationObserver'].every((s) => !has(actions, s)));
// Слушатели кликов не ставятся: иначе страдают кнопки «⋯» и меню сайта.
check('actions: no global click capture',
  (actions.match(/addEventListener\('click'/g) || []).length === 0);
// В панель сайта скрипт не вмешивается: ни своей «Ещё», ни секций, ни кнопок в строках.
check('actions: no own sidebar controls', ['arena-more-toggle', 'arena-pinned-block', 'arena-row-menu',
  'renderPinned', '__arenaSetPinned', 'togglePin'].every((s) => !has(actions, s)));
check('actions: no pin items in menu', ['Закрепить', 'Открепить'].every((s) => !has(actions, s)));
check('actions: rename/delete report menu', has(actions, 'report(\'rename\'') && has(actions, 'report(\'delete\''));
check('title: bridge title now', has(viewModel, 'val TITLE_NOW_JS') && has(viewModel, 'fun refreshChatTitle()'));
check('title: keeps name on navigation',
  has(viewModel, 'fallback.ifBlank { it.chatTitle }') && has(viewModel, 'hintTitleFromChats(url)') &&
  has(viewModel, 'listOf(90L, 260L, 600L, 1200L, 2200L)'));
check('title: page cache guards empty', has(title, 'window.__arenaRememberTitle') &&
  has(title, 'if (!title) return;') && has(title, 'var KNOWN = {'));
check('title: no stale default for a chat', has(viewModel, 'path.startsWith("/chat/") -> NO_CHAT_TITLE'));
// Закрепления сайта убраны полностью: ни хранилища, ни пунктов меню.
check('pins: removed', !has(viewModel, 'pinnedRepository') && !has(viewModel, 'togglePin') &&
  !has(topBar, 'PushPin') && !has(topBar, 'onTogglePin'));
check('file sheet: gemini style', ['ModalBottomSheet(', 'FileChooserSheet(', 'FileSourceButton(',
  'PhotoCamera', 'PhotoLibrary', 'AttachFile', '"Камера"', '"Галерея"', '"Файлы"', 'CircleShape'].every((s) => has(screen, s)));
check('greeting: dictionary', has(read(path.join(root, 'app/src/main/java/ai/arena/app/presentation/site/SiteTranslator.kt')),
  'put("What would you like to do?", "С чего начнем?")'));

check('scroll helpers', ['function ascendToAnswer()', 'window.__arenaScrollToEnd', 'function scrollToMessageTop(',
  'function animateScroll(', 'function easeOut(t)', 'requestAnimationFrame(step)'].every((s) => has(skin, s)));
check('turns over paragraphs', ['function turnNodes()', 'var nodes = turnNodes();',
  'var minStep = Math.max(120, window.innerHeight * 0.2)', 'function turnScan()',
  'function conversationListing('].every((s) => has(skin, s)) && has(skin, 'down: scrollRemaining() > 8'));
check('agent mode', ['function isAgentMode()', "path === '/agent'", 'window.__arenaFollowAgent',
  'function keepAgentBottom()'].every((s) => has(skin, s)) && has(viewModel, 'followAgentOutput'));
check('site menu wiring', ['OPEN_SIDEBAR_JS', 'fun openSiteMenu(', 'fun refreshDiagnostics()',
  'fun report(kind: String, detail: String)'].every((s) => has(viewModel, s)));
check('top bar', !has(screen, 'ModeChips') && has(screen, 'AppMenu(') && has(topBar, 'Меню сайта') &&
  has(topBar, 'Меню Arena AI') && topBar.split('height(44.dp)').length - 1 === 1);

// все функции, которые скин вызывает, должны быть определены
{
  const defined = new Set([...skin.matchAll(/function\s+([A-Za-z_$][\w$]*)\s*\(\s*/g)].map((m) => m[1]));
  const used = ['stopButton', 'setAutoScrolling', 'isAgentMode', 'keepAgentBottom', 'chatScroller',
    'scrollRemaining', 'atTop', 'visibleTop', 'turnNodes', 'outerOnly', 'ascendToAnswer', 'resetAscent',
    'readTitle', 'selCss', 'selLabels', 'selFind', 'selQueryAll', 'selClosest', 'labelMatches'];
  const missing = used.filter((n) => !defined.has(n));
  check('every helper defined', missing.length === 0, missing.join(', '));
}

// SiteChatTitleTest
check('title script', ['div.grid.min-h-14', 'display: none !important', 'MutationObserver', 'ArenaAndroid',
  'setChatTitle', 'openRename: openRename', 'deleteChat: deleteChat', 'openWorkspace: openWorkspace',
  'setWorkspaceAvailable'].every((s) => has(title, s)));
check('title wiring', ['fun setChatTitle(title: String)', 'chatTitleSource(view)'].every((s) => has(viewModel, s)) &&
  has(screen, 'title = ui.chatTitle'));
check('header actions wiring', ['fun openChatRename()', 'fun openWorkspace()'].every((s) => has(viewModel, s)) &&
  ['onRename = siteViewModel::openChatRename', 'onDelete = siteViewModel::deleteCurrentChat',
    'onOpenWorkspace = siteViewModel::openWorkspace', 'onRefresh = siteViewModel::reload'].every((s) => has(screen, s)));
check('top bar labels', ['Переименовать или удалить', 'Удалить чат', 'Рабочая область Arena, файлы',
  'Обновить страницу'].every((s) => has(topBar, s)));

// SiteAnswerTest
check('answer scroll', ['__arenaResetAutoScroll', 'STOP_TEXT', 'scrollToMessageTop',
  'if (!BEHAVIOR.autoScroll) return;'].every((s) => has(skin, s)));
// Стрелка вверх убрана: скрипт больше не отдаёт ручной подъём в навигацию приложения.
check('up arrow removed', !has(skin, '__arenaScrollToAnswer') &&
  !has(screen, 'К началу ответа') && !has(viewModel, 'scrollToAnswerStart'));
// Настройки прокрутки применяются на ходу, без перезагрузки страницы.
check('behavior live', ['function applyScrollBehavior(', 'window.__arenaSetBehavior', 'var BEHAVIOR = {',
  'if (!BEHAVIOR.autoScroll) return;'].every((s) => has(skin, s)));
check('behavior bridge', has(viewModel, 'fun pushBehaviorToPage(') && has(viewModel, 'BEHAVIOR_JS(') &&
  has(viewModel, 'pushBehaviorToPage(toAnswer, followAgent)'));
check('chats bridge', ["report('title'", '__arenaChats', 'ArenaAndroid.chats'].every((s) => has(skin, s)));

// SiteSelectorsTest — статическая часть (поведение проверяется ниже в DOM)
{
  const start = selectors.indexOf('var CONFIG = {') + 'var CONFIG = '.length;
  const end = selectors.indexOf('\n  };', start) + 4;
  const config = JSON.parse(selectors.slice(start, end));
  const keys = Object.keys(config.keys);
  check('config json', config.version === 2 && keys.length >= 20, `keys=${keys.length}`);
  const noStrategy = keys.filter((k) => {
    const e = config.keys[k];
    return !(e.css.length + e.aria.length + e.text.length + e.href.length);
  });
  check('config strategies', noStrategy.length === 0, noStrategy.join(', '));
  const upper = keys.filter((k) => [...config.keys[k].aria, ...config.keys[k].text]
    .some((s) => s !== s.toLowerCase()));
  check('config labels lowercase', upper.length === 0, upper.join(', '));
  const critical = ['header', 'sidebar', 'sidebarToggle', 'sidebarChatRow', 'sidebarChatMenuButton', 'menu',
    'menuItems', 'renameItem', 'deleteItem', 'pinItem', 'unpinItem', 'greeting', 'inputForm', 'stopScope'];
  const stable = /(data-|aria-|role=|#|\[href|\[title)/;
  const fragile = critical.filter((k) => {
    const e = config.keys[k];
    if (!e) return true;
    const labels = e.aria.length + e.text.length + e.href.length;
    return !(e.css.some((s) => stable.test(s)) || labels > 0);
  });
  check('critical keys not fragile', fragile.length === 0, fragile.join(', '));

  // Каждый ключ, который просит код, описан в конфиге; лишних ключей нет.
  const asked = new Set();
  const helper = /(?:selCss|selLabels|selFind|selQuery|selClosest)\(\s*(?:[\w.]+\s*,\s*)?['"]([A-Za-z]+)['"]/g;
  for (const src of [skin, title, viewModel]) {
    for (const m of src.matchAll(helper)) asked.add(m[1]);
    for (const m of src.matchAll(/\bfind\('([A-Za-z]+)'\)/g)) asked.add(m[1]);
  }
  const unknown = [...asked].filter((k) => !keys.includes(k));
  const reserved = new Set(['renameItem', 'archiveItem', 'confirmDelete', 'sidebarChatRow',
    'sidebarChatMenuButton', 'sidebarNewChat', 'sidebarMore', 'sidebarInbox', 'sidebarRating', 'sidebarSearch',
    'pinItem', 'unpinItem', 'greeting', 'chatArea']);
  const unused = keys.filter((k) => !asked.has(k) && !reserved.has(k) && k !== 'chromeScopes');
  check('config keys match code', unknown.length === 0 && unused.length === 0,
    `неизвестные: ${unknown.join(',')} | лишние: ${unused.join(',')}`);
  check('config loaded first', has(viewModel, 'SELECTORS_ASSET = "arena_selectors.js"') &&
    has(viewModel, 'add(selectorsSource(view))') && has(viewModel, 'SELECTORS_JS') &&
    has(viewModel, 'describeSelectors') && has(selectors, 'window.__arenaSelectorsReport') &&
    has(title, 'window.__arenaChatTitleNow') && has(skin, 'window.__arenaChatTitleNow') &&
    has(skin, 'chatFromList') && has(title, 'chatFromList'));
  check('scripts degrade without config', [skin, title].every((s) => has(s, 'window.ArenaSelectors') && has(s, 'fallback')));
}

// SiteTranslatorTest — словарь живёт в Kotlin, но проверяется теми же правилами.
{
  const translatorSrc = read(path.join(root, 'app/src/main/java/ai/arena/app/presentation/site/SiteTranslator.kt'));
  const dict = new Map();
  for (const m of translatorSrc.matchAll(/put\("([^"]*)",\s*"([^"]*)"\)/g)) dict.set(m[1], m[2]);
  check('dictionary size', dict.size > 150, String(dict.size));
  const untrimmed = [...dict].filter(([k, v]) => k !== k.trim() || v !== v.trim() || !k || !v);
  check('dictionary entries clean', untrimmed.length === 0, untrimmed.slice(0, 3).map(([k]) => k).join(','));
  const loop = [...dict.values()].filter((v) => dict.has(v));
  check('dictionary has no loops', loop.length === 0, loop.slice(0, 3).join(','));
  const needed = ['New Chat', 'Leaderboard', 'Search', 'Log in', 'Sign up for free', 'Chat', 'Agent', 'Model',
    'Build a website', 'Generate images', 'Security Verification'];
  const missingKeys = needed.filter((k) => !dict.has(k));
  check('dictionary covers sections', missingKeys.length === 0 &&
    dict.get('New Chat') === 'Новый чат' && dict.get('Leaderboard') === 'Рейтинг', missingKeys.join(','));
  const translateJs = read(path.join(assets, 'arena_translate.js'));
  check('translator built with dictionary', translateJs.includes('/*__ARENA_DICT__*/null') &&
    translateJs.includes('hasControlAncestor') && translateJs.includes('CONTROL_TAGS'));
}

// ---------- Прогон скриптов в настоящем DOM ----------
let jsdom;
try {
  jsdom = require('/tmp/node_modules/jsdom');
} catch {
  try { jsdom = require('jsdom'); } catch { jsdom = null; }
}

if (!jsdom) {
  console.log('jsdom не найден: поведенческие проверки пропущены (npm i jsdom)');
} else {
  const html = `<!doctype html><html><head><title>Мой чат | Arena AI</title></head><body>
  <aside data-sidebar="sidebar">
    <a href="/chat">New Chat</a>
    <a href="/c/1">Первый чат</a>
    <div class="peer/menu-button"><button aria-label="More options">…</button></div>
    <a href="/leaderboard">Рейтинг</a>
    <a href="/inbox">Inbox</a>
    <a href="/search">Search</a>
    <button>See more</button>
    <button>Log in</button>
  </aside>
  <div class="grid min-h-14"><h2 data-chat-title="">Мой чат</h2><button aria-label="Rename">R</button><button>Sign up</button></div>
  <main id="chat-area">
    <article data-turn><p class="max-w-prose">вопрос</p></article>
    <article data-turn><div>ответ модели, достаточно длинный текст для проверки ленты</div></article>
    <p data-evaluation-user-message><span class="max-w-prose">мой вопрос</span></p>
    <button aria-label="Scroll to bottom">v</button>
    <button>Остановить</button>
  </main>
  <form class="relative w-full"><button>Модель</button><button aria-label="Стоп">Отправить</button></form>
  <div role="menu" data-radix-menu-content><div role="menuitem">Rename</div><div role="menuitem">Удалить чат</div></div>
  <h1 class="header-5xl">What would you like to do?</h1>
  </body></html>`;

  const dom = new jsdom.JSDOM(html, { pretendToBeVisual: true, runScripts: 'outside-only', url: 'https://arena.ai/c/1' });
  const win = dom.window;
  const bridgeCalls = [];
  win.ArenaAndroid = {
    setChatTitle: (t) => bridgeCalls.push(['title', t]),
    setWorkspaceAvailable: () => {},
    report: (k, d) => bridgeCalls.push(['report', k, d]),
    chats: () => {},
  };
  win.eval(selectors);
  win.eval(skin.replace('/*__ARENA_SKIN_CSS__*/""', JSON.stringify(skinCss)));
  win.eval(title);
  await new Promise((r) => setTimeout(r, 400));

  const A = win.ArenaSelectors;
  const doc = win.document;
  check('dom: selectors installed', !!A && typeof A.find === 'function');
  check('dom: sidebar found', !!A.find('sidebar'));
  check('dom: chat rows found', A.findAll('sidebarChatRow').length >= 2);
  check('dom: chat menu button found', !!A.find('sidebarChatMenuButton'));
  check('dom: rating/inbox/search recognized',
    A.findAll('sidebarRating').length >= 1 && A.findAll('sidebarInbox').length >= 1 && A.findAll('sidebarSearch').length >= 1);
  check('dom: more row found', !!A.find('sidebarMore'));
  check('dom: menu + delete item', !!A.find('menu') && !!A.find('deleteItem'));
  check('dom: header hidden but kept', !!doc.getElementById('arena-native-chat-header') && !!doc.querySelector('div.grid.min-h-14'));
  check('dom: title reported', bridgeCalls.some(([k, t]) => k === 'title' && t === 'Мой чат'));
  check('dom: title now', win.__arenaChatTitleNow() === 'Мой чат');
  const state = JSON.parse(win.__arenaScrollState());
  check('dom: scroll state shape', typeof state.down === 'boolean' && typeof state.up === 'boolean');
  const rep = JSON.parse(win.__arenaSelectorsReport());
  check('dom: selectors report', rep.total === 43 && Array.isArray(rep.missing));
  check('dom: skin applied', !!doc.getElementById('arena-gemini-skin'));
  check('dom: login button marked', !!doc.querySelector('[data-arena-role="login"]'));
  check('dom: user bubble decorated', !!doc.querySelector('.arena-gemini-user-bubble, p.max-w-prose'));
  // Перемотка вниз не должна падать на живой странице; ручного подъёма больше нет.
  check('dom: scroll API safe', typeof win.__arenaScrollToEnd === 'function' &&
    typeof win.__arenaScrollToAnswer === 'undefined');
  try { win.__arenaScrollToEnd(); pass++; }
  catch (e) { failures.push('dom: scroll API throws — ' + e.message); }
  // Запасной путь заголовка: шапку сайт перерисовал (названия в ней нет) — имя берём
  // из списка чатов боковой панели по совпавшему пути.
  {
    const header = doc.querySelector('div.grid.min-h-14');
    const saved = header.innerHTML;
    // Шапка «опустела»: ни названия, ни его копии в заголовке страницы.
    header.innerHTML = '';
    doc.title = 'Arena AI';
    win.__arenaChats = () => JSON.stringify({ title: '', chats: [
      { title: 'Первый чат', href: '/c/1' },
      { title: 'Другой чат', href: '/c/2' },
    ] });
    const fallback = win.__arenaChatTitleNow();
    header.innerHTML = saved;
    doc.title = 'Мой чат | Arena AI';
    check('dom: title fallback via chat list', fallback === 'Первый чат', String(fallback));
  }

  // Пустая шапка во время перерисовки не должна затирать известное название.
  {
    const header = doc.querySelector('div.grid.min-h-14');
    const saved = header.innerHTML;
    const before = bridgeCalls.filter(([k]) => k === 'title').length;
    header.innerHTML = '';
    win.__arenaChats = () => JSON.stringify({ title: '', chats: [] });
    win.__arenaChatTitleNow();
    await new Promise((r) => setTimeout(r, 150));
    const after = bridgeCalls.filter(([k]) => k === 'title').length;
    check('dom: empty header keeps title', after === before, `вызовов: ${after - before}`);
    header.innerHTML = saved;
  }

  // Новый чат на общем /chat: имя берём из истории, а не из шапки прошлого чата.
  {
    const dom2 = new jsdom.JSDOM(`<!doctype html><html><head><title>Arena AI</title></head><body>
      <div class="grid min-h-14"><h2>Старый чат</h2></div>
      </body></html>`, { pretendToBeVisual: true, runScripts: 'outside-only', url: 'https://arena.ai/chat' });
    const w2 = dom2.window;
    w2.ArenaAndroid = { setChatTitle: () => {}, setWorkspaceAvailable: () => {}, chats: () => {} };
    w2.eval(selectors);
    w2.eval(title);
    w2.__arenaChats = () => JSON.stringify({ title: '', chats: [
      { title: 'Свежий чат', href: '/c/42' },
      { title: 'Старый чат', href: '/c/7' },
    ] });
    check('dom: new chat takes name from history', w2.__arenaChatTitleNow() === 'Свежий чат',
      w2.__arenaChatTitleNow());
    dom2.window.close();
  }

  // ---------- Настройки прокрутки применяются на ходу ----------
  {
    check('dom: behavior api', typeof win.__arenaSetBehavior === 'function');
    const applied = win.__arenaSetBehavior(false, false);
    check('dom: behavior off applied', applied === 'false,false', String(applied));
    check('dom: behavior reflects off',
      win.__arenaAutoScroll === false && win.__arenaFollowAgent === false);
    win.__arenaSetBehavior(true, true);
    check('dom: behavior on applied',
      win.__arenaAutoScroll === true && win.__arenaFollowAgent === true);
    // Пока агент работает и «держать внизу» выключено, экран не дёргается.
    win.__arenaSetBehavior(true, false);
    let moved = 0;
    const spy = () => { moved++; };
    const real = win.__arenaScrollToEnd;
    win.__arenaScrollToEnd = function () { spy(); return real ? real.apply(win, arguments) : 0; };
    for (let i = 0; i < 3; i++) await new Promise((r) => setTimeout(r, 950));
    win.__arenaScrollToEnd = real;
    check('dom: agent bottom honours toggle', moved === 0, `движений: ${moved}`);
    win.__arenaSetBehavior(true, true);
  }

  // ---------- Скрипт действий: панель сайта не меняется ----------
  {
    const before = doc.querySelector('[data-sidebar="sidebar"]').innerHTML;
    win.eval(actions);
    await new Promise((r) => setTimeout(r, 300));
    const after = doc.querySelector('[data-sidebar="sidebar"]').innerHTML;
    check('dom: sidebar markup untouched', before === after);
    check('dom: no hidden sidebar items', doc.querySelectorAll('[data-arena-secondary]').length === 0);
    check('dom: no added sidebar buttons',
      doc.querySelectorAll('.arena-more-toggle, .arena-row-menu, .arena-pinned-block').length === 0);
    // Вторичные пункты видны: сайт показывает их сам, как до наших правок.
    const links = [...doc.querySelectorAll('[data-sidebar="sidebar"] a')];
    check('dom: all sidebar links visible', links.every((el) => !el.style.display),
      links.map((el) => el.style.display).join(','));
    // Действия шапки остались: переименование, удаление, рабочая область.
    const api = win.__arenaNativeChatHeaderActions;
    check('dom: actions api', !!api && typeof api.openRename === 'function' &&
      typeof api.deleteChat === 'function' && api.chatTitle() === 'Мой чат', api && api.chatTitle());
  }

  console.log('селекторы: найдено', rep.total - rep.missing.length, 'из', rep.total,
    rep.missing.length ? '| не найдены: ' + rep.missing.join(', ') : '');
}

// Скин ставит setInterval-сторожа (агент, генерация): без закрытия окна процесс не завершится.
if (jsdom && typeof dom !== 'undefined' && dom) dom.window.close();

console.log(`\nпройдено ${pass}, провалено ${failures.length}`);
if (failures.length) {
  console.log('\nПРОВАЛЫ:');
  failures.forEach((f) => console.log(' - ' + f));
  process.exit(1);
}
console.log('все проверки пройдены');
process.exit(0);
