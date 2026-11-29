package com.riffle.app.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.riffle.core.domain.launcher.summon.SummonLaunch

/** One try at opening a link: [uri] in [packageName], or in whatever handles it when that is null. */
internal data class SummonLinkTarget(
    val uri: String,
    val packageName: String?,
)

/** [launch] in its own app, then its fallback in anything; whether either opened. */
internal fun openSummonLink(
    launch: SummonLaunch,
    start: (SummonLinkTarget) -> Boolean,
): Boolean {
    val targets =
        listOfNotNull(
            SummonLinkTarget(launch.uri, launch.packageName),
            launch.fallbackUri?.let { SummonLinkTarget(it, null) },
        ).distinct()
    return targets.any(start)
}

class AndroidSummonLinkLauncher(
    private val context: Context,
) {
    fun launch(launch: SummonLaunch): Boolean =
        openSummonLink(launch) { target ->
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(target.uri))
                        .setPackage(target.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
        }
}
