package ai.arena.app.data.repository

import ai.arena.app.data.local.dao.LibraryDao
import ai.arena.app.data.local.toDomain
import ai.arena.app.data.local.toEntity
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepositoryImpl(
    private val libraryDao: LibraryDao,
) : LibraryRepository {

    override fun observeItems(type: LibraryItemType): Flow<List<LibraryItem>> =
        libraryDao.observeByType(type.name).map { list -> list.map { it.toDomain() } }

    override suspend fun addItem(item: LibraryItem) = libraryDao.upsert(item.toEntity())

    override suspend fun deleteItem(id: String) = libraryDao.deleteById(id)
}
