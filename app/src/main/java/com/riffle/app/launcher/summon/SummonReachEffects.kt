package com.riffle.app.launcher.summon

import com.riffle.app.launcher.LauncherHapticEvent
import com.riffle.core.domain.launcher.summon.SummonReachEffect

/**
 * The haptic for a reach-through effect: a soft start when the ring arms, a light tick on each new aim (an item or a
 * chip), a firmer one when a level opens or closes, a confirm when something runs, a soft end for the menu.
 */
internal fun summonReachHapticFor(effect: SummonReachEffect): LauncherHapticEvent? =
    when (effect) {
        SummonReachEffect.Armed -> LauncherHapticEvent.GESTURE_START
        is SummonReachEffect.Aimed, is SummonReachEffect.AimedChip -> LauncherHapticEvent.DETENT
        is SummonReachEffect.Entered, is SummonReachEffect.WentBack -> LauncherHapticEvent.BOUNDARY
        is SummonReachEffect.Launch, is SummonReachEffect.EditRequested -> LauncherHapticEvent.COMMIT
        SummonReachEffect.MenuRequested -> LauncherHapticEvent.GESTURE_END
        is SummonReachEffect.Recentred,
        is SummonReachEffect.Tapped,
        is SummonReachEffect.PassedThrough,
        SummonReachEffect.Cancelled,
        -> null
    }
