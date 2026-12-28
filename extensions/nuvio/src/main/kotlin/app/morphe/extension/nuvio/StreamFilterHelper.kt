package app.morphe.extension.nuvio

import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import java.util.Locale
import java.util.regex.Pattern

object StreamFilterHelper {
    enum class Resolution(val label: String, val keywords: List<String>) {
        ALL("All Resolutions", emptyList()),
        UHD_4K("4K / 2160p", listOf("4k", "2160p", "uhd")),
        FHD_1080P("1080p", listOf("1080p", "fhd")),
        HD_720P("720p", listOf("720p", "hd"))
    }
    enum class MaxSize(val label: String, val maxBytes: Long) {
        UNLIMITED("Any Size", Long.MAX_VALUE),
        UNDER_5GB("< 5 GB", 5L * 1024 * 1024 * 1024),
        UNDER_15GB("< 15 GB", 15L * 1024 * 1024 * 1024),
        UNDER_30GB("< 30 GB", 30L * 1024 * 1024 * 1024)
    }
    var selectedResolution: Resolution = Resolution.ALL
    var selectedMaxSize: MaxSize = MaxSize.UNLIMITED
    private val SIZE_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(gb|mb)", Pattern.CASE_INSENSITIVE)

    @JvmStatic
    fun matchesFilter(titleOrDescription: String): Boolean {
        val lower = titleOrDescription.lowercase(Locale.ROOT)
        if (selectedResolution != Resolution.ALL && selectedResolution.keywords.none { lower.contains(it) }) return false
        if (selectedMaxSize != MaxSize.UNLIMITED) {
            val m = SIZE_PATTERN.matcher(lower)
            if (m.find()) {
                val v = m.group(1)?.toDoubleOrNull()
                val u = m.group(2)?.lowercase(Locale.ROOT)
                val bytes = if (v != null) when (u) {
                    "gb" -> (v * 1024 * 1024 * 1024).toLong()
                    "mb" -> (v * 1024 * 1024).toLong()
                    else -> null
                } else null
                if (bytes != null && bytes > selectedMaxSize.maxBytes) return false
            }
        }
        return true
    }

    @JvmStatic
    fun showFilterDialog(context: Context, onApply: Runnable) {
        val options = arrayOf("Resolution: ${selectedResolution.label}", "Max Size: ${selectedMaxSize.label}", "Reset Filters")
        AlertDialog.Builder(context)
            .setTitle("Filter Streams")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> { selectedResolution = Resolution.values()[(selectedResolution.ordinal + 1) % Resolution.values().size]; onApply.run(); showFilterDialog(context, onApply) }
                    1 -> { selectedMaxSize = MaxSize.values()[(selectedMaxSize.ordinal + 1) % MaxSize.values().size]; onApply.run(); showFilterDialog(context, onApply) }
                    2 -> { selectedResolution = Resolution.ALL; selectedMaxSize = MaxSize.UNLIMITED; Toast.makeText(context, "Filters reset", Toast.LENGTH_SHORT).show(); onApply.run() }
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }
}
