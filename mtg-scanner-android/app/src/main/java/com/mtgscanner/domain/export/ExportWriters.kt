package com.mtgscanner.domain.export

import com.mtgscanner.data.collection.CollectionItem

/**
 * Pure export writers: collection rows in, file content out. No clock, no IO, no UI.
 * This is where the must-not-break invariant lives (a copy counted twice in the collection
 * is a copy counted twice in the file, and never lost). The exact header/line shape is the
 * part the owner can flip per service; it is one seam and covered by the export tests.
 */
object ExportWriters {

    data class Exported(val filename: String, val content: String)

    fun toManaBox(items: List<CollectionItem>): Exported {
        // ManaBox collection CSV. One line per (card printing, finish).
        val sb = StringBuilder()
        sb.append("Name,Quantity,Set,Collector Number,Foil,Language\n")
        for (item in items) {
            sb.append(csvField(item.name)).append(',')
                .append(item.quantity).append(',')
                .append(csvField(item.setCode.uppercase())).append(',')
                .append(csvField(item.collectorNumber)).append(',')
                .append(if (item.finish == "nonfoil") "No" else "Yes").append(',')
                .append(csvField(item.language)).append('\n')
        }
        return Exported("collection-manabox.csv", sb.toString())
    }

    fun toMoxfield(items: List<CollectionItem>): Exported {
        // Moxfield copy/paste decklist: "4 Name (SET) 235" with a * for foil.
        val sb = StringBuilder()
        for (item in items) {
            sb.append(item.quantity).append(' ')
                .append(item.name)
                .append(if (item.finish != "nonfoil") "*" else "")
                .append(" (").append(item.setCode.uppercase()).append(") ")
                .append(item.collectorNumber)
                .append('\n')
        }
        return Exported("collection-moxfield.csv", sb.toString())
    }

    private fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
