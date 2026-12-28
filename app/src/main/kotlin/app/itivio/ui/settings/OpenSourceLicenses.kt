package app.itivio.ui.settings

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import app.itivio.R

enum class License(@StringRes val title: Int, @StringRes val short: Int, @RawRes val text: Int, @StringRes val summary: Int) {
    Apache2(R.string.license_apache_2_0, R.string.license_apache_2_0_short, R.raw.license_apache_2_0, R.string.license_apache_2_0_summary),
    Bsd3(R.string.license_bsd_3_clause, R.string.license_bsd_3_clause_short, R.raw.license_bsd_3_clause, R.string.license_bsd_3_clause_summary),
    Bsd2(R.string.license_bsd_2_clause, R.string.license_bsd_2_clause_short, R.raw.license_bsd_2_clause, R.string.license_bsd_2_clause_summary),
    Mit(R.string.license_mit, R.string.license_mit_short, R.raw.license_mit, R.string.license_mit_summary),
    Ofl(R.string.license_ofl_1_1, R.string.license_ofl_1_1_short, R.raw.license_ofl_1_1, R.string.license_ofl_1_1_summary),
    CcBy4(R.string.license_cc_by_4_0, R.string.license_cc_by_4_0_short, R.raw.license_cc_by_4_0, R.string.license_cc_by_4_0_summary),
    Etalab2(R.string.license_etalab_2_0, R.string.license_etalab_2_0_short, R.raw.license_etalab_2_0, R.string.license_etalab_2_0_summary),
    Gpl3(R.string.license_gpl_3_0, R.string.license_gpl_3_0, R.raw.license_gpl_3_0, R.string.license_gpl_3_0_summary),
}

class OpenSourceComponent(val name: String, val license: License, val version: String = "", @StringRes val kind: Int? = null)

val openSourceComponents = listOf(
    OpenSourceComponent("Jetpack Compose and Material 3", License.Apache2, "BOM 2026.12.00"),
    OpenSourceComponent("Material 3 Adaptive", License.Apache2, "1.3.0"),
    OpenSourceComponent("AndroidX Activity", License.Apache2, "1.13.0"),
    OpenSourceComponent("AndroidX Annotation", License.Apache2, "1.10.0"),
    OpenSourceComponent("AndroidX AppCompat", License.Apache2, "1.7.1"),
    OpenSourceComponent("AndroidX Arch Core", License.Apache2, "2.2.0"),
    OpenSourceComponent("AndroidX Autofill", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX Collection", License.Apache2, "1.6.0"),
    OpenSourceComponent("AndroidX Concurrent", License.Apache2, "1.1.0"),
    OpenSourceComponent("AndroidX Core", License.Apache2, "1.19.1"),
    OpenSourceComponent("AndroidX CursorAdapter", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX CustomView", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX DataStore", License.Apache2, "1.3.0"),
    OpenSourceComponent("AndroidX DrawerLayout", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX Emoji2", License.Apache2, "1.7.0"),
    OpenSourceComponent("AndroidX Fragment", License.Apache2, "1.8.9"),
    OpenSourceComponent("AndroidX Glance", License.Apache2, "1.2.0"),
    OpenSourceComponent("AndroidX Graphics", License.Apache2, "1.1.0"),
    OpenSourceComponent("AndroidX Interpolator", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX Lifecycle", License.Apache2, "2.11.1"),
    OpenSourceComponent("AndroidX Loader", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX Navigation 3", License.Apache2, "1.2.2"),
    OpenSourceComponent("AndroidX Navigation Event", License.Apache2, "1.1.1"),
    OpenSourceComponent("AndroidX Profile Installer", License.Apache2, "1.4.0"),
    OpenSourceComponent("AndroidX Resource Inspection", License.Apache2, "1.0.1"),
    OpenSourceComponent("AndroidX Room", License.Apache2, "2.8.5"),
    OpenSourceComponent("AndroidX SavedState", License.Apache2, "1.5.0"),
    OpenSourceComponent("AndroidX SQLite", License.Apache2, "2.6.2"),
    OpenSourceComponent("AndroidX Startup", License.Apache2, "1.2.0"),
    OpenSourceComponent("AndroidX Tracing", License.Apache2, "2.0.1"),
    OpenSourceComponent("AndroidX VectorDrawable", License.Apache2, "1.1.0"),
    OpenSourceComponent("AndroidX VersionedParcelable", License.Apache2, "1.1.1"),
    OpenSourceComponent("AndroidX ViewPager", License.Apache2, "1.0.0"),
    OpenSourceComponent("AndroidX Window", License.Apache2, "1.5.0"),
    OpenSourceComponent("AndroidX WorkManager", License.Apache2, "2.12.0"),
    OpenSourceComponent("Compose Multiplatform", License.Apache2, "1.13.0"),
    OpenSourceComponent("Compose Multiplatform Lifecycle", License.Apache2, "2.11.0"),
    OpenSourceComponent("Compose Multiplatform SavedState", License.Apache2, "1.3.6"),
    OpenSourceComponent("Kotlin standard library", License.Apache2, "2.5.0"),
    OpenSourceComponent("Kotlin coroutines", License.Apache2, "1.11.0"),
    OpenSourceComponent("kotlinx.serialization", License.Apache2, "1.13.0"),
    OpenSourceComponent("kotlinx-datetime", License.Apache2, "0.8.0"),
    OpenSourceComponent("kotlinx-io", License.Apache2, "0.9.1"),
    OpenSourceComponent("atomicfu", License.Apache2, "0.33.0"),
    OpenSourceComponent("JetBrains Java Annotations", License.Apache2, "26.1.0"),
    OpenSourceComponent("Ktor", License.Apache2, "3.6.2"),
    OpenSourceComponent("Koin", License.Apache2, "4.2.2"),
    OpenSourceComponent("OkHttp", License.Apache2, "5.5.1"),
    OpenSourceComponent("Okio", License.Apache2, "3.18.2"),
    OpenSourceComponent("Guava ListenableFuture", License.Apache2, "1.0"),
    OpenSourceComponent("JSpecify", License.Apache2, "1.0.0"),
    OpenSourceComponent("Stately", License.Apache2, "2.1.0"),
    OpenSourceComponent("kaml", License.Apache2, "0.79.0"),
    OpenSourceComponent("snakeyaml-engine-kmp", License.Apache2, "3.1.1"),
    OpenSourceComponent("Compose HTML converter", License.Apache2, "1.1.1"),
    OpenSourceComponent("javamath2kmp", License.Apache2, "1.1"),
    OpenSourceComponent("ByteSize", License.Apache2, "2.4.0"),
    OpenSourceComponent("UrlEncoder", License.Apache2, "1.6.0"),
    OpenSourceComponent("ktxml", License.Apache2, "1.0.0"),
    OpenSourceComponent("JavaCPP", License.Apache2, "1.5.14"),
    OpenSourceComponent("Material Symbols", License.Apache2, kind = R.string.licenses_icons),
    OpenSourceComponent("MapLibre Compose", License.Bsd3, "0.21.0"),
    OpenSourceComponent("Protocol Buffers (DataStore, Glance)", License.Bsd3, "1.3.0 · 1.2.0"),
    OpenSourceComponent("OSM Liberty", License.Bsd3, kind = R.string.licenses_map_style),
    OpenSourceComponent("MapLibre Native FFI", License.Bsd2, "0.202611.0"),
    OpenSourceComponent("Spatial K", License.Mit, "0.8.0"),
    OpenSourceComponent("SLF4J", License.Mit, "2.0.19"),
    OpenSourceComponent("OpenFreeMap Liberty", License.Mit, kind = R.string.licenses_map_style),
    OpenSourceComponent("Google Sans Flex", License.Ofl, kind = R.string.licenses_typeface),
    OpenSourceComponent("Allo", License.Ofl, kind = R.string.licenses_typeface),
    OpenSourceComponent("OpenMapTiles", License.CcBy4, kind = R.string.licenses_map_style),
    OpenSourceComponent("Positionnement dans la rame (RATP, Île-de-France Mobilités)", License.Etalab2, kind = R.string.licenses_dataset),
)

val openSourceLicenses: Map<License, List<OpenSourceComponent>> =
    openSourceComponents.groupBy { it.license }.toSortedMap()

private val listItem = Regex("""^([-*•]|\d+[.)]|\([a-z0-9]+\))\s""")
private val underline = Regex("""^[=\-]{3,}$""")

fun licenseParagraphs(text: String): List<String> =
    text.split(Regex("""\n\s*\n""")).mapNotNull { block ->
        block.lines().map { it.trim() }.filter { it.isNotEmpty() && !underline.matches(it) }
            .fold("") { acc, line -> if (acc.isEmpty()) line else acc + (if (listItem.containsMatchIn(line)) "\n" else " ") + line }
            .ifEmpty { null }
    }
