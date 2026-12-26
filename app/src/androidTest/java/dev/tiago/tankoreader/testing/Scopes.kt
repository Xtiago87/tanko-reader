package dev.tiago.tankoreader.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/**
 * Cancels what runs in this scope and waits for it to end. Only then may a test close the database it
 * uses: cancelling does not interrupt a query, which would find the database closed (#91).
 */
fun CoroutineScope.cancelAndWait() {
    val job = coroutineContext.job
    runBlocking { job.cancelAndJoin() }
}
