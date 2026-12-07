package ai.arena.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Иконка приложения: исходник пользователя проверяется вручную глазами, а тест следит,
 * чтобы в проекте были все растровые размеры для старых Android и адаптивная иконка.
 */
class IconsTest {

    @Test
    fun `legacy mipmaps exist in every density`() {
        val densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        densities.forEach { density ->
            listOf("ic_launcher.png", "ic_launcher_round.png").forEach { name ->
                val file = File("src/main/res/mipmap-$density/$name")
                assertTrue("Нет ${file.path}", file.isFile)
                val bytes = file.readBytes()
                assertTrue("Повреждён ${file.path}", bytes.size > 1_000)
                // Сигнатура PNG: 89 50 4E 47.
                assertEquals("PNG-сигнатура ${file.path}", 0x89.toByte(), bytes[0])
                assertEquals("PNG-сигнатура ${file.path}", 0x50.toByte(), bytes[1])
            }
        }
    }

    @Test
    fun `adaptive icon uses new foreground and dark background`() {
        val xml = File("src/main/res/mipmap-anydpi-v26/ic_launcher.xml").readText()
        assertTrue(xml.contains("@drawable/ic_launcher_foreground"))
        assertTrue(xml.contains("@color/ic_launcher_background"))
        val foreground = File("src/main/res/drawable-nodpi/ic_launcher_foreground.png")
        assertTrue(foreground.isFile)
        assertTrue(foreground.length() > 10_000)
        val colors = File("src/main/res/values/colors.xml").readText()
        assertTrue(colors.contains("#070C16"))
    }
}
