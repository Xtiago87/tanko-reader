package dev.tiago.tankoreader.ui.reader

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * This flow, except that nothing passes while [hold] is true; then only the latest value does. A
 * value that cannot wait ([canWait] is false) passes anyway.
 */
internal fun <T> Flow<T>.heldWhile(hold: Flow<Boolean>, canWait: (T) -> Boolean): Flow<T> =
    combine(this, hold) { value, held -> value to held }
        .filter { (value, held) -> !held || !canWait(value) }
        .map { (value, _) -> value }
        .distinctUntilChanged()
