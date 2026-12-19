package moe.shizuku.manager.toolbox.monet

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.toDynamicScheme
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.scheme.DynamicScheme
import moe.shizuku.manager.R

/** The WebUI's shades: `system_*_100` to `_700` sit at these tones. */
private val PreviewTones = listOf(90, 70, 50, 30)

private const val STYLE_COLUMNS = 3

/** The sample container's text, the WebUI's "Toggle" without words to translate. */
private const val SAMPLE_TEXT = "Aa"

private val StripHeight = 10.dp

private val StripShape = RoundedCornerShape(4.dp)

/** The scheme behind each platform style, as the WebUI's Material Color Utilities have it; Spritz is Neutral. */
internal fun ThemeStyle.paletteStyle(): PaletteStyle =
    when (this) {
        TONAL_SPOT -> PaletteStyle.TonalSpot
        VIBRANT -> PaletteStyle.Vibrant
        EXPRESSIVE -> PaletteStyle.Expressive
        SPRITZ -> PaletteStyle.Neutral
        RAINBOW -> PaletteStyle.Rainbow
        FRUIT_SALAD -> PaletteStyle.FruitSalad
        CONTENT -> PaletteStyle.Content
        MONOCHROMATIC -> PaletteStyle.Monochrome
        FIDELITY -> PaletteStyle.Fidelity
    }

@StringRes
internal fun ThemeStyle.labelRes(): Int =
    when (this) {
        TONAL_SPOT -> R.string.settings_palette_tonal_spot
        VIBRANT -> R.string.settings_palette_vibrant
        EXPRESSIVE -> R.string.settings_palette_expressive
        SPRITZ -> R.string.monet_style_spritz
        RAINBOW -> R.string.monet_style_rainbow
        FRUIT_SALAD -> R.string.monet_style_fruit_salad
        CONTENT -> R.string.monet_style_content
        MONOCHROMATIC -> R.string.settings_palette_monochrome
        FIDELITY -> R.string.monet_style_fidelity
    }

/** Every style from [seed], three to a row, in the page's own light or dark. */
@Composable
internal fun StyleGrid(seed: SeedColor, selected: ThemeStyle, dark: Boolean, onSelect: (ThemeStyle) -> Unit) {
    val schemes =
        remember(seed, dark) {
            ThemeStyle.entries.associateWith {
                Color(seed.argb)
                    .toDynamicScheme(
                        isDark = dark,
                        style = it.paletteStyle(),
                        specVersion = ColorSpec.SpecVersion.SPEC_2021,
                    )
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeStyle.entries.chunked(STYLE_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { style ->
                    StyleCard(
                        style = style,
                        scheme = schemes.getValue(style),
                        selected = style == selected,
                        onClick = { onSelect(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleCard(
    style: ThemeStyle,
    scheme: DynamicScheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        selected = selected,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color(scheme.surfaceContainer),
        contentColor = Color(scheme.onSurface),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(style.labelRes()),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            listOf(
                    scheme.primaryPalette,
                    scheme.secondaryPalette,
                    scheme.tertiaryPalette,
                    scheme.neutralPalette,
                    scheme.neutralVariantPalette,
                )
                .forEach { PaletteStrip(it) }
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(Color(scheme.primaryContainer))
                        .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = SAMPLE_TEXT,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(scheme.onPrimaryContainer),
                )
            }
        }
    }
}

@Composable
private fun PaletteStrip(palette: TonalPalette) {
    Row(modifier = Modifier.fillMaxWidth().height(StripHeight).clip(StripShape)) {
        PreviewTones.forEach { tone ->
            Box(modifier = Modifier.weight(1f).fillMaxHeight().background(Color(palette.tone(tone))))
        }
    }
}
