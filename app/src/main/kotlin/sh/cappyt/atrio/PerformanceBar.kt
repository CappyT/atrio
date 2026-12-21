package sh.cappyt.atrio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import sh.cappyt.atrio.store.HubStore

/** True while the store says that the performance bar shows over the apps. The tile of the Device Panel follows it. */
internal fun HubStore.performanceBar(scope: CoroutineScope): StateFlow<Boolean> =
    state.map { it.readingsOverApps }.stateIn(scope, SharingStarted.Eagerly, state.value.readingsOverApps)

internal fun HubStore.setPerformanceBar(on: Boolean) = update { it.copy(readingsOverApps = on) }
