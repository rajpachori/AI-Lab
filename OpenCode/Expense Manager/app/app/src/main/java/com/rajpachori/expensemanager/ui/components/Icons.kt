package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tree icons are drawn rather than pulled from an icon dependency: the mockups
 * use two very specific outlines, and this keeps the APK free of an icon pack.
 */
@Composable
fun FolderIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 18.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.06f, h * 0.82f)
            lineTo(w * 0.06f, h * 0.26f)
            lineTo(w * 0.42f, h * 0.26f)
            lineTo(w * 0.52f, h * 0.38f)
            lineTo(w * 0.94f, h * 0.38f)
            lineTo(w * 0.94f, h * 0.82f)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
fun CalendarIcon(    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 17.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.20f),
            size = Size(w * 0.72f, h * 0.66f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.14f, h * 0.42f),
            end = Offset(w * 0.86f, h * 0.42f),
            strokeWidth = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.32f, h * 0.10f),
            end = Offset(w * 0.32f, h * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.68f, h * 0.10f),
            end = Offset(w * 0.68f, h * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = tint,
            radius = w * 0.055f,
            center = Offset(w * 0.70f, h * 0.68f),
        )
    }
}

/** Notes header on Transaction Info (mockup 4). */
@Composable
fun NoteIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 18.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.12f),
            size = Size(w * 0.68f, h * 0.78f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        listOf(0.34f to 0.72f, 0.52f to 0.72f, 0.70f to 0.56f).forEach { (y, end) ->
            drawLine(
                color = tint,
                start = Offset(w * 0.30f, h * y),
                end = Offset(w * end, h * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** SMS header on Transaction Info (mockup 4). */
@Composable
fun MailIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 18.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.22f),
            size = Size(w * 0.80f, h * 0.56f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        val flap = Path().apply {
            moveTo(w * 0.13f, h * 0.26f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.87f, h * 0.26f)
        }
        drawPath(
            path = flap,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Used by the OTP field and the "Your information is secure" pill. */
@Composable
fun LockIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 18.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()

        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.30f, h * 0.18f),
            size = Size(w * 0.40f, h * 0.48f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.44f),
            size = Size(w * 0.68f, h * 0.44f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawCircle(color = tint, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.62f))
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.66f),
            end = Offset(w * 0.5f, h * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Top-bar back affordance; avoids pulling in material-icons-extended. */
@Composable
fun BackArrowIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFF111B2B),
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.86f, h * 0.5f),
            end = Offset(w * 0.14f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.20f),
            end = Offset(w * 0.14f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.80f),
            end = Offset(w * 0.14f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Hamburger on the tree toolbar (mockup 2). No drawer exists in v1. */
@Composable
fun MenuIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 2.dp.toPx()
        listOf(0.26f, 0.5f, 0.74f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(w * 0.10f, h * y),
                end = Offset(w * 0.90f, h * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Search entry point on the tree toolbar (TREE-09). */
@Composable
fun SearchIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 2.dp.toPx()
        val radius = w * 0.30f
        val center = Offset(w * 0.44f, h * 0.42f)
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
            end = Offset(w * 0.87f, h * 0.87f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Funnel outline on the tree toolbar (TREE-09). */
@Composable
fun FilterIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.18f)
            lineTo(w * 0.90f, h * 0.18f)
            lineTo(w * 0.58f, h * 0.52f)
            lineTo(w * 0.58f, h * 0.86f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.42f, h * 0.52f)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** Overflow affordance in the Transaction Info header (INFO-09). */
@Composable
fun MoreVertIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        listOf(0.24f, 0.5f, 0.76f).forEach { y ->
            drawCircle(
                color = tint,
                radius = w * 0.075f,
                center = Offset(w * 0.5f, h * y),
            )
        }
    }
}

/** Generic card mark for the institution row; no bank logos are bundled. */
@Composable
fun InstitutionCardIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 20.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.7.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.24f),
            size = Size(w * 0.80f, h * 0.54f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.10f, h * 0.40f),
            end = Offset(w * 0.90f, h * 0.40f),
            strokeWidth = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.62f),
            end = Offset(w * 0.52f, h * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Small triangle used by the period dropdown in mockup 3. */
@Composable
fun ChevronDownIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 14.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.34f)
            lineTo(w * 0.5f, h * 0.7f)
            lineTo(w * 0.86f, h * 0.34f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** Diagonal arrow inside the circular total (mockup 3). */
@Composable
fun ArrowUpRightIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 20.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.76f),
            end = Offset(w * 0.76f, h * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.24f),
            end = Offset(w * 0.76f, h * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.76f, h * 0.24f),
            end = Offset(w * 0.76f, h * 0.58f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Two overlapping cards — the left-most toolbar action in mockup 3. */
@Composable
fun StatementIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.34f, h * 0.14f),
            size = Size(w * 0.54f, h * 0.58f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.30f),
            size = Size(w * 0.54f, h * 0.58f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        listOf(0.48f, 0.62f, 0.76f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(w * 0.20f, h * y),
                end = Offset(w * 0.54f, h * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** List with a plus badge — the right-most toolbar action in mockup 3. */
@Composable
fun AddListIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 22.dp,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        listOf(0.24f, 0.48f, 0.72f).forEachIndexed { index, y ->
            drawLine(
                color = tint,
                start = Offset(w * 0.10f, h * y),
                end = Offset(w * if (index == 2) 0.44f else 0.62f, h * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        drawLine(
            color = tint,
            start = Offset(w * 0.74f, h * 0.52f),
            end = Offset(w * 0.74f, h * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.56f, h * 0.70f),
            end = Offset(w * 0.92f, h * 0.70f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
