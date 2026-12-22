package com.example.ui.components

import java.util.Locale

const val ODP_FILTER_NONE_KEY = "__NO_ODP__"

data class OdpFilterOption(
    val key: String,
    val label: String,
    val count: Int
)

object AreaDueFilterHelper {
    fun normalizeOdpKey(odpLocation: String): String {
        val trimmed = odpLocation.trim()
        return if (trimmed.isEmpty()) ODP_FILTER_NONE_KEY else trimmed.lowercase(Locale.ROOT)
    }

    fun matchesOdpFilter(odpLocation: String, selectedOdpKey: String?): Boolean {
        if (selectedOdpKey.isNullOrBlank()) return true
        return normalizeOdpKey(odpLocation) == selectedOdpKey
    }

    fun buildOdpOptions(odpLocations: Iterable<String>): List<OdpFilterOption> {
        val countsByKey = linkedMapOf<String, Int>()
        val labelVariantsByKey = linkedMapOf<String, MutableMap<String, Int>>()

        for (raw in odpLocations) {
            val trimmed = raw.trim()
            val key = if (trimmed.isEmpty()) ODP_FILTER_NONE_KEY else trimmed.lowercase(Locale.ROOT)
            countsByKey[key] = (countsByKey[key] ?: 0) + 1
            if (key != ODP_FILTER_NONE_KEY) {
                val variants = labelVariantsByKey.getOrPut(key) { linkedMapOf() }
                variants[trimmed] = (variants[trimmed] ?: 0) + 1
            }
        }

        val namedOptions = countsByKey.entries
            .filter { it.key != ODP_FILTER_NONE_KEY }
            .map { (key, count) ->
                val bestLabel = labelVariantsByKey[key]
                    ?.maxByOrNull { it.value }
                    ?.key
                    ?: key.uppercase(Locale.ROOT)
                OdpFilterOption(
                    key = key,
                    label = bestLabel,
                    count = count
                )
            }
            .sortedBy { it.label.lowercase(Locale.ROOT) }

        val noneCount = countsByKey[ODP_FILTER_NONE_KEY] ?: 0
        return if (noneCount > 0) {
            namedOptions + OdpFilterOption(
                key = ODP_FILTER_NONE_KEY,
                label = "Tanpa ODP",
                count = noneCount
            )
        } else {
            namedOptions
        }
    }

    fun resolveOdpLabel(selectedOdpKey: String?, options: List<OdpFilterOption>): String? {
        if (selectedOdpKey.isNullOrBlank()) return null
        if (selectedOdpKey == ODP_FILTER_NONE_KEY) return "Tanpa ODP"
        return options.firstOrNull { it.key == selectedOdpKey }?.label
            ?: selectedOdpKey.uppercase(Locale.ROOT)
    }
}
