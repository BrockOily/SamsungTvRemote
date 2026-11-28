package com.example.tvremote

import android.content.Context

/** One shared TV connection for the app screen and the floating overlay. */
object TvHolder {
    @Volatile private var inst: TvClient? = null
    fun get(ctx: Context): TvClient =
        inst ?: synchronized(this) { inst ?: TvClient(ctx.applicationContext).also { inst = it } }
}
