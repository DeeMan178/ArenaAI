package ai.arena.app.presentation.site

import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalAlignTop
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

/** Выпадающее меню приложения: настройки, API-разделы и диагностика. */
@Composable
internal fun AppMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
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
            // После длинного ответа экран остаётся внизу: этот пункт возвращает к его началу.
            MenuItem(Icons.Outlined.VerticalAlignTop, "К началу ответа", onScrollToAnswer)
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
