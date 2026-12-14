package com.rajpachori.expensemanager.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * A calmer, higher-contrast palette for the refreshed UI: deep indigo-blue for the
 * brand, cool neutral surfaces and a small set of chart accents. Fixed rather than
 * Material You so the app keeps one identity (D12).
 */
val BrandBlue = Color(0xFF2563EB)
val BrandBlueDark = Color(0xFF1E40AF)
val BrandBlueDeep = Color(0xFF172554)
val BrandBlueMid = Color(0xFF1D4ED8)

// Approved lighter header/control family (2026-11-27): sits clearly between the
// #DBEAFE canvas and the old navy header.
val HeaderStart = Color(0xFF60A5FA)
val HeaderEnd = Color(0xFF3B82F6)
val HeaderControl = Color(0xFF3B82F6)

/**
 * D100: controls are blue again - every button, text button, switch, spinner and the
 * All Transactions ring. `HeaderControl` still keeps the selected tree row and the
 * selected period chip, so blue keeps its second job.
 *
 * `#1D4ED8` rather than the two blues these controls carried before v0.17.15, because
 * they disagreed: text buttons used `BrandBlue` `#2563EB` (5.17:1 with white, already
 * AA) while filled buttons and the header chip used `HeaderControl` `#3B82F6` (3.68:1,
 * under AA). The 3.68:1 that D99 quoted as its reason was that second group, not
 * `BrandBlue`. One control blue at 6.70:1 covers both, so the buttons look like the
 * original blue without inheriting the contrast bug the green was papering over. It is
 * deliberately not `IncomeGreen`, which already means a credit in a row's amount.
 */
val ControlBlue = Color(0xFF1D4ED8)

val RowSelected = Color(0xFFDBEAFE)
val RowSelectedAlt = Color(0xFFEAF2FF)
val ChipBlue = Color(0xFFE8F0FE)

val CanvasBg = Color(0xFFDBEAFE)
val SurfaceCard = Color(0xFFFFFFFF)
val SurfaceMuted = Color(0xFFE1E7F0)

val OutlineGrey = Color(0xFFCBD5E1)
val Ink = Color(0xFF0B1220)
val InkMuted = Color(0xFF5B6B7F)

val AccentGold = Color(0xFFF59E0B)
val ErrorRed = Color(0xFFB42318)
val IncomeGreen = Color(0xFF059669)

// Needs-review / uncategorised rows need to stand out without looking like an error.
val WarningOrange = Color(0xFFC2410C)
val WarningOrangeBg = Color(0xFFFFF3E6)

// All Transactions: the ring around the total and the row separators.
val RingTrack = Color(0xFFD1DEF0)
val DividerGrey = Color(0xFFDCE4EE)

// Chart accents. One colour per built-in category; custom categories cycle through.
val ChartBlue = Color(0xFF2563EB)
val ChartTeal = Color(0xFF0D9488)
val ChartAmber = Color(0xFFF59E0B)
val ChartViolet = Color(0xFF7C3AED)
val ChartRose = Color(0xFFE11D48)
val ChartGreen = Color(0xFF16A34A)
val ChartIndigo = Color(0xFF4F46E5)
val ChartPink = Color(0xFFDB2777)
val ChartCyan = Color(0xFF0891B2)
val ChartOrange = Color(0xFFEA580C)
val ChartSlate = Color(0xFF64748B)

// Extended set so each of the 27 workbook categories keeps one stable colour (D54).
val ChartMint = Color(0xFF10B981)
val ChartSky = Color(0xFF0EA5E9)
val ChartNavy = Color(0xFF1E3A8A)
val ChartCoral = Color(0xFFF43F5E)
val ChartPlum = Color(0xFF9333EA)
val ChartOlive = Color(0xFF4D7C0F)
val ChartGold = Color(0xFFCA8A04)
val ChartSteel = Color(0xFF475569)
val ChartMagenta = Color(0xFFC026D3)
val ChartForest = Color(0xFF166534)
val ChartSand = Color(0xFFA16207)
val ChartBrick = Color(0xFFB91C1C)
val ChartAqua = Color(0xFF14B8A6)
val ChartPeriwinkle = Color(0xFF6366F1)
val ChartApricot = Color(0xFFFB923C)
val ChartLime = Color(0xFF65A30D)

// D99 needed a twenty-ninth colour: the 28-colour palette was already one short of the
// 28 categories plus Uncategorized, so Maintenance and Uncategorized shared a grey.
// Rust keeps the grey for "unknown" and gives repairs their own warm tone.
val ChartRust = Color(0xFF7C2D12)

// Dark equivalents: same hues, so the app does not look like a different product.
val DarkSurface = Color(0xFF0B1220)
val DarkSurfaceCard = Color(0xFF151F2E)
val DarkSurfaceMuted = Color(0xFF1E293B)
val DarkPrimary = Color(0xFF93B4FF)
val DarkOnSurface = Color(0xFFE8EEF7)
val DarkOnSurfaceMuted = Color(0xFFA9B6C7)
