/*
 * Грубая проверка отсутствующих импортов в Kotlin-файлах (без компилятора).
 *
 * Полной заменой сборке не является, но ловит самую частую ошибку ручных правок:
 * использован класс из другого пакета, а import не добавлен. Работает так:
 * 1. собирает все объявленные типы/функции проекта (по пакетам);
 * 2. для каждого файла ищет «чужие» типы (не из его пакета, не java.*, не kotlin.*);
 * 3. проверяет, что для них есть import или имя объявлено в том же файле.
 * Запуск: node tools/site-scripts/check-imports.mjs
 */
import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve(import.meta.dirname, '../..');
const srcRoot = path.join(root, 'app/src/main/java');
const testRoot = path.join(root, 'app/src/test/java');

function walk(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full, out);
    else if (entry.name.endsWith('.kt')) out.push(full);
  }
  return out;
}

const files = [...walk(srcRoot), ...walk(testRoot)];
const declared = new Map(); // type -> package
const funNames = new Set();
for (const file of files) {
  const text = fs.readFileSync(file, 'utf8');
  const pkg = /^package\s+([\w.]+)/m.exec(text)?.[1] ?? '';
  for (const m of text.matchAll(/^((?:@\w+(?:\([^)]*\))?\s*)*)(?:internal |private |public |abstract |open |sealed |data |enum |value )*(?:class|interface|object|enum class|annotation class)\s+([A-Z]\w*)/gm)) {
    declared.set(m[2], pkg);
  }
  // Вложенные типы: companion, sealed-ветки, вложенные классы.
  for (const m of text.matchAll(/^\s+(?:(?:internal |private |public |abstract |open |sealed |data |enum |value |object )*)+(?:object|class|interface)\s+([A-Z]\w*)/gm)) {
    declared.set(m[1], pkg);
  }
  for (const m of text.matchAll(/^(?:internal |private |public )?fun\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(\w+)\s*\(/gm)) {
    funNames.add(m[1]);
  }
}

// Пакеты, которые всегда доступны без импорта.
const IMPLICIT = [/^java\./, /^javax\./, /^kotlin\./, /^kotlinx\.coroutines\.flow\.(Flow)$/];
const KNOWN_EXTERNAL = new Set([
  'Composable', 'Modifier', 'Color', 'Alignment', 'Arrangement', 'Box', 'Column', 'Row', 'Spacer',
  'Text', 'Icon', 'IconButton', 'Surface', 'Button', 'Switch', 'SwitchDefaults', 'Slider', 'RadioButton',
  'RadioButtonDefaults', 'MaterialTheme', 'LazyColumn', 'remember', 'rememberSaveable', 'mutableStateOf',
  'getValue', 'setValue', 'LaunchedEffect', 'DisposableEffect', 'AnimatedVisibility', 'fadeIn', 'fadeOut',
  'animateContentSize', 'AnimatedContent', 'ModalBottomSheet', 'rememberModalBottomSheetState',
  'DropdownMenu', 'DropdownMenuItem', 'AlertDialog', 'TextButton', 'CircularProgressIndicator',
  'LinearProgressIndicator', 'navigationBarsPadding', 'statusBarsPadding', 'imePadding', 'size',
  'fillMaxWidth', 'fillMaxHeight', 'fillMaxSize', 'padding', 'width', 'height', 'weight',
  'RoundedCornerShape', 'CircleShape', 'clip', 'background', 'clickable', 'TextOverflow', 'TextAlign',
  'FontWeight', 'Icons', 'KeyboardArrowUp', 'KeyboardArrowDown', 'PushPin', 'Close', 'Edit', 'Folder',
  'AttachFile', 'PhotoCamera', 'PhotoLibrary', 'Tune', 'CollectionBookmark', 'Schedule', 'BugReport',
  'VerticalAlignTop', 'Logout', 'ArrowBack', 'AddCircleOutline', 'Visibility', 'VisibilityOff',
  'ArrowBack', 'Close', 'Refresh', 'Search', 'Language', 'AutoAwesome', 'Image', 'Videocam', 'Code',
  'Leaderboard', 'OpenInBrowser', 'Add', 'CollectionsBookmark', 'CloudOff', 'EmptyState', 'SparkleLogo',
]);

let problems = 0;
for (const file of files) {
  const text = fs.readFileSync(file, 'utf8');
  const pkg = /^package\s+([\w.]+)/m.exec(text)?.[1] ?? '';
  const imports = new Set();
  for (const m of text.matchAll(/^import\s+([\w.]+)(?:\s+as\s+(\w+))?/gm)) {
    const full = m[1];
    imports.add(m[2] ?? full.split('.').pop());
  }
  // Имена, объявленные в самом файле.
  const local = new Set([
    ...[...text.matchAll(/(?:class|interface|object|enum class|typealias)\s+([A-Z]\w*)/g)].map((m) => m[1]),
    ...[...text.matchAll(/fun\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(\w+)\s*\(/g)].map((m) => m[1]),
  ]);
  // Упоминания в комментариях и строках — не использование типа.
  const code = text
    .replace(/\/\*[\s\S]*?\*\//g, ' ')
    .replace(/\/\/[^\n]*/g, ' ')
    .replace(/"""([\s\S]*?)"""/g, ' ')
    .replace(/"(?:\\.|[^"\\])*"/g, ' ');
  const used = new Set();
  for (const m of code.matchAll(/\b[A-Z][A-Za-z0-9_]*\b/g)) {
    // Квалифицированное имя (`StreamEvent.TextDelta`) импортировать не нужно.
    const before = code.slice(Math.max(0, m.index - 2), m.index);
    if (/\.\s?$/.test(before)) continue;
    used.add(m[0]);
  }
  for (const name of used) {
    if (imports.has(name) || local.has(name)) continue;
    if (KNOWN_EXTERNAL.has(name)) continue;
    if (IMPLICIT.some((re) => re.test(name))) continue;
    const pkgOf = declared.get(name);
    if (pkgOf === undefined) continue;      // внешняя библиотека — компилятор проверит сам
    if (pkgOf === pkg) continue;            // свой пакет: импорт не нужен
    console.log(`${path.relative(root, file)}: нет import для ${name} (${pkgOf})`);
    problems++;
  }
}
console.log(problems ? `\nнайдено проблем: ${problems}` : 'импорты в порядке');
process.exit(problems ? 1 : 0);
