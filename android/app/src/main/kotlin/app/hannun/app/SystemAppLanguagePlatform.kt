package app.hannun.app

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

internal class SystemAppLanguagePlatform(
    context: Context,
) : AppLanguagePlatform {
    private val context = context.applicationContext

    override fun currentTag(): String? =
        if (Build.VERSION.SDK_INT >= 33) {
            context
                .getSystemService(LocaleManager::class.java)
                .applicationLocales
                .get(0)
                ?.toLanguageTag()
        } else {
            AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
        }

    override fun apply(tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }
}
