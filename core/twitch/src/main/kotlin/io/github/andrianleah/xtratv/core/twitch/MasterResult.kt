package io.github.andrianleah.xtratv.core.twitch

sealed interface MasterResult {
    data class Ready(val url: String) : MasterResult
    data object Offline : MasterResult
    data class Failed(val error: Throwable) : MasterResult
}
