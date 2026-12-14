package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.ui.charts.categoryColor
import com.rajpachori.expensemanager.ui.theme.Sizes
import com.rajpachori.expensemanager.ui.theme.WarningOrange
import com.rajpachori.expensemanager.ui.theme.WarningOrangeBg
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The category marker promised by TXN-06: a consistent glyph per category, drawn
 * rather than bundled from an icon pack. The badge is also the avatar in the list,
 * because a category is more useful at a glance than a merchant initial.
 *
 * Each category carries its own colour (D99), the same one the donut and the tree use,
 * so a glyph is recognisable wherever it appears: the glyph in the category's colour on
 * a 12% tint of the same hue. `TXN-06` forbids relying on colour alone, which is why the
 * shapes stay distinct and a custom category still gets its own fallback glyph.
 */
@Composable
fun CategoryBadge(
    category: Category,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.iconBadge,
    background: Color? = null,
    contentDescription: String? = category.name
) {
    val glyphColor = categoryColor(category)
    val fill = if (category.id == Categories.Uncategorized.id) {
        WarningOrangeBg
    } else {
        background ?: glyphColor.copy(alpha = 0.12f)
    }
    val base = modifier
        .size(size)
        .clip(CircleShape)
        .background(fill)
    Box(
        modifier = if (contentDescription == null) {
            base
        } else {
            base.semantics { this.contentDescription = contentDescription }
        },
        contentAlignment = Alignment.Center
    ) {
        if (category.id == Categories.Uncategorized.id) {
            // Orange ring instead of the normal glyph, so Needs Review rows read at a glance.
            Canvas(Modifier.size(size * 0.5f)) {
                val scale = this.size.minDimension
                drawCircle(
                    color = WarningOrange,
                    radius = scale * 0.30f,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = WarningOrange,
                    radius = scale * 0.075f
                )
            }
        } else {
            CategoryGlyph(
                categoryId = category.id,
                color = glyphColor,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
private fun CategoryGlyph(categoryId: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(
            width = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        when (categoryId) {
            "cat_health" -> healthGlyph(stroke, color)
            "cat_groceries" -> groceriesGlyph(stroke, color)
            "cat_dining" -> diningGlyph(stroke, color)
            "cat_transport" -> transportGlyph(stroke, color)
            "cat_shopping" -> shoppingGlyph(stroke, color)
            "cat_bills" -> billsGlyph(color)
            "cat_rent" -> rentGlyph(stroke, color)
            "cat_entertainment" -> entertainmentGlyph(color)
            "cat_learning" -> learningGlyph(stroke, color)
            "cat_travel" -> travelGlyph(stroke, color)
            "cat_transfers" -> transfersGlyph(stroke, color)
            "cat_gifts" -> giftsGlyph(stroke, color)
            "cat_others" -> othersGlyph(stroke, color)
            "cat_maintenance" -> maintenanceGlyph(stroke, color)
            "cat_kids" -> kidsGlyph(stroke, color)
            "cat_investment" -> investmentGlyph(stroke, color)
            "cat_household" -> householdGlyph(stroke, color)
            "cat_income" -> incomeGlyph(stroke, color)
            "cat_charity" -> charityGlyph(stroke, color)
            "cat_personal_care" -> personalCareGlyph(stroke, color)
            "cat_wages" -> wagesGlyph(stroke, color)
            "cat_withdrawals" -> withdrawalsGlyph(stroke, color)
            "cat_insurance" -> insuranceGlyph(stroke, color)
            "cat_vehicle" -> vehicleGlyph(stroke, color)
            "cat_refund" -> refundGlyph(stroke, color)
            "cat_business" -> businessGlyph(stroke, color)
            "cat_loan" -> loanGlyph(stroke, color)
            "cat_interior" -> interiorGlyph(stroke, color)
            else -> fallbackGlyph(stroke, color)
        }
    }
}

private fun DrawScope.healthGlyph(stroke: Stroke, color: Color) {
    val heart = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.86f)
        cubicTo(
            size.width * 0.10f,
            size.height * 0.60f,
            size.width * 0.10f,
            size.height * 0.22f,
            size.width * 0.32f,
            size.height * 0.24f
        )
        cubicTo(
            size.width * 0.42f,
            size.height * 0.25f,
            size.width * 0.48f,
            size.height * 0.32f,
            size.width * 0.5f,
            size.height * 0.38f
        )
        cubicTo(
            size.width * 0.52f,
            size.height * 0.32f,
            size.width * 0.58f,
            size.height * 0.25f,
            size.width * 0.68f,
            size.height * 0.24f
        )
        cubicTo(
            size.width * 0.90f,
            size.height * 0.22f,
            size.width * 0.90f,
            size.height * 0.60f,
            size.width * 0.5f,
            size.height * 0.86f
        )
        close()
    }
    drawPath(heart, color = color)

    val pulse = Path().apply {
        moveTo(size.width * 0.20f, size.height * 0.50f)
        lineTo(size.width * 0.38f, size.height * 0.50f)
        lineTo(size.width * 0.45f, size.height * 0.38f)
        lineTo(size.width * 0.55f, size.height * 0.62f)
        lineTo(size.width * 0.62f, size.height * 0.50f)
        lineTo(size.width * 0.80f, size.height * 0.50f)
    }
    drawPath(
        pulse,
        color = Color.White,
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(heart, color = color, style = stroke)
}

private fun DrawScope.groceriesGlyph(stroke: Stroke, color: Color) {
    val basket = Path().apply {
        moveTo(size.width * 0.14f, size.height * 0.42f)
        lineTo(size.width * 0.86f, size.height * 0.42f)
        lineTo(size.width * 0.74f, size.height * 0.86f)
        lineTo(size.width * 0.26f, size.height * 0.86f)
        close()
    }
    drawPath(basket, color = color, style = stroke)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(size.width * 0.30f, size.height * 0.18f),
        size = Size(size.width * 0.40f, size.height * 0.34f),
        style = stroke
    )
}

private fun DrawScope.diningGlyph(stroke: Stroke, color: Color) {
    // Fork.
    drawLine(
        color = color,
        start = Offset(size.width * 0.30f, size.height * 0.30f),
        end = Offset(size.width * 0.30f, size.height * 0.88f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    listOf(0.20f, 0.30f, 0.40f).forEach { x ->
        drawLine(
            color = color,
            start = Offset(size.width * x, size.height * 0.12f),
            end = Offset(size.width * x, size.height * 0.34f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
    // Spoon.
    drawOval(
        color = color,
        topLeft = Offset(size.width * 0.58f, size.height * 0.12f),
        size = Size(size.width * 0.22f, size.height * 0.30f),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.69f, size.height * 0.42f),
        end = Offset(size.width * 0.69f, size.height * 0.88f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.transportGlyph(stroke: Stroke, color: Color) {
    val body = Path().apply {
        moveTo(size.width * 0.10f, size.height * 0.72f)
        lineTo(size.width * 0.10f, size.height * 0.56f)
        lineTo(size.width * 0.18f, size.height * 0.42f)
        lineTo(size.width * 0.34f, size.height * 0.42f)
        lineTo(size.width * 0.44f, size.height * 0.28f)
        lineTo(size.width * 0.60f, size.height * 0.28f)
        lineTo(size.width * 0.70f, size.height * 0.42f)
        lineTo(size.width * 0.86f, size.height * 0.42f)
        lineTo(size.width * 0.92f, size.height * 0.56f)
        lineTo(size.width * 0.92f, size.height * 0.72f)
        close()
    }
    drawPath(body, color = color, style = stroke)
    listOf(0.30f, 0.72f).forEach { x ->
        drawCircle(
            color = color,
            radius = size.width * 0.075f,
            center = Offset(size.width * x, size.height * 0.76f),
            style = stroke
        )
    }
}

private fun DrawScope.shoppingGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.20f, size.height * 0.36f),
        size = Size(size.width * 0.60f, size.height * 0.52f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(size.width * 0.34f, size.height * 0.14f),
        size = Size(size.width * 0.32f, size.height * 0.38f),
        style = stroke
    )
}

private fun DrawScope.billsGlyph(color: Color) {
    val bolt = Path().apply {
        moveTo(size.width * 0.56f, size.height * 0.08f)
        lineTo(size.width * 0.26f, size.height * 0.54f)
        lineTo(size.width * 0.46f, size.height * 0.54f)
        lineTo(size.width * 0.42f, size.height * 0.92f)
        lineTo(size.width * 0.74f, size.height * 0.44f)
        lineTo(size.width * 0.54f, size.height * 0.44f)
        close()
    }
    drawPath(bolt, color = color)
}

private fun DrawScope.rentGlyph(stroke: Stroke, color: Color) {
    drawLine(
        color = color,
        start = Offset(size.width * 0.10f, size.height * 0.48f),
        end = Offset(size.width * 0.50f, size.height * 0.12f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.12f),
        end = Offset(size.width * 0.90f, size.height * 0.48f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    val wall = Path().apply {
        moveTo(size.width * 0.20f, size.height * 0.46f)
        lineTo(size.width * 0.20f, size.height * 0.88f)
        lineTo(size.width * 0.80f, size.height * 0.88f)
        lineTo(size.width * 0.80f, size.height * 0.46f)
    }
    drawPath(wall, color = color, style = stroke)
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.42f, size.height * 0.62f),
        size = Size(size.width * 0.16f, size.height * 0.26f),
        cornerRadius = CornerRadius(1.dp.toPx()),
        style = stroke
    )
}

private fun DrawScope.entertainmentGlyph(color: Color) {
    val play = Path().apply {
        moveTo(size.width * 0.38f, size.height * 0.22f)
        lineTo(size.width * 0.76f, size.height * 0.50f)
        lineTo(size.width * 0.38f, size.height * 0.78f)
        close()
    }
    drawPath(play, color = color)
}

private fun DrawScope.learningGlyph(stroke: Stroke, color: Color) {
    val left = Path().apply {
        moveTo(size.width * 0.10f, size.height * 0.26f)
        lineTo(size.width * 0.46f, size.height * 0.34f)
        lineTo(size.width * 0.46f, size.height * 0.84f)
        lineTo(size.width * 0.10f, size.height * 0.74f)
        close()
    }
    val right = Path().apply {
        moveTo(size.width * 0.90f, size.height * 0.26f)
        lineTo(size.width * 0.54f, size.height * 0.34f)
        lineTo(size.width * 0.54f, size.height * 0.84f)
        lineTo(size.width * 0.90f, size.height * 0.74f)
        close()
    }
    drawPath(left, color = color, style = stroke)
    drawPath(right, color = color, style = stroke)
}

private fun DrawScope.travelGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.12f, size.height * 0.34f),
        size = Size(size.width * 0.76f, size.height * 0.50f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    val handle = Path().apply {
        moveTo(size.width * 0.36f, size.height * 0.34f)
        lineTo(size.width * 0.36f, size.height * 0.22f)
        lineTo(size.width * 0.64f, size.height * 0.22f)
        lineTo(size.width * 0.64f, size.height * 0.34f)
    }
    drawPath(handle, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.50f),
        end = Offset(size.width * 0.50f, size.height * 0.68f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.transfersGlyph(stroke: Stroke, color: Color) {
    drawLine(
        color = color,
        start = Offset(size.width * 0.16f, size.height * 0.36f),
        end = Offset(size.width * 0.84f, size.height * 0.36f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.68f, size.height * 0.24f),
        end = Offset(size.width * 0.84f, size.height * 0.36f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.68f, size.height * 0.48f),
        end = Offset(size.width * 0.84f, size.height * 0.36f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.84f, size.height * 0.64f),
        end = Offset(size.width * 0.16f, size.height * 0.64f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.32f, size.height * 0.52f),
        end = Offset(size.width * 0.16f, size.height * 0.64f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.32f, size.height * 0.76f),
        end = Offset(size.width * 0.16f, size.height * 0.64f),
        strokeWidth = stroke.width * 1.2f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.giftsGlyph(stroke: Stroke, color: Color) {
    val box = Path().apply {
        moveTo(size.width * 0.14f, size.height * 0.42f)
        lineTo(size.width * 0.86f, size.height * 0.42f)
        lineTo(size.width * 0.86f, size.height * 0.86f)
        lineTo(size.width * 0.14f, size.height * 0.86f)
        close()
    }
    drawPath(box, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.42f),
        end = Offset(size.width * 0.50f, size.height * 0.86f),
        strokeWidth = stroke.width
    )
    drawCircle(
        color = color,
        radius = size.width * 0.09f,
        center = Offset(size.width * 0.41f, size.height * 0.32f),
        style = stroke
    )
    drawCircle(
        color = color,
        radius = size.width * 0.09f,
        center = Offset(size.width * 0.59f, size.height * 0.32f),
        style = stroke
    )
}

private fun DrawScope.othersGlyph(stroke: Stroke, color: Color) {
    val tag = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.12f)
        lineTo(size.width * 0.50f, size.height * 0.12f)
        lineTo(size.width * 0.88f, size.height * 0.50f)
        lineTo(size.width * 0.50f, size.height * 0.88f)
        lineTo(size.width * 0.12f, size.height * 0.50f)
        close()
    }
    drawPath(tag, color = color, style = stroke)
    drawCircle(
        color = color,
        radius = size.width * 0.055f,
        center = Offset(size.width * 0.30f, size.height * 0.30f)
    )
}

private fun DrawScope.maintenanceGlyph(stroke: Stroke, color: Color) {
    drawCircle(
        color = color,
        radius = size.width * 0.22f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = stroke
    )
    drawCircle(
        color = color,
        radius = size.width * 0.08f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = stroke
    )
    repeat(8) { index ->
        val angle = index * PI.toFloat() / 4f
        val inner = size.width * 0.24f
        val outer = size.width * 0.34f
        drawLine(
            color = color,
            start = Offset(
                size.width * 0.5f + cos(angle) * inner,
                size.height * 0.5f + sin(angle) * inner
            ),
            end = Offset(
                size.width * 0.5f + cos(angle) * outer,
                size.height * 0.5f + sin(angle) * outer
            ),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.kidsGlyph(stroke: Stroke, color: Color) {
    drawCircle(
        color = color,
        radius = size.width * 0.26f,
        center = Offset(size.width * 0.5f, size.height * 0.36f),
        style = stroke
    )
    val knot = Path().apply {
        moveTo(size.width * 0.45f, size.height * 0.60f)
        lineTo(size.width * 0.55f, size.height * 0.60f)
        lineTo(size.width * 0.50f, size.height * 0.68f)
        close()
    }
    drawPath(knot, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.68f),
        end = Offset(size.width * 0.50f, size.height * 0.90f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.investmentGlyph(stroke: Stroke, color: Color) {
    drawLine(
        color = color,
        start = Offset(size.width * 0.14f, size.height * 0.12f),
        end = Offset(size.width * 0.14f, size.height * 0.86f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.14f, size.height * 0.86f),
        end = Offset(size.width * 0.88f, size.height * 0.86f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    val trend = Path().apply {
        moveTo(size.width * 0.26f, size.height * 0.68f)
        lineTo(size.width * 0.44f, size.height * 0.50f)
        lineTo(size.width * 0.58f, size.height * 0.60f)
        lineTo(size.width * 0.80f, size.height * 0.34f)
    }
    drawPath(trend, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.80f, size.height * 0.34f),
        end = Offset(size.width * 0.66f, size.height * 0.34f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.80f, size.height * 0.34f),
        end = Offset(size.width * 0.80f, size.height * 0.48f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.householdGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.16f, size.height * 0.30f),
        size = Size(size.width * 0.68f, size.height * 0.28f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.10f, size.height * 0.52f),
        size = Size(size.width * 0.80f, size.height * 0.24f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.12f, size.height * 0.76f),
        end = Offset(size.width * 0.12f, size.height * 0.86f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.88f, size.height * 0.76f),
        end = Offset(size.width * 0.88f, size.height * 0.86f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.incomeGlyph(stroke: Stroke, color: Color) {
    val tray = Path().apply {
        moveTo(size.width * 0.14f, size.height * 0.58f)
        lineTo(size.width * 0.14f, size.height * 0.86f)
        lineTo(size.width * 0.86f, size.height * 0.86f)
        lineTo(size.width * 0.86f, size.height * 0.58f)
    }
    drawPath(tray, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.12f),
        end = Offset(size.width * 0.50f, size.height * 0.62f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.38f, size.height * 0.50f),
        end = Offset(size.width * 0.50f, size.height * 0.62f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.62f, size.height * 0.50f),
        end = Offset(size.width * 0.50f, size.height * 0.62f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.charityGlyph(stroke: Stroke, color: Color) {
    val heart = Path().apply {
        moveTo(size.width * 0.50f, size.height * 0.52f)
        cubicTo(
            size.width * 0.18f,
            size.height * 0.36f,
            size.width * 0.18f,
            size.height * 0.16f,
            size.width * 0.34f,
            size.height * 0.17f
        )
        cubicTo(
            size.width * 0.42f,
            size.height * 0.18f,
            size.width * 0.47f,
            size.height * 0.23f,
            size.width * 0.50f,
            size.height * 0.28f
        )
        cubicTo(
            size.width * 0.53f,
            size.height * 0.23f,
            size.width * 0.58f,
            size.height * 0.18f,
            size.width * 0.66f,
            size.height * 0.17f
        )
        cubicTo(
            size.width * 0.82f,
            size.height * 0.16f,
            size.width * 0.82f,
            size.height * 0.36f,
            size.width * 0.50f,
            size.height * 0.52f
        )
        close()
    }
    drawPath(heart, color = color, style = stroke)
    drawArc(
        color = color,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(size.width * 0.16f, size.height * 0.58f),
        size = Size(size.width * 0.68f, size.height * 0.30f),
        style = stroke
    )
}

private fun DrawScope.personalCareGlyph(stroke: Stroke, color: Color) {
    val drop = Path().apply {
        moveTo(size.width * 0.50f, size.height * 0.10f)
        cubicTo(
            size.width * 0.68f,
            size.height * 0.34f,
            size.width * 0.80f,
            size.height * 0.48f,
            size.width * 0.80f,
            size.height * 0.62f
        )
        cubicTo(
            size.width * 0.80f,
            size.height * 0.80f,
            size.width * 0.66f,
            size.height * 0.90f,
            size.width * 0.50f,
            size.height * 0.90f
        )
        cubicTo(
            size.width * 0.34f,
            size.height * 0.90f,
            size.width * 0.20f,
            size.height * 0.80f,
            size.width * 0.20f,
            size.height * 0.62f
        )
        cubicTo(
            size.width * 0.20f,
            size.height * 0.48f,
            size.width * 0.32f,
            size.height * 0.34f,
            size.width * 0.50f,
            size.height * 0.10f
        )
        close()
    }
    drawPath(drop, color = color, style = stroke)
}

private fun DrawScope.wagesGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.08f, size.height * 0.28f),
        size = Size(size.width * 0.84f, size.height * 0.44f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    drawCircle(
        color = color,
        radius = size.width * 0.13f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.44f, size.height * 0.44f),
        end = Offset(size.width * 0.56f, size.height * 0.44f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.44f, size.height * 0.50f),
        end = Offset(size.width * 0.54f, size.height * 0.50f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.47f, size.height * 0.38f),
        end = Offset(size.width * 0.47f, size.height * 0.56f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.47f, size.height * 0.50f),
        end = Offset(size.width * 0.56f, size.height * 0.60f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.withdrawalsGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.08f, size.height * 0.20f),
        size = Size(size.width * 0.56f, size.height * 0.36f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.08f, size.height * 0.30f),
        end = Offset(size.width * 0.64f, size.height * 0.30f),
        strokeWidth = stroke.width
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.78f, size.height * 0.18f),
        end = Offset(size.width * 0.78f, size.height * 0.72f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.68f, size.height * 0.62f),
        end = Offset(size.width * 0.78f, size.height * 0.72f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.88f, size.height * 0.62f),
        end = Offset(size.width * 0.78f, size.height * 0.72f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.insuranceGlyph(stroke: Stroke, color: Color) {
    val shield = Path().apply {
        moveTo(size.width * 0.50f, size.height * 0.10f)
        lineTo(size.width * 0.84f, size.height * 0.24f)
        lineTo(size.width * 0.84f, size.height * 0.52f)
        cubicTo(
            size.width * 0.84f,
            size.height * 0.72f,
            size.width * 0.68f,
            size.height * 0.84f,
            size.width * 0.50f,
            size.height * 0.90f
        )
        cubicTo(
            size.width * 0.32f,
            size.height * 0.84f,
            size.width * 0.16f,
            size.height * 0.72f,
            size.width * 0.16f,
            size.height * 0.52f
        )
        lineTo(size.width * 0.16f, size.height * 0.24f)
        close()
    }
    drawPath(shield, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.36f, size.height * 0.50f),
        end = Offset(size.width * 0.46f, size.height * 0.60f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.46f, size.height * 0.60f),
        end = Offset(size.width * 0.66f, size.height * 0.38f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.vehicleGlyph(stroke: Stroke, color: Color) {
    drawCircle(
        color = color,
        radius = size.width * 0.12f,
        center = Offset(size.width * 0.24f, size.height * 0.72f),
        style = stroke
    )
    drawCircle(
        color = color,
        radius = size.width * 0.12f,
        center = Offset(size.width * 0.76f, size.height * 0.72f),
        style = stroke
    )
    val body = Path().apply {
        moveTo(size.width * 0.24f, size.height * 0.72f)
        lineTo(size.width * 0.40f, size.height * 0.50f)
        lineTo(size.width * 0.62f, size.height * 0.50f)
        lineTo(size.width * 0.76f, size.height * 0.72f)
    }
    drawPath(body, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.62f, size.height * 0.50f),
        end = Offset(size.width * 0.68f, size.height * 0.30f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.62f, size.height * 0.30f),
        end = Offset(size.width * 0.80f, size.height * 0.30f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.refundGlyph(stroke: Stroke, color: Color) {
    val tail = Path().apply {
        moveTo(size.width * 0.74f, size.height * 0.30f)
        cubicTo(
            size.width * 0.74f,
            size.height * 0.60f,
            size.width * 0.50f,
            size.height * 0.74f,
            size.width * 0.28f,
            size.height * 0.70f
        )
    }
    drawPath(tail, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.28f, size.height * 0.70f),
        end = Offset(size.width * 0.40f, size.height * 0.60f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.28f, size.height * 0.70f),
        end = Offset(size.width * 0.36f, size.height * 0.82f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.businessGlyph(stroke: Stroke, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * 0.12f, size.height * 0.34f),
        size = Size(size.width * 0.76f, size.height * 0.48f),
        cornerRadius = CornerRadius(2.dp.toPx()),
        style = stroke
    )
    val handle = Path().apply {
        moveTo(size.width * 0.34f, size.height * 0.34f)
        lineTo(size.width * 0.34f, size.height * 0.24f)
        lineTo(size.width * 0.66f, size.height * 0.24f)
        lineTo(size.width * 0.66f, size.height * 0.34f)
    }
    drawPath(handle, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.12f, size.height * 0.52f),
        end = Offset(size.width * 0.88f, size.height * 0.52f),
        strokeWidth = stroke.width
    )
}

private fun DrawScope.loanGlyph(stroke: Stroke, color: Color) {
    drawCircle(
        color = color,
        radius = size.width * 0.16f,
        center = Offset(size.width * 0.50f, size.height * 0.32f),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.44f, size.height * 0.32f),
        end = Offset(size.width * 0.56f, size.height * 0.32f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
    drawArc(
        color = color,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(size.width * 0.16f, size.height * 0.54f),
        size = Size(size.width * 0.68f, size.height * 0.30f),
        style = stroke
    )
}

private fun DrawScope.interiorGlyph(stroke: Stroke, color: Color) {
    val shade = Path().apply {
        moveTo(size.width * 0.32f, size.height * 0.16f)
        lineTo(size.width * 0.68f, size.height * 0.16f)
        lineTo(size.width * 0.82f, size.height * 0.46f)
        lineTo(size.width * 0.18f, size.height * 0.46f)
        close()
    }
    drawPath(shade, color = color, style = stroke)
    drawLine(
        color = color,
        start = Offset(size.width * 0.50f, size.height * 0.46f),
        end = Offset(size.width * 0.50f, size.height * 0.82f),
        strokeWidth = stroke.width
    )
    drawLine(
        color = color,
        start = Offset(size.width * 0.30f, size.height * 0.86f),
        end = Offset(size.width * 0.70f, size.height * 0.86f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.fallbackGlyph(stroke: Stroke, color: Color) {
    drawCircle(
        color = color,
        radius = size.width * 0.34f,
        style = stroke
    )
    drawCircle(
        color = color,
        radius = size.width * 0.07f
    )
}
