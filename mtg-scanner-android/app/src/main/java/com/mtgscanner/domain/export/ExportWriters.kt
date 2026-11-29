package com.mtgscanner.domain.export

import com.mtgscanner.data.collection.CollectionItem

/**
 * Pure export writers: collection rows in, file content out. No clock, no IO, no UI.
 * This is where the must-not-break invariant lives (a copy counted twice in the collection
 * is a copy counted twice in the file, and never lost).
 *
 * Schemas follow the services' own documented import columns (read from
 * manabox.app/guides/collection/import-export and Moxfield collection-CSV guides via the
 * review round; before that this file shipped invented headers):
 *  - ManaBox: header names supported columns verbatim; Foil is the documented enum
 *    normal|foil|etched.
 *  - Moxfield: quoted 7-column collection CSV ("Count","Name","Edition",...). Condition is
 *    out of the MVP, so its column is left empty rather than invented.
 */
object ExportWriters {

    data class Exported(val filename: String, val content: String)

    fun toManaBox(items: List<CollectionItem>): Exported {
        val sb = StringBuilder()
        sb.append("Name,Quantity,Set code,Collector number,Foil,Language\n")
        for (item in items) {
            sb.append(csvField(item.name)).append(',')
                .append(item.quantity).append(',')
                .append(csvField(item.setCode.uppercase())).append(',')
                .append(csvField(item.collectorNumber)).append(',')
                .append(foilValue(item.finish)).append(',')
                .append(csvField(item.language)).append('\n')
        }
        return Exported("collection-manabox.csv", sb.toString())
    }

    fun toMoxfield(items: List<CollectionItem>): Exported {
        val sb = StringBuilder()
        sb.append("\"Count\",\"Name\",\"Edition\",\"Condition\",\"Language\",\"Foil\",\"Collector Number\"\n")
        for (item in items) {
            sb.append('"').append(item.quantity).append("\",")
                .append('"').append(item.name.replace("\"", "\"\"")).append("\",")
                .append('"').append(item.setCode.uppercase()).append("\",")
                .append("\"\",")                                     // Condition: not tracked in the MVP
                .append('"').append(item.language).append("\",")
                .append('"').append(if (item.finish == "nonfoil") "FALSE" else "TRUE").append("\",")
                .append('"').append(item.collectorNumber).append("\"\n")
        }
        return Exported("collection-moxfield.csv", sb.toString())
    }

    private fun foilValue(finish: String): String = when (finish) {
        "foil" -> "foil"
        "etched" -> "etched"
        else -> "normal"
    }

    private fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
