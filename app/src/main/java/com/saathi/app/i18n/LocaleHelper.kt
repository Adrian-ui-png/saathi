package com.saathi.app.i18n

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.saathi.app.model.AppLanguage
import java.util.Locale

private class LocalizedContextWrapper(
    base: Context,
    private val configContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = configContext.resources
    override fun getAssets(): AssetManager = configContext.assets
    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        LocalizedContextWrapper(
            base = baseContext,
            configContext = baseContext.createConfigurationContext(overrideConfiguration)
        )
}

fun Context.withLanguage(language: AppLanguage): Context {
    val locale = Locale.forLanguageTag(language.code)
    val config = Configuration(resources.configuration).apply {
        setLocale(locale)
        setLocales(LocaleList(locale))
    }
    val configContext = createConfigurationContext(config)
    return LocalizedContextWrapper(base = this, configContext = configContext)
}

@Composable
fun SaathiLocaleProvider(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val activityResultOwner = LocalActivityResultRegistryOwner.current
    val onBackPressedOwner = LocalOnBackPressedDispatcherOwner.current

    val localizedContext = remember(baseContext, language) {
        val locale = Locale.forLanguageTag(language.code)
        Locale.setDefault(locale)
        baseContext.withLanguage(language)
    }

    val providedValues = buildList<ProvidedValue<*>> {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedContext.resources.configuration)
        add(LocalResources provides localizedContext.resources)
        activityResultOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        onBackPressedOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }

    CompositionLocalProvider(*providedValues.toTypedArray()) {
        content()
    }
}
