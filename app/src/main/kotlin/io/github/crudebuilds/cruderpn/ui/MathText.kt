package io.github.crudebuilds.cruderpn.ui

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isFinite
import androidx.compose.ui.unit.times
import com.hrm.latex.renderer.Latex
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexFontFamilies
import com.hrm.latex.renderer.model.LatexTheme
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Value

/**
 * The library is published without the KaTeX fonts it is built for, and roots only fit together with them.
 * Reading them takes a while, so it is done once.
 */
private object KaTeX {
    private var loaded: LatexFontFamilies? = null

    fun fonts(c: Context) = loaded ?: run {
        fun bytes(id: Int) = c.resources.openRawResource(id).use { it.readBytes() }

        fun family(id: Int) = FontFamily(Font(id))
        val main = family(R.font.katex_main)
        LatexFontFamilies(
            main,
            family(R.font.katex_math),
            family(R.font.katex_ams),
            main,
            main,
            main,
            main,
            main,
            family(R.font.katex_size1),
            family(R.font.katex_size2),
            family(R.font.katex_size3),
            family(R.font.katex_size4),
            bytes(R.font.katex_main),
            bytes(R.font.katex_math),
            bytes(R.font.katex_ams),
            bytes(R.font.katex_size1),
            bytes(R.font.katex_size2),
            bytes(R.font.katex_size3),
            bytes(R.font.katex_size4),
        ).also { loaded = it }
    }
}

@Composable
private fun config(size: TextUnit, color: Color): LatexConfig {
    val fonts = KaTeX.fonts(LocalContext.current.applicationContext)
    return remember(size, color) { LatexConfig(fontSize = size, theme = LatexTheme.light(color, Color.Transparent), fontFamilies = fonts) }
}

/** Maths as it is written by hand. It shrinks to fit the width, down to [smallest] of its size, and then scrolls. */
@Composable
fun MathText(
    tex: String,
    spoken: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.CenterEnd,
    smallest: Float = .5f,
) {
    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription = spoken }, contentAlignment = align) {
        Fitted(tex, size, color, maxWidth, smallest)
    }
}

/** The same where the width is known. Menus ask what is in them for its size, and [MathText] can't tell before it has been given some. */
@Composable
fun MathText(tex: String, spoken: String, size: TextUnit, color: Color, width: Dp, smallest: Float) =
    Box(Modifier.width(width).clearAndSetSemantics { contentDescription = spoken }, Alignment.CenterStart) {
        Fitted(tex, size, color, width, smallest)
    }

/** How numbers are rounded for the screen and for paper. */
val LocalPrint = staticCompositionLocalOf { Print() }

@Composable
fun ValueText(
    value: Value,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.CenterEnd,
    smallest: Float = .5f,
) = LocalPrint.current.run { MathText(tex(value), show(value), size, color, modifier, align, smallest) }

@Composable
fun ValueText(value: Value, size: TextUnit, color: Color, width: Dp, smallest: Float) =
    LocalPrint.current.run { MathText(tex(value), show(value), size, color, width, smallest) }

@Composable
private fun Fitted(tex: String, size: TextUnit, color: Color, maxWidth: Dp, smallest: Float) {
    val full = config(size, color)
    val measurer = rememberLatexMeasurer(full)
    val width = remember(tex, full) { measurer.measure(tex, full)?.widthPx ?: 0f }
    val room = with(LocalDensity.current) { if (maxWidth.isFinite) maxWidth.toPx() else Float.MAX_VALUE }
    val scale = (room / width).coerceIn(smallest, 1f)
    val fitted = config(scale * size, color)
    val fits = width * scale <= room + 1
    if (fits) {
        Latex(tex, config = fitted)
    } else {
        Box(Modifier.horizontalScroll(rememberScrollState())) { Latex(tex, config = fitted) }
    }
}
