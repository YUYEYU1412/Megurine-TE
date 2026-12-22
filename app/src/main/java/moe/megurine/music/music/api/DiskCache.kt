package moe.megurine.music.music.api

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class DiskCache<T>(
    private val fileProvider: () -> File,
    private val encode: (T) -> String,
    private val decode: (String) -> T?,
) {
    private val lock = Mutex()

    suspend fun read(): T? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val file = fileProvider()
                if (!file.isFile) return@withLock null
                decode(file.readText())
            }.getOrNull()
        }
    }

    suspend fun write(value: T) = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val file = fileProvider()
                val temp = File(file.parentFile, "${file.name}.tmp")
                temp.writeText(encode(value))
                if (!temp.renameTo(file)) {
                    file.delete()
                    if (!temp.renameTo(file)) temp.delete()
                }
            }.let {}
        }
    }

    suspend fun delete() = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching { fileProvider().delete() }.let {}
        }
    }
}
