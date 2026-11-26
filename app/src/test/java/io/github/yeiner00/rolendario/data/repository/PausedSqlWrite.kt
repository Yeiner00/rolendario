package io.github.yeiner00.rolendario.data.repository

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertTrue

/** Pausa una escritura real dentro de la transacción de Room, sin añadir otra transacción. */
internal class PausedSqlWrite(private val prefix: String) : AutoCloseable {
    private val claimed = AtomicBoolean()
    private val entered = CountDownLatch(1)
    private val release = CountDownLatch(1)

    fun onQuery(sql: String) {
        if (sql.startsWith(prefix, ignoreCase = true) && claimed.compareAndSet(false, true)) {
            entered.countDown()
            check(release.await(10, TimeUnit.SECONDS)) { "The competing operation did not release the SQL write" }
        }
    }

    fun awaitReached() {
        assertTrue("The tested operation must reach its real SQL write", entered.await(5, TimeUnit.SECONDS))
    }

    override fun close() { release.countDown() }
}
