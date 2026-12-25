package com.ivy.attributions

import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

class AttributionsProvider @Inject constructor() {
    private val attributionItems = persistentListOf(
        AttributionItem.Divider(sectionName = "Icons"),
        AttributionItem.Attribution(name = "iconsax", link = "https://iconsax.io"),
        AttributionItem.Attribution(
            name = "Material Symbols Google",
            link = "https://fonts.google.com/icons"
        ),
        AttributionItem.Attribution(
            name = "coolicons",
            link = "https://coolicons.cool"
        ),
        AttributionItem.Attribution(
            name = "Phosphor Icons (MIT License)",
            link = "https://phosphoricons.com"
        ),

        // Where the rates of the exchange rates screen come from
        AttributionItem.Divider(sectionName = "Exchange rates"),
        AttributionItem.Attribution(name = "Frankfurter", link = "https://frankfurter.dev"),
        AttributionItem.Attribution(
            name = "currency-api",
            link = "https://github.com/fawazahmed0/exchange-api"
        ),

        AttributionItem.Divider(sectionName = "Tech Stack"),
        AttributionItem.Attribution(
            name = "Kotlin",
            link = "https://kotlinlang.org"
        ),
        AttributionItem.Attribution(
            name = "Jetpack Compose",
            link = "https://developer.android.com/jetpack/compose"
        ),
        AttributionItem.Attribution(
            name = "Kotlin Coroutines",
            link = "https://kotlinlang.org/docs/coroutines-overview.html"
        ),
        AttributionItem.Attribution(
            name = "Kotlin Flow",
            link = "https://kotlinlang.org/docs/flow.html"
        ),
        AttributionItem.Attribution(
            name = "Hilt",
            link = "https://dagger.dev/hilt"
        ),
        AttributionItem.Attribution(
            name = "ArrowKt",
            link = "https://arrow-kt.io"
        ),
        AttributionItem.Attribution(
            name = "DataStore",
            link = "https://developer.android.com/topic/libraries/architecture/datastore"
        ),
        AttributionItem.Attribution(
            name = "Room DB",
            link = "https://developer.android.com/training/data-storage/room"
        ),
        AttributionItem.Attribution(
            name = "Ktor Client",
            link = "https://ktor.io/docs/getting-started-ktor-client.html"
        ),
        AttributionItem.Attribution(
            name = "KotlinX Serialization",
            link = "https://kotlinlang.org/docs/serialization.html"
        ),
        AttributionItem.Attribution(name = "Timber")
    )

    fun provideAttributions(): ImmutableList<AttributionItem> {
        return attributionItems
    }
}
