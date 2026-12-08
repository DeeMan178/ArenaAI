package ai.arena.app.presentation.site

import android.content.res.AssetManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Перевод интерфейса сайта Arena AI на русский: словарь точных строк и сборка скрипта,
 * который выполняется в WebView (см. `assets/arena_translate.js`).
 *
 * Правила словаря:
 * - ключ — строка на сайте как есть (регистр и пробелы важны);
 * - фразы из двух и более слов переводятся где угодно, отдельные слова — только в кнопках,
 *   ссылках и заголовках, чтобы не трогать сообщения чатов;
 * - перевод не должен совпадать с другим ключом, иначе перевод «зациклится».
 */
object SiteTranslator {

    private const val ASSET = "arena_translate.js"
    private const val MARKER = "/*__ARENA_DICT__*/null"

    /** Скрипт с подставленным словарём. */
    fun script(assets: AssetManager): String =
        buildScript(assets.open(ASSET).bufferedReader().use { it.readText() })

    /** Чистая сборка: используется в unit-тестах. */
    fun buildScript(assetJs: String): String {
        check(assetJs.contains(MARKER)) { "В $ASSET нет маркера словаря" }
        return assetJs.replace(MARKER, Json.encodeToString(dictionary))
    }

    val dictionary: Map<String, String> = buildMap {
        // Навигация и общие действия
        put("New Chat", "Новый чат")
        put("New chat", "Новый чат")
        put("New conversation", "Новый диалог")
        put("Leaderboard", "Рейтинг")
        put("Search", "Поиск")
        put("See more", "Ещё")
        put("View more", "Ещё")
        put("Back", "Назад")
        put("Home", "Главная")
        put("Chat", "Чат")
        put("Agent", "Агент")
        put("Agents", "Агенты")
        put("Model", "Модель")
        put("Models", "Модели")
        put("History", "История")
        put("Settings", "Настройки")
        put("Profile", "Профиль")
        put("Account", "Аккаунт")
        put("Help", "Помощь")
        put("Help Center", "Справочный центр")
        put("FAQ", "Вопросы и ответы")
        put("About Us", "О нас")
        put("Blog", "Блог")
        put("Join the Team", "Вакансии")
        put("Terms of Use", "Условия использования")
        put("Privacy Policy", "Политика конфиденциальности")
        put("Feedback", "Обратная связь")
        put("Report", "Пожаловаться")
        put("Report a bug", "Сообщить об ошибке")
        put("Contact us", "Связаться с нами")
        put("Learn more", "Подробнее")
        put("Got it", "Понятно")
        put("OK", "ОК")
        put("Yes", "Да")
        put("No", "Нет")
        put("Next", "Далее")
        put("Previous", "Назад")
        put("Done", "Готово")
        put("Skip", "Пропустить")
        put("Cancel", "Отмена")
        put("Confirm", "Подтвердить")
        put("Close", "Закрыть")
        put("Save", "Сохранить")
        put("Delete", "Удалить")
        put("Remove", "Удалить")
        put("Rename", "Переименовать")
        put("Edit", "Изменить")
        put("Share", "Поделиться")
        put("Copy", "Копировать")
        put("Copied", "Скопировано")
        put("Copy link", "Скопировать ссылку")
        put("Download", "Скачать")
        put("Upload", "Загрузить")
        put("Send", "Отправить")
        put("Stop", "Остановить")
        put("Regenerate", "Сгенерировать заново")
        put("Retry", "Повторить")
        put("Try again", "Попробовать снова")
        put("Clear", "Очистить")
        put("Clear chat", "Очистить чат")
        put("Pin", "Закрепить")
        put("Unpin", "Открепить")
        put("Pinned", "Закреплённые")
        put("Today", "Сегодня")
        put("Yesterday", "Вчера")
        put("Previous 7 Days", "Предыдущие 7 дней")
        put("Previous 30 Days", "Предыдущие 30 дней")
        put("This week", "На этой неделе")
        put("This month", "В этом месяце")
        put("Older", "Ранее")
        put("Loading", "Загрузка")
        put("Loading...", "Загрузка...")
        put("Something went wrong", "Что-то пошло не так")
        put("An error occurred", "Произошла ошибка")
        put("No results", "Ничего не найдено")
        put("No results found", "Ничего не найдено")
        put("Get started", "Начать")
        put("Welcome", "Добро пожаловать")
        put("Coming soon", "Скоро")
        put("Beta", "Бета")
        put("New", "Новое")

        // Вход и аккаунт
        put("Log In", "Войти")
        put("Log in", "Войти")
        put("Sign in", "Войти")
        put("Sign In", "Войти")
        put("Log Out", "Выйти")
        put("Log out", "Выйти")
        put("Sign out", "Выйти")
        put("Sign up", "Регистрация")
        put("Sign Up", "Регистрация")
        put("Sign up for free", "Бесплатная регистрация")
        put("Continue", "Продолжить")
        put("Continue with Google", "Продолжить с Google")
        put("Continue with email", "Продолжить с почтой")
        put("Your email", "Ваш email")
        put("Full Name", "Имя")
        put("Password", "Пароль")
        put("Forgot password?", "Забыли пароль?")
        put("Don't have an account?", "Нет аккаунта?")
        put("Already have an account?", "Уже есть аккаунт?")
        put("Create account", "Создать аккаунт")
        put("Verify", "Подтвердить")
        put("Resend", "Отправить снова")

        // Режимы Arena
        put("Battle", "Битва")
        put("Side by Side", "Бок о бок")
        put("Side-by-Side", "Бок о бок")
        put("Direct Chat", "Прямой чат")
        put("Anonymous", "Анонимно")
        put("Auto", "Авто")
        put("Vote", "Голосовать")
        put("A is better", "A лучше")
        put("B is better", "B лучше")
        put("Tie", "Ничья")
        put("Both are bad", "Оба плохи")
        put("Model A", "Модель A")
        put("Model B", "Модель B")
        put("Left", "Слева")
        put("Right", "Справа")
        put("Compare and test the latest models", "Сравнивайте и тестируйте новейшие модели")
        put("Let agents get work done for you", "Агенты сделают работу за вас")
        put("Unlock more with Arena", "Больше возможностей с Arena")
        put(
            "Sign up for free to access the world’s top AI models for chatting, coding, and creating, all in one place.",
            "Зарегистрируйтесь бесплатно: лучшие ИИ-модели для общения, кода и творчества в одном месте.",
        )
        put(
            "Sign up for free to access the world's top AI models for chatting, coding, and creating, all in one place.",
            "Зарегистрируйтесь бесплатно: лучшие ИИ-модели для общения, кода и творчества в одном месте.",
        )

        // Главная страница и подсказки
        put("Experience the frontier", "Испытайте передовые модели")
        put("Experience  the frontier", "Испытайте передовые модели")
        put("Build a website", "Создать сайт")
        put("Create a site or an app from a prompt", "Сайт или приложение по описанию")
        put("Generate images", "Генерация изображений")
        put("Create pictures from a description", "Картинки по описанию")
        put("Generate video", "Генерация видео")
        put("Create videos from text or images", "Видео по тексту или картинке")
        put("Search the Web", "Поиск в интернете")
        put("Get answers with live sources", "Ответы с актуальными источниками")
        put("Design a logo", "Придумать логотип")
        put("A clean mark for your brand", "Лаконичный знак для бренда")
        put("Shoot a product photo", "Сделать фото товара")
        put("Studio-quality product shots", "Студийные снимки товаров")
        put("Make a poster", "Сделать постер")
        put("Eye-catching event artwork", "Яркая афиша для события")
        put("Create a landing page", "Создать лендинг")
        put("Create a sleek, modern landing page", "Современная посадочная страница")
        put("Build a dashboard", "Создать дашборд")
        put("Turn data into interactive charts", "Данные в интерактивных графиках")
        put("Make a game", "Сделать игру")
        put("Build a playable browser game", "Игра, в которую можно играть в браузере")
        put("Catch up on the news", "Узнать новости")
        put("Today's top stories, summarized", "Главные новости дня кратко")
        put("Compare products", "Сравнить товары")
        put("Specs and reviews side by side", "Характеристики и отзывы рядом")
        put("Plan a trip", "Спланировать поездку")
        put("Itinerary, stays, and things to do", "Маршрут, жильё и развлечения")
        put("Ask anything", "Спросите что угодно")
        put("Message", "Сообщение")
        put("Type your message", "Введите сообщение")
        put("Type a message...", "Введите сообщение...")
        put("What can I help with?", "Чем я могу помочь?")
        put("How can I help you today?", "Как я могу помочь вам сегодня?")
        // Приветствие на пустом экране нового чата — утверждённая формулировка.
        put("What would you like to do?", "С чего начнем?")
        put("What would you like to do today?", "С чего начнем?")
        put("What's on your mind today?", "С чего начнем?")
        put("Where should we start?", "С чего начнем?")

        // Предупреждение на главной
        put(
            "Your conversations and certain other personal information will be disclosed to the relevant AI providers and may otherwise be disclosed publicly to help support our community and advance AI research.",
            "Ваши переписки и некоторые личные данные передаются соответствующим ИИ-провайдерам и могут быть опубликованы, чтобы поддержать сообщество и развивать исследования ИИ.",
        )
        put(
            "Do not submit to our Services any personal information or other sensitive information that you would not want to be shared publicly.",
            "Не отправляйте в сервис личную или конфиденциальную информацию, которую вы не хотели бы публиковать.",
        )
        put(
            "By continuing to use our Services, you acknowledge and direct us to engage in such sharing.",
            "Продолжая пользоваться сервисом, вы соглашаетесь на такую передачу.",
        )

        // Рейтинг
        put("Text", "Текст")
        put("WebDev", "Веб-разработка")
        put("Vision", "Зрение")
        put("Image", "Изображения")
        put("Video", "Видео")
        put("Coding", "Код")
        put("Hard Prompts", "Сложные запросы")
        put("Style Control", "Контроль стиля")
        put("Difficulty", "Сложность")
        put("Rank", "Место")
        put("Score", "Баллы")
        put("Votes", "Голоса")
        put("Organization", "Организация")
        put("License", "Лицензия")
        put("Context", "Контекст")
        put("Cost", "Цена")
        put("Time", "Время")
        put("Top 15", "Топ-15")
        put("Index", "Индекс")
        put("\$/task", "\$/задача")
        put("Time/task", "Время/задача")
        put("View Leaderboard", "Открыть рейтинг")
        put("Related Indexes", "Связанные индексы")
        put("Best score for the cost", "Лучший результат за свою цену")
        put("Median cost per task (last 14 days)", "Медианная цена за задачу (последние 14 дней)")
        put("Pareto Frontier: Agent Arena Index", "Граница Парето: индекс Agent Arena")
        put("On the Pareto frontier", "На границе Парето")
        put("Agent Arena Index", "Индекс Agent Arena")
        put("Alignment Index", "Индекс согласованности")
        put("Coding Index", "Индекс программирования")
        put("Work Index", "Индекс работы")
        put("Chat Index", "Индекс чата")
        put("Generations", "Генерации")
        put("Text-to-Image", "Текст → изображение")
        put("Text-to-Video", "Текст → видео")
        put("Image-to-Video", "Изображение → видео")
        put("Single Image Edit", "Редактирование одного изображения")
        put("Multi Image Edit", "Редактирование нескольких изображений")
        put("Which model is the best at knowledge work?", "Какая модель лучше всего справляется с интеллектуальной работой?")
        put("Which agents are best at real coding work?", "Какие агенты лучше всего пишут реальный код?")
        put(
            "Which agent best aligns with your intent and reports honestly?",
            "Какой агент лучше понимает ваши намерения и честно отчитывается?",
        )
        put("Live Agent Sessions", "Живые сессии агентов")
        put("Session complete", "Сессия завершена")
        put("Reading files", "Чтение файлов")
        put("Reading a web page", "Чтение веб-страницы")
        put("Start a chat", "Начать чат")
        put("Model Capabilities", "Возможности моделей")
        put("First impressions of new models, straight from the Arena team.", "Первые впечатления о новых моделях от команды Arena.")
        put("Arena News", "Новости Arena")
        put("The latest posts from the Arena blog.", "Свежие записи из блога Arena.")

        // Режим агента и сборка
        put("New Agent", "Новый агент")
        put("Agent Mode", "Режим агента")
        put("Stop Agent", "Остановить агента")
        put("Working", "Работаю")
        put("Thinking", "Думаю")
        put("Thinking...", "Думаю...")
        put("Completed", "Завершено")
        put("In progress", "В процессе")
        put("Failed", "Ошибка")
        put("Files", "Файлы")
        put("Preview", "Предпросмотр")
        put("Code", "Код")
        put("Run", "Запустить")
        put("Deploy", "Опубликовать")
        put("Publish", "Опубликовать")
        put("Open in new tab", "Открыть в новой вкладке")

        // Лимиты и тарифы
        put("Credits", "Кредиты")
        put("Daily limit", "Дневной лимит")
        put("You have reached your daily limit", "Дневной лимит исчерпан")
        put("Upgrade", "Улучшить")
        put("Free", "Бесплатно")
        put("Subscribe", "Подписаться")
        put("Try for free", "Попробовать бесплатно")

        // Проверка безопасности
        put("Security Verification", "Проверка безопасности")
        put(
            "Please complete this quick security check to continue. This helps us keep the platform safe for everyone.",
            "Пройдите короткую проверку безопасности, чтобы продолжить. Так мы защищаем платформу.",
        )
        put("Verify you are human", "Подтвердите, что вы человек")
        put("Protected by Cloudflare", "Защищено Cloudflare")
    }
}
