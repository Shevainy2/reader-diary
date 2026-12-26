package ru.chitatelsky.dnevnik.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Public links shown in Profile → About. */
object AppLinks {
    const val WEBSITE = "https://shevainy2.github.io/reader-diary/"
    const val GITHUB = "https://github.com/Shevainy2/reader-diary"
    const val RELEASES = "$GITHUB/releases/latest"

    fun open(context: Context, url: String): Boolean = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.isSuccess
}
