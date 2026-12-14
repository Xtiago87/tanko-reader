package dev.tiago.tankoreader.ui.settings

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** When the last scan happened, split so the UI can pick the pt-BR text ("hoje, 21:38"). */
sealed interface LastScanLabel {
    data object Never : LastScanLabel
    data class Today(val time: String) : LastScanLabel
    data class Yesterday(val time: String) : LastScanLabel
    data class OnDate(val date: String, val time: String) : LastScanLabel

    companion object {
        private val TIME = DateTimeFormatter.ofPattern("HH:mm")
        private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        fun from(epochMillis: Long?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): LastScanLabel {
            if (epochMillis == null) return Never
            val scan = Instant.ofEpochMilli(epochMillis).atZone(zone)
            val today = now.atZone(zone).toLocalDate()
            val time = scan.format(TIME)
            return when (scan.toLocalDate()) {
                today -> Today(time)
                today.minusDays(1) -> Yesterday(time)
                else -> OnDate(scan.format(DATE), time)
            }
        }
    }
}
