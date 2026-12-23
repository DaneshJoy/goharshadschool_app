package ir.goharshadedu.school.ui

import android.content.Context
import android.graphics.Typeface

object AppFonts {
    private val cache = mutableMapOf<String, Typeface>()

    fun regular(context: Context): Typeface = load(context, "iranyekan_regular")

    fun medium(context: Context): Typeface = load(context, "iranyekan_medium")

    fun bold(context: Context): Typeface = load(context, "iranyekan_bold")

    fun extrabold(context: Context): Typeface = load(context, "iranyekan_extrabold")

    private fun load(context: Context, name: String): Typeface {
        cache[name]?.let { return it }
        val typeface = Typeface.createFromAsset(
            context.applicationContext.assets,
            "fonts/$name.ttf",
        )
        cache[name] = typeface
        return typeface
    }
}
