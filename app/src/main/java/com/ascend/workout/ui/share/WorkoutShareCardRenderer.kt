package com.ascend.workout.ui.share

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.ascend.workout.data.local.entity.WorkoutSessionWithSets
import com.ascend.workout.domain.model.ExerciseTrackingType
import com.ascend.workout.domain.model.SetType
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WorkoutMath
import com.ascend.workout.ui.theme.AscendColors
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CARD_WIDTH = 1080
private const val CARD_HEIGHT = 1350
private const val MAX_DISPLAYED_EXERCISES = 7
private const val SHARED_CARDS_DIR = "shared_cards"
private const val WHITE_ARGB = 0xFFFFFFFF.toInt()

private val SHARE_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

data class ShareWorkoutExerciseRow(
    val name: String,
    val workingSetCount: Int,
    val bestSetLabel: String,
    val hasPr: Boolean
)

data class ShareWorkoutCardModel(
    val title: String,
    val dateLabel: String,
    val durationLabel: String,
    val volumeLabel: String,
    val completedSetsCount: Int,
    val prCount: Int,
    val exercises: List<ShareWorkoutExerciseRow>
)

data class WorkoutSharePalette(
    val backgroundTopArgb: Int,
    val backgroundBottomArgb: Int,
    val cardArgb: Int,
    val cardElevatedArgb: Int,
    val accentArgb: Int,
    val accentContainerArgb: Int,
    val onAccentContainerArgb: Int,
    val tertiaryArgb: Int,
    val textPrimaryArgb: Int,
    val textSecondaryArgb: Int,
    val outlineArgb: Int
)

val DefaultDarkSharePalette = WorkoutSharePalette(
    backgroundTopArgb = AscendColors.Background.toArgb(),
    backgroundBottomArgb = Color(0xFF0A0D12).toArgb(),
    cardArgb = AscendColors.Surface.toArgb(),
    cardElevatedArgb = AscendColors.SurfaceElevated.toArgb(),
    accentArgb = AscendColors.ExpressivePrimary.toArgb(),
    accentContainerArgb = AscendColors.ExpressiveContainer.toArgb(),
    onAccentContainerArgb = AscendColors.OnExpressiveContainer.toArgb(),
    tertiaryArgb = AscendColors.ExpressiveTertiary.toArgb(),
    textPrimaryArgb = AscendColors.TextPrimary.toArgb(),
    textSecondaryArgb = AscendColors.TextSecondary.toArgb(),
    outlineArgb = AscendColors.SurfaceBorder.toArgb()
)

@Composable
fun rememberWorkoutSharePalette(): WorkoutSharePalette {
    val scheme = MaterialTheme.colorScheme
    val isLightTheme = scheme.background.luminance() > 0.4f
    return remember(scheme, isLightTheme) {
        if (isLightTheme) {
            WorkoutSharePalette(
                backgroundTopArgb = AscendColors.Background.toArgb(),
                backgroundBottomArgb = Color(0xFF0A0D12).toArgb(),
                cardArgb = AscendColors.Surface.toArgb(),
                cardElevatedArgb = AscendColors.SurfaceElevated.toArgb(),
                accentArgb = ensureDarkSurfaceContrast(scheme.primary),
                accentContainerArgb = scheme.primaryContainer.toArgb(),
                onAccentContainerArgb = scheme.onPrimaryContainer.toArgb(),
                tertiaryArgb = ensureDarkSurfaceContrast(scheme.tertiary),
                textPrimaryArgb = AscendColors.TextPrimary.toArgb(),
                textSecondaryArgb = AscendColors.TextSecondary.toArgb(),
                outlineArgb = AscendColors.SurfaceBorder.toArgb()
            )
        } else {
            WorkoutSharePalette(
                backgroundTopArgb = scheme.background.toArgb(),
                backgroundBottomArgb = scheme.surfaceContainerLowest.toArgb(),
                cardArgb = scheme.surfaceContainer.toArgb(),
                cardElevatedArgb = scheme.surfaceContainerHigh.toArgb(),
                accentArgb = ensureDarkSurfaceContrast(scheme.primary),
                accentContainerArgb = scheme.primaryContainer.toArgb(),
                onAccentContainerArgb = scheme.onPrimaryContainer.toArgb(),
                tertiaryArgb = ensureDarkSurfaceContrast(scheme.tertiary),
                textPrimaryArgb = scheme.onSurface.toArgb(),
                textSecondaryArgb = scheme.onSurfaceVariant.toArgb(),
                outlineArgb = scheme.outlineVariant.toArgb()
            )
        }
    }
}

private fun ensureDarkSurfaceContrast(color: Color): Int {
    val argb = color.toArgb()
    if (color.luminance() >= 0.32f) return argb
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[2] = hsl[2].coerceAtLeast(0.76f)
    return ColorUtils.HSLToColor(hsl)
}

fun buildShareSummaryModel(
    sessionWithSets: WorkoutSessionWithSets,
    unit: WeightUnit,
    zoneId: ZoneId = ZoneId.systemDefault()
): ShareWorkoutCardModel {
    val session = sessionWithSets.session
    val endMillis = session.finishedAt ?: session.startedAt
    val dateLabel = Instant.ofEpochMilli(endMillis)
        .atZone(zoneId)
        .format(SHARE_DATE_FORMATTER)
    val durationSeconds = ((endMillis - session.startedAt) / 1000L).coerceAtLeast(0L)
    val durationLabel = WorkoutMath.formatDurationSeconds(durationSeconds)
    val volumeLabel = WorkoutMath.formatWeight(session.totalVolumeKg, unit)
    val completedSetsCount = sessionWithSets.sets.count { it.set.isCompleted }
    val prCount = sessionWithSets.sets.count { it.set.isCompleted && it.set.hasAnyPr }

    val exercises = sessionWithSets.sets
        .groupBy { it.set.exerciseOrder to it.exercise }
        .entries
        .sortedBy { it.key.first }
        .mapNotNull { (key, items) ->
            val exercise = key.second
            val completed = items.filter { it.set.isCompleted }
            if (completed.isEmpty()) return@mapNotNull null

            val working = completed.filter { !it.set.isWarmup && it.set.setType != SetType.WARMUP }
            val candidates = working.ifEmpty { completed }
            val hasPr = completed.any { it.set.hasAnyPr }
            val bestSetLabel = when (exercise.trackingType) {
                ExerciseTrackingType.TIMED -> {
                    val best = candidates.maxByOrNull { it.set.durationSeconds ?: 0 }!!.set
                    val loadPrefix = if (best.weightKg > 0.0) {
                        "+${WorkoutMath.formatWeight(best.weightKg, unit)} · "
                    } else {
                        ""
                    }
                    "$loadPrefix${best.durationSeconds ?: 0}s"
                }

                ExerciseTrackingType.CARDIO -> {
                    val best = candidates.maxWithOrNull(
                        compareBy({ it.set.distanceMeters ?: 0.0 }, { it.set.durationSeconds ?: 0 })
                    )!!.set
                    val distance = WorkoutMath.formatDistance(best.distanceMeters ?: 0.0, unit)
                    val duration = WorkoutMath.formatDurationSeconds((best.durationSeconds ?: 0).toLong())
                    "$distance · $duration"
                }

                ExerciseTrackingType.WEIGHT_REPS -> {
                    val best = candidates.maxByOrNull {
                        WorkoutMath.estimatedOneRepMaxKg(
                            it.set.weightKg.coerceAtLeast(0.0),
                            it.set.reps.coerceAtLeast(1),
                            it.set.rpe
                        )
                    }!!.set
                    "${WorkoutMath.formatWeight(best.weightKg, unit)} × ${best.reps}"
                }
            }

            ShareWorkoutExerciseRow(
                name = exercise.name,
                workingSetCount = candidates.size,
                bestSetLabel = bestSetLabel,
                hasPr = hasPr
            )
        }

    return ShareWorkoutCardModel(
        title = session.name.ifBlank { "Workout" },
        dateLabel = dateLabel,
        durationLabel = durationLabel,
        volumeLabel = volumeLabel,
        completedSetsCount = completedSetsCount,
        prCount = prCount,
        exercises = exercises
    )
}

fun renderWorkoutCardBitmap(
    model: ShareWorkoutCardModel,
    palette: WorkoutSharePalette
): Bitmap {
    val bitmap = createBitmap(CARD_WIDTH, CARD_HEIGHT)
    val canvas = Canvas(bitmap)

    val horizontalPadding = 64f
    val contentWidth = CARD_WIDTH - horizontalPadding * 2f

    // Background vertical gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            CARD_HEIGHT.toFloat(),
            palette.backgroundTopArgb,
            palette.backgroundBottomArgb,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

    // Subtle top-right athletic accent glow
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(palette.accentArgb, 22)
    }
    canvas.drawCircle(CARD_WIDTH - 110f, 90f, 260f, glowPaint)

    // Subtle inset card border
    val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ColorUtils.setAlphaComponent(palette.outlineArgb, 110)
    }
    canvas.drawRoundRect(
        RectF(24f, 24f, CARD_WIDTH - 24f, CARD_HEIGHT - 24f),
        36f,
        36f,
        outerBorderPaint
    )

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    // Header row: "ASCEND" pill on left + dateLabel right-aligned
    var cursorY = 58f
    val brandText = "ASCEND"
    val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.onAccentContainerArgb
        textSize = 23f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.14f
    }
    val brandPillWidth = brandTextPaint.measureText(brandText) + 44f
    val brandPillHeight = 46f
    val brandRect = RectF(horizontalPadding, cursorY, horizontalPadding + brandPillWidth, cursorY + brandPillHeight)
    fillPaint.color = palette.accentContainerArgb
    canvas.drawRoundRect(brandRect, 23f, 23f, fillPaint)
    canvas.drawText(
        brandText,
        brandRect.left + 22f,
        centeredBaseline(brandRect.centerY(), brandTextPaint),
        brandTextPaint
    )

    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textSecondaryArgb
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText(
        model.dateLabel,
        CARD_WIDTH - horizontalPadding,
        centeredBaseline(brandRect.centerY(), datePaint),
        datePaint
    )

    cursorY += brandPillHeight + 24f

    // Eyebrow
    val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.accentArgb
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.15f
    }
    canvas.drawText(
        "WORKOUT SUMMARY",
        horizontalPadding,
        cursorY - eyebrowPaint.fontMetrics.ascent,
        eyebrowPaint
    )
    cursorY += textLineHeight(eyebrowPaint) + 8f

    // Bold title (1-2 lines via StaticLayout)
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textPrimaryArgb
        textSize = 52f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titleLayout = StaticLayout.Builder
        .obtain(model.title, 0, model.title.length, titlePaint, contentWidth.toInt())
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .setMaxLines(2)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    canvas.withTranslation(horizontalPadding, cursorY) {
        titleLayout.draw(this)
    }
    cursorY += titleLayout.height

    // Optional PR badge pill
    if (model.prCount > 0) {
        cursorY += 14f
        val prLabel = if (model.prCount == 1) "★ 1 PR" else "★ ${model.prCount} PRs"
        val prTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.tertiaryArgb
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        val prPillWidth = prTextPaint.measureText(prLabel) + 36f
        val prPillHeight = 40f
        val prRect = RectF(horizontalPadding, cursorY, horizontalPadding + prPillWidth, cursorY + prPillHeight)
        fillPaint.color = ColorUtils.setAlphaComponent(palette.tertiaryArgb, 38)
        canvas.drawRoundRect(prRect, 20f, 20f, fillPaint)
        strokePaint.color = ColorUtils.setAlphaComponent(palette.tertiaryArgb, 175)
        canvas.drawRoundRect(prRect, 20f, 20f, strokePaint)
        canvas.drawText(
            prLabel,
            prRect.left + 18f,
            centeredBaseline(prRect.centerY(), prTextPaint),
            prTextPaint
        )
        cursorY += prPillHeight
    }

    cursorY += 26f

    // 3 Stat Cards: DURATION, VOLUME, SETS
    val statGap = 18f
    val statWidth = (contentWidth - statGap * 2f) / 3f
    val statHeight = 114f
    val stats = listOf(
        "DURATION" to model.durationLabel,
        "VOLUME" to model.volumeLabel,
        "SETS" to model.completedSetsCount.toString()
    )
    val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textSecondaryArgb
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.09f
    }
    stats.forEachIndexed { index, (label, value) ->
        val left = horizontalPadding + index * (statWidth + statGap)
        val rect = RectF(left, cursorY, left + statWidth, cursorY + statHeight)
        fillPaint.color = palette.cardArgb
        canvas.drawRoundRect(rect, 22f, 22f, fillPaint)
        strokePaint.color = ColorUtils.setAlphaComponent(palette.outlineArgb, 140)
        canvas.drawRoundRect(rect, 22f, 22f, strokePaint)

        canvas.drawText(
            label,
            rect.left + 22f,
            rect.top + 22f - statLabelPaint.fontMetrics.ascent,
            statLabelPaint
        )

        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimaryArgb
            textSize = 35f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        val maxValWidth = statWidth - 44f
        while (valuePaint.textSize > 24f && valuePaint.measureText(value) > maxValWidth) {
            valuePaint.textSize -= 2f
        }
        val fittedValue = TextUtils.ellipsize(value, valuePaint, maxValWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(
            fittedValue,
            rect.left + 22f,
            rect.bottom - 24f - valuePaint.fontMetrics.descent,
            valuePaint
        )
    }

    cursorY += statHeight + 28f

    // Exercises section header
    val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textSecondaryArgb
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.12f
    }
    canvas.drawText(
        "EXERCISES",
        horizontalPadding,
        cursorY - sectionPaint.fontMetrics.ascent,
        sectionPaint
    )
    cursorY += textLineHeight(sectionPaint) + 14f

    // Exercise list (up to 7)
    val displayedExercises = model.exercises.take(MAX_DISPLAYED_EXERCISES)
    val rowHeight = 76f
    val rowGap = 12f
    val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textPrimaryArgb
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textSecondaryArgb
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }
    val bestPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.accentArgb
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fontFeatureSettings = "tnum"
        textAlign = Paint.Align.RIGHT
    }
    val rowPrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.tertiaryArgb
        textSize = 17f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    if (displayedExercises.isEmpty()) {
        val emptyRect = RectF(horizontalPadding, cursorY, CARD_WIDTH - horizontalPadding, cursorY + rowHeight)
        fillPaint.color = palette.cardElevatedArgb
        canvas.drawRoundRect(emptyRect, 20f, 20f, fillPaint)
        strokePaint.color = ColorUtils.setAlphaComponent(palette.outlineArgb, 130)
        canvas.drawRoundRect(emptyRect, 20f, 20f, strokePaint)
        canvas.drawText(
            "No completed exercises logged",
            emptyRect.left + 24f,
            centeredBaseline(emptyRect.centerY(), subPaint),
            subPaint
        )
        cursorY += rowHeight
    } else {
        displayedExercises.forEachIndexed { index, row ->
            val top = cursorY + index * (rowHeight + rowGap)
            val rect = RectF(horizontalPadding, top, CARD_WIDTH - horizontalPadding, top + rowHeight)
            fillPaint.color = palette.cardElevatedArgb
            canvas.drawRoundRect(rect, 20f, 20f, fillPaint)
            strokePaint.color = ColorUtils.setAlphaComponent(palette.outlineArgb, 130)
            canvas.drawRoundRect(rect, 20f, 20f, strokePaint)

            val bestWidth = bestPaint.measureText(row.bestSetLabel)
            val availableNameWidth = (rect.width() - 48f - bestWidth - 24f).coerceAtLeast(120f)
            val ellipsizedName = TextUtils.ellipsize(
                row.name,
                namePaint,
                availableNameWidth,
                TextUtils.TruncateAt.END
            ).toString()

            canvas.drawText(
                ellipsizedName,
                rect.left + 24f,
                rect.top + 34f,
                namePaint
            )

            val setsLabel = if (row.workingSetCount == 1) "1 set" else "${row.workingSetCount} sets"
            val subBaseline = rect.top + 60f
            canvas.drawText(setsLabel, rect.left + 24f, subBaseline, subPaint)

            if (row.hasPr) {
                val setsWidth = subPaint.measureText(setsLabel)
                val prPillLeft = rect.left + 24f + setsWidth + 14f
                val prPillTop = rect.top + 41f
                val prTextWidth = rowPrPaint.measureText("PR")
                val prPillRect = RectF(
                    prPillLeft,
                    prPillTop,
                    prPillLeft + prTextWidth + 18f,
                    prPillTop + 24f
                )
                fillPaint.color = ColorUtils.setAlphaComponent(palette.tertiaryArgb, 40)
                canvas.drawRoundRect(prPillRect, 8f, 8f, fillPaint)
                strokePaint.color = ColorUtils.setAlphaComponent(palette.tertiaryArgb, 165)
                canvas.drawRoundRect(prPillRect, 8f, 8f, strokePaint)
                canvas.drawText(
                    "PR",
                    prPillRect.left + 9f,
                    centeredBaseline(prPillRect.centerY(), rowPrPaint),
                    rowPrPaint
                )
            }

            canvas.drawText(
                row.bestSetLabel,
                rect.right - 24f,
                centeredBaseline(rect.centerY(), bestPaint),
                bestPaint
            )
        }
        cursorY += displayedExercises.size * rowHeight + (displayedExercises.size - 1) * rowGap
    }

    val remainingCount = model.exercises.size - displayedExercises.size
    if (remainingCount > 0) {
        val morePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondaryArgb
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val moreLabel = if (remainingCount == 1) {
            "+ 1 more exercise"
        } else {
            "+ $remainingCount more exercises"
        }
        canvas.drawText(
            moreLabel,
            horizontalPadding + 8f,
            cursorY + 14f - morePaint.fontMetrics.ascent,
            morePaint
        )
    }

    // Footer divider & attribution
    val dividerY = CARD_HEIGHT - 96f
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(palette.outlineArgb, 110)
        strokeWidth = 1.5f
    }
    canvas.drawLine(
        horizontalPadding,
        dividerY,
        CARD_WIDTH - horizontalPadding,
        dividerY,
        dividerPaint
    )

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.blendARGB(palette.textSecondaryArgb, WHITE_ARGB, 0.1f)
        textSize = 22f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    canvas.drawText(
        "Logged offline with Ascend",
        horizontalPadding,
        centeredBaseline(CARD_HEIGHT - 60f, footerPaint),
        footerPaint
    )

    return bitmap
}

suspend fun renderAndShareWorkoutCard(
    context: Context,
    sessionWithSets: WorkoutSessionWithSets,
    unit: WeightUnit,
    palette: WorkoutSharePalette = DefaultDarkSharePalette
): Result<Unit> = runCatching {
    val (model, bitmap) = withContext(Dispatchers.Default) {
        val summary = buildShareSummaryModel(sessionWithSets = sessionWithSets, unit = unit)
        summary to renderWorkoutCardBitmap(model = summary, palette = palette)
    }

    val outFile = try {
        withContext(Dispatchers.IO) {
            val shareDir = File(context.cacheDir, SHARED_CARDS_DIR).apply { mkdirs() }
            shareDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
                ?.forEach { it.delete() }

            val targetFile = File(shareDir, "ascend_workout_${System.currentTimeMillis()}.png")
            FileOutputStream(targetFile).use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    error("Failed to compress workout summary PNG")
                }
            }
            targetFile
        }
    } finally {
        bitmap.recycle()
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        outFile
    )

    withContext(Dispatchers.Main) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, model.title)
            putExtra(
                Intent.EXTRA_TEXT,
                "${model.title} • ${model.durationLabel} • ${model.volumeLabel}"
            )
            clipData = ClipData.newUri(context.contentResolver, model.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserIntent = Intent.createChooser(sendIntent, "Share Workout Summary").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooserIntent)
    }
}.onFailure { throwable ->
    if (throwable is CancellationException) throw throwable
}

private fun centeredBaseline(centerY: Float, paint: Paint): Float {
    val fm = paint.fontMetrics
    return centerY - (fm.ascent + fm.descent) / 2f
}

private fun textLineHeight(paint: Paint): Float {
    val fm = paint.fontMetrics
    return fm.descent - fm.ascent
}
