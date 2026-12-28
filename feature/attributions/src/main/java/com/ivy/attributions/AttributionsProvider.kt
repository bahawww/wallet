package com.ivy.attributions

import com.ivy.ui.R
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import javax.inject.Inject

private const val Apache = "Apache 2.0"
private const val Mit = "MIT"
private const val Cc0 = "CC0"

/** The table of tentang.md. Names and licenses are not translated; the full texts are in docs/licenses. */
class AttributionsProvider @Inject constructor() {
    fun provideAttributions(): ImmutableList<AttributionItem> = persistentListOf(
        group(R.string.k3_common_app),
        item("Ivy Wallet", "GPL-3.0", "github.com/Ivy-Apps"),
        group(R.string.k3_license_icons),
        item("Phosphor Icons", Mit, "phosphoricons.com"),
        item("Inter", "OFL 1.1", "rsms.me/inter"),
        group(R.string.k3_license_logos),
        item("Simple Icons", Cc0, "simpleicons.org"),
        item("Bootstrap Icons", Mit, "icons.getbootstrap.com"),
        item("Devicon", Mit, "devicon.dev"),
        item("idn-finlogos", "CC BY-NC 4.0", "github.com/search?q=idn-finlogos"),
        // Where the rates of the exchange rates screen come from
        group(R.string.k3_common_rates),
        item("Frankfurter", Mit, "frankfurter.dev"),
        item("currency-api", Cc0, "github.com/fawazahmed0/exchange-api"),
        group(R.string.k3_license_tech, Apache),
        item("Kotlin", null, "kotlinlang.org"),
        item("Jetpack Compose", null, "developer.android.com/jetpack/compose"),
        item("Kotlin Coroutines", null, "kotlinlang.org/docs/coroutines-overview.html"),
        item("Kotlin Flow", null, "kotlinlang.org/docs/flow.html"),
        item("Hilt", null, "dagger.dev/hilt"),
        item("ArrowKt", null, "arrow-kt.io"),
        item("DataStore", null, "developer.android.com/topic/libraries/architecture/datastore"),
        item("Room", null, "developer.android.com/training/data-storage/room"),
        item("Ktor", null, "ktor.io/docs/getting-started-ktor-client.html"),
        item("KotlinX Serialization", null, "kotlinlang.org/docs/serialization.html"),
        item("Timber", null, "github.com/JakeWharton/timber"),
        item("WorkManager", null, "developer.android.com/topic/libraries/architecture/workmanager"),
        item("Glance", null, "developer.android.com/develop/ui/compose/glance"),
        item("Coil", null, "coil-kt.github.io"),
        item("OpenCSV", null, "opencsv.sourceforge.net"),
        item("Commons Lang", null, "commons.apache.org"),
        item("Keval", Mit, "github.com/notKamui/Keval"),
    )

    private fun group(name: Int, license: String? = null): AttributionItem =
        AttributionItem.Divider(name, license)

    private fun item(name: String, license: String?, address: String): AttributionItem =
        AttributionItem.Attribution(name, license, "https://$address")
}
