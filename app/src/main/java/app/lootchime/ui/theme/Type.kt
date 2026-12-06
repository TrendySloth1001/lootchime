@file:OptIn(ExperimentalTextApi::class)

package app.lootchime.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.lootchime.R

/** Plus Jakarta Sans (variable font, SIL Open Font License). */
private fun jakarta(weight: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val PlusJakartaSans = FontFamily(
    jakarta(400),
    jakarta(500),
    jakarta(600),
    jakarta(700),
    jakarta(800),
)

/** Sora (variable font, SIL Open Font License): geometric and a little techy, for headings and labels. */
private fun sora(weight: Int) = Font(
    R.font.sora,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Sora = FontFamily(
    sora(400),
    sora(500),
    sora(600),
    sora(700),
    sora(800),
)

private val base = Typography()

private fun TextStyle.sora(weight: FontWeight, letterSpacing: Float? = null) = copy(
    fontFamily = Sora,
    fontWeight = weight,
    letterSpacing = letterSpacing?.sp ?: this.letterSpacing,
)

private fun TextStyle.jakarta(weight: FontWeight, letterSpacing: Float? = null) = copy(
    fontFamily = PlusJakartaSans,
    fontWeight = weight,
    letterSpacing = letterSpacing?.sp ?: this.letterSpacing,
)

/**
 * Material 3 type scale: Sora for headings, titles and labels (bold, slightly tight), Plus Jakarta
 * Sans for calm, readable body text.
 */
val LootChimeTypography = Typography(
    displayLarge = base.displayLarge.sora(FontWeight.ExtraBold, -1f),
    displayMedium = base.displayMedium.sora(FontWeight.ExtraBold, -0.75f),
    displaySmall = base.displaySmall.sora(FontWeight.Bold, -0.5f),
    headlineLarge = base.headlineLarge.sora(FontWeight.ExtraBold, -0.75f),
    headlineMedium = base.headlineMedium.sora(FontWeight.Bold, -0.5f),
    headlineSmall = base.headlineSmall.sora(FontWeight.Bold, -0.4f),
    titleLarge = base.titleLarge.sora(FontWeight.Bold, -0.3f),
    titleMedium = base.titleMedium.sora(FontWeight.SemiBold, -0.1f),
    titleSmall = base.titleSmall.sora(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.jakarta(FontWeight.Normal),
    bodyMedium = base.bodyMedium.jakarta(FontWeight.Normal),
    bodySmall = base.bodySmall.jakarta(FontWeight.Medium),
    labelLarge = base.labelLarge.sora(FontWeight.SemiBold),
    labelMedium = base.labelMedium.sora(FontWeight.SemiBold),
    labelSmall = base.labelSmall.sora(FontWeight.SemiBold),
)
