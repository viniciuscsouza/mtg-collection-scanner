package com.mtgscanner.catalog

/** One printable version of a card in the offline catalog. */
data class CatalogCard(
    val id: Long,
    val scryfallId: String,
    val name: String,
    val setCode: String,
    val collectorNumber: String,
    val lang: String,
    val rarity: String?,
    val finishes: String,
    val isVariant: Boolean,
    val isPromo: Boolean,
) {
    val finishList: List<String> get() = finishes.split(',')

    /** The row a collection should store when several printings tie. */
    val preferredIdentity: Boolean get() = !isVariant && !isPromo
}
