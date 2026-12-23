package com.ivy.data.repository

import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.DeleteOperation
import com.ivy.data.model.sync.Identifiable
import com.ivy.data.model.sync.UniqueId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RepositoryMemoFactory @Inject constructor(
    private val dataObserver: DataObserver,
    private val dispatchers: DispatchersProvider,
) {
    fun <T : Identifiable<TID>, TID : UniqueId> createMemo(
        getDataWriteSaveEvent: (List<T>) -> DataWriteEvent,
        getDateWriteDeleteEvent: (DeleteOperation<TID>) -> DataWriteEvent
    ): RepositoryMemo<T, TID> = RepositoryMemo(
        dataObserver = dataObserver,
        dispatchers = dispatchers,
        getDataWriteSaveEvent = getDataWriteSaveEvent,
        getDataWriteDeleteEvent = getDateWriteDeleteEvent,
    )
}

class RepositoryMemo<T : Identifiable<TID>, TID : UniqueId> internal constructor(
    private val dataObserver: DataObserver,
    private val dispatchers: DispatchersProvider,
    private val getDataWriteSaveEvent: (List<T>) -> DataWriteEvent,
    private val getDataWriteDeleteEvent: (DeleteOperation<TID>) -> DataWriteEvent,
) {

    // Reads are lock-free, so writes replace the map instead of mutating it
    @Volatile
    var items: Map<TID, T> = emptyMap()
        private set

    // A DB read must not overwrite the memo with rows older than a concurrent write
    private val mutex = Mutex()

    @Volatile
    var findAllMemoized = false
        private set

    suspend fun findAll(
        findAllOperation: suspend () -> List<T>,
        sortMemo: Collection<T>.() -> List<T>,
    ): List<T> {
        return if (findAllMemoized) {
            sortMemo(items.values)
        } else {
            withContext(dispatchers.io) {
                mutex.withLock {
                    findAllOperation().also {
                        memoize(it)
                        findAllMemoized = true
                    }.sortMemo()
                }
            }
        }
    }

    suspend fun findById(
        id: TID,
        findByIdOperation: suspend (TID) -> T?
    ): T? {
        return items[id] ?: withContext(dispatchers.io) {
            mutex.withLock {
                items[id] ?: findByIdOperation(id)?.also { memoize(listOf(it)) }
            }
        }
    }

    suspend fun findByIds(
        ids: List<TID>,
        findByIdOperation: suspend (TID) -> T?
    ): List<T> = ids.mapNotNull { id -> findById(id, findByIdOperation) }

    suspend fun save(
        value: T,
        writeOperation: suspend (T) -> Unit,
    ) {
        withContext(dispatchers.io) {
            mutex.withLock {
                writeOperation(value)
                memoize(listOf(value))
            }
            dataObserver.post(getDataWriteSaveEvent(listOf(value)))
        }
    }

    suspend fun saveMany(
        values: List<T>,
        writeOperation: suspend (List<T>) -> Unit,
    ) {
        withContext(dispatchers.io) {
            mutex.withLock {
                writeOperation(values)
                memoize(values)
            }
            dataObserver.post(getDataWriteSaveEvent(values))
        }
    }

    suspend fun deleteById(
        id: TID,
        deleteByIdOperation: suspend (TID) -> Unit,
    ) {
        withContext(dispatchers.io) {
            mutex.withLock {
                deleteByIdOperation(id)
                items = items - id
            }
            dataObserver.post(
                getDataWriteDeleteEvent(DeleteOperation.Just(listOf(id)))
            )
        }
    }

    suspend fun deleteAll(
        deleteAllOperation: suspend () -> Unit,
    ) {
        withContext(dispatchers.io) {
            mutex.withLock {
                deleteAllOperation()
                items = emptyMap()
            }
            dataObserver.post(getDataWriteDeleteEvent(DeleteOperation.All))
        }
    }

    /** Call after rows were written without this memo. */
    suspend fun invalidate() {
        mutex.withLock {
            items = emptyMap()
            findAllMemoized = false
        }
    }

    private fun memoize(newItems: List<T>) {
        items = items + newItems.associateBy { it.id }
    }
}
