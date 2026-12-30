package dev.cluvex.zedsecure.domain.power

object PowerPolicy {
    data class Cadence(

        val tickMs: Long,

        val notifySeconds: Int,

        val autoPollSeconds: Int,
    )

    fun cadence(screenOn: Boolean, foreground: Boolean = false): Cadence = when {
        screenOn && foreground -> Cadence(tickMs = 1_000L, notifySeconds = 5, autoPollSeconds = 10)
        screenOn -> Cadence(tickMs = 5_000L, notifySeconds = 5, autoPollSeconds = 15)
        else -> Cadence(tickMs = 15_000L, notifySeconds = 60, autoPollSeconds = 60)
    }
}
