package ai.arena.app.presentation.site

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.DividerDark
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary

/**
 * Меню Arena AI — бывший боковой список приложения, теперь компактное выпадающее меню
 * в правой части верхней панели. Основное меню экрана (слева) — меню самого сайта.
 */
@Composable
internal fun AppMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onReload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onNewChat: () -> Unit,
    onSiteSection: (String) -> Unit,
    showApiSections: Boolean,
    onSettings: () -> Unit,
    onLibrary: () -> Unit,
    onScheduled: () -> Unit,
    onNotebooks: () -> Unit,
    onLogout: () -> Unit,
    onDiagnostics: () -> Unit,
    onScrollToAnswer: () -> Unit,
) {
    Box {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
        ) {
            MenuHeader("Arena AI")
            MenuItem(Icons.Outlined.Edit, "Новый чат", onNewChat)
            MenuItem(Icons.Outlined.Refresh, "Обновить страницу", onReload)
            MenuItem(Icons.Outlined.VerticalAlignTop, "К началу ответа", onScrollToAnswer)
            MenuItem(Icons.Outlined.OpenInBrowser, "Открыть в браузере", onOpenInBrowser)
            MenuDivider()
            MenuHeader("Разделы сайта")
            MenuItem(Icons.Outlined.AutoAwesome, "Агент", { onSiteSection(SiteRoutes.AGENT) })
            MenuItem(Icons.Outlined.Image, "Картинки", { onSiteSection(SiteRoutes.IMAGE) })
            MenuItem(Icons.Outlined.Videocam, "Видео", { onSiteSection(SiteRoutes.VIDEO) })
            MenuItem(Icons.Outlined.Code, "Создать сайт", { onSiteSection(SiteRoutes.CODE) })
            MenuItem(Icons.Outlined.Search, "Поиск", { onSiteSection(SiteRoutes.SEARCH) })
            MenuItem(Icons.Outlined.Leaderboard, "Рейтинг моделей", { onSiteSection(SiteRoutes.LEADERBOARD) })
            MenuDivider()
            MenuHeader("Приложение")
            if (showApiSections) {
                MenuItem(Icons.Outlined.AddCircleOutline, "Новый блокнот", onNotebooks)
                MenuItem(Icons.Outlined.CollectionsBookmark, "Библиотека", onLibrary)
                MenuItem(Icons.Outlined.Schedule, "Запланировано", onScheduled)
                MenuItem(Icons.Outlined.Tune, "Настройка", onSettings)
                MenuDivider()
            } else {
                MenuItem(Icons.Outlined.Tune, "Настройки", onSettings)
                MenuDivider()
            }
            MenuItem(Icons.Outlined.BugReport, "Проверка сайта", onDiagnostics)
            MenuItem(Icons.AutoMirrored.Outlined.Logout, "Выйти из аккаунта", onLogout, tint = AccentBlue)
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = TextPrimary,
) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (tint == AccentBlue) AccentBlue else TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tint,
                )
            }
        },
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
    )
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = DividerDark,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
