package ai.arena.app.data.repository

import ai.arena.app.data.local.dao.ChatDao
import ai.arena.app.data.local.dao.NotebookDao
import ai.arena.app.data.local.toDomain
import ai.arena.app.data.local.toEntity
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.repository.NotebookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NotebookRepositoryImpl(
    private val notebookDao: NotebookDao,
    private val chatDao: ChatDao,
) : NotebookRepository {

    override fun observeNotebooks(): Flow<List<Notebook>> =
        notebookDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getNotebook(id: String): Notebook? = notebookDao.getById(id)?.toDomain()

    override suspend fun saveNotebook(notebook: Notebook) = notebookDao.upsert(notebook.toEntity())

    override suspend fun deleteNotebook(id: String) {
        // Чаты не удаляются вместе с блокнотом — они просто выходят из него.
        chatDao.detachNotebook(id)
        notebookDao.deleteById(id)
    }
}
