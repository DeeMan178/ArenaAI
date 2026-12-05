package ai.arena.app.data.local

import ai.arena.app.data.local.dao.ChatDao
import ai.arena.app.data.local.dao.LibraryDao
import ai.arena.app.data.local.dao.MessageDao
import ai.arena.app.data.local.dao.NotebookDao
import ai.arena.app.data.local.dao.ScheduledDao
import ai.arena.app.data.local.entity.ChatEntity
import ai.arena.app.data.local.entity.LibraryItemEntity
import ai.arena.app.data.local.entity.MessageEntity
import ai.arena.app.data.local.entity.NotebookEntity
import ai.arena.app.data.local.entity.ScheduledTaskEntity
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        NotebookEntity::class,
        LibraryItemEntity::class,
        ScheduledTaskEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ArenaDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun notebookDao(): NotebookDao
    abstract fun libraryDao(): LibraryDao
    abstract fun scheduledDao(): ScheduledDao
}
