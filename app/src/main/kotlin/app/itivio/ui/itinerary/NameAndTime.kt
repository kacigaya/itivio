package app.itivio.ui.itinerary

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * The stop name with its time at the end of the same line. When both do not fit, the time moves
 * below the name, so a long name keeps the full width and does not break early. Internal for the
 * wrap test.
 */
@Composable
internal fun NameAndTime(name: @Composable () -> Unit, time: @Composable () -> Unit) {
    Layout(contents = listOf(name, time), measurePolicy = NameAndTimeMeasurePolicy)
}

/**
 * The stack measurement of [NameAndTime]: both on one line, or the time under the name. The
 * intrinsic heights report the stacked sum, because [StopRow] sizes its rail with
 * `IntrinsicSize.Min`; the default max-of-children policy would stop the rail above the time.
 */
private object NameAndTimeMeasurePolicy : MultiContentMeasurePolicy {
    private val Name = 0
    private val Time = 1

    override fun MeasureScope.measure(measurables: List<List<Measurable>>, constraints: Constraints): MeasureResult {
        val gap = 12.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val timePlaceable = measurables[Time].first().measure(loose)
        val nameMeasurable = measurables[Name].first()
        val besideWidth = constraints.maxWidth - gap - timePlaceable.width
        val oneLine = nameMeasurable.maxIntrinsicWidth(constraints.maxHeight) <= besideWidth
        val namePlaceable = nameMeasurable.measure(loose.copy(maxWidth = if (oneLine) besideWidth else constraints.maxWidth))
        return if (oneLine) {
            val width = constraints.maxWidth
            val height = maxOf(namePlaceable.height, timePlaceable.height)
            layout(width, height) {
                namePlaceable.placeRelative(0, (height - namePlaceable.height) / 2)
                timePlaceable.placeRelative(width - timePlaceable.width, (height - timePlaceable.height) / 2)
            }
        } else {
            val nameHeight = namePlaceable.height
            layout(constraints.maxWidth, nameHeight + timePlaceable.height) {
                namePlaceable.placeRelative(0, 0)
                timePlaceable.placeRelative(0, nameHeight)
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int): Int =
        maxOf(measurables[Name].first().minIntrinsicWidth(height), measurables[Time].first().minIntrinsicWidth(height))

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int): Int =
        measurables[Name].first().maxIntrinsicWidth(height) + 12.dp.roundToPx() + measurables[Time].first().maxIntrinsicWidth(height)

    /** The height at [width]: both beside, or the name over the time. */
    private fun IntrinsicMeasureScope.heightAt(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int {
        val time = measurables[Time].first()
        val timeWidth = time.maxIntrinsicWidth(Constraints.Infinity)
        val besideWidth = width - 12.dp.roundToPx() - timeWidth
        val oneLine = measurables[Name].first().maxIntrinsicWidth(Constraints.Infinity) <= besideWidth
        return if (oneLine) {
            maxOf(measurables[Name].first().maxIntrinsicHeight(besideWidth), time.maxIntrinsicHeight(timeWidth))
        } else {
            measurables[Name].first().maxIntrinsicHeight(width) + time.maxIntrinsicHeight(timeWidth)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int =
        heightAt(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int =
        heightAt(measurables, width)
}
