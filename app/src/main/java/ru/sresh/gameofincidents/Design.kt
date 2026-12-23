package ru.sresh.gameofincidents

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal val Ink = Color(0xFF10232C)
internal val Mint = Color(0xFF66E3C3)
internal val Amber = Color(0xFFFFBD55)
internal val PanelShape = RoundedCornerShape(20.dp)
internal val ControlShape = RoundedCornerShape(14.dp)

@Composable
internal fun IncidentTheme(dark: Boolean, amoled: Boolean = false, content: @Composable () -> Unit) {
    val base = if (amoled) Color.Black else Color(0xFF0C151B)
    val colors = if (dark) darkColorScheme(
        primary = Mint, onPrimary = Color(0xFF00382D),
        primaryContainer = Color(0xFF123C38), onPrimaryContainer = Color(0xFFA8F6E2),
        secondary = Color(0xFFACC5DF), secondaryContainer = Color(0xFF253E50), onSecondaryContainer = Color(0xFFD8EAFF),
        tertiary = Amber, tertiaryContainer = Color(0xFF4E3718), onTertiaryContainer = Color(0xFFFFDEA6),
        surface = base, background = base, onBackground = Color(0xFFF0F6F8), onSurface = Color(0xFFF0F6F8), onSurfaceVariant = Color(0xFFACBEC6),
        outline = Color(0xFF7C939F), outlineVariant = Color(0xFF30414A),
        surfaceContainerLowest = base, surfaceContainerLow = Color(0xFF14212A),
        surfaceContainer = Color(0xFF192832), surfaceContainerHigh = Color(0xFF20333D),
        surfaceContainerHighest = Color(0xFF293C46)
    ) else lightColorScheme(
        primary = Color(0xFF006B5C), onPrimary = Color.White,
        primaryContainer = Color(0xFFD1F5E9), onPrimaryContainer = Color(0xFF005346),
        secondary = Color(0xFF345D8A), secondaryContainer = Color(0xFFE0EEFD), onSecondaryContainer = Color(0xFF18436D),
        tertiary = Color(0xFF915000), tertiaryContainer = Color(0xFFFFEDCF), onTertiaryContainer = Color(0xFF743F00),
        surface = Color(0xFFF5F7F9), background = Color(0xFFF5F7F9), onBackground = Ink, onSurface = Ink, onSurfaceVariant = Color(0xFF536470),
        outline = Color(0xFF788B94), outlineVariant = Color(0xFFDCE4E9),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFECF1F4), surfaceContainerHigh = Color(0xFFE6EDF1),
        surfaceContainerHighest = Color(0xFFDEE7EC)
    )
    val type = Typography()
    MaterialTheme(colorScheme = colors, shapes = Shapes(small = RoundedCornerShape(10.dp), medium = ControlShape, large = PanelShape),
        typography = type.copy(
            headlineMedium = type.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
            headlineSmall = type.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
            titleLarge = type.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
            titleMedium = type.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            bodyMedium = type.bodyMedium.copy(letterSpacing = 0.sp),
            labelLarge = type.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
        ), content = content)
}

// Stroke icons use a common 24-unit grid. Text labels belong to the controls that use them.
internal enum class Mark(val data: String) {
    Back("M20 12H4 M11 5L4 12L11 19"),
    Forward("M4 12H20 M13 5L20 12L13 19"),
    Right("M9 5L16 12L9 19"),
    Down("M5 9L12 16L19 9"),
    Close("M6 6L18 18 M6 18L18 6"),
    Plus("M5 12H19 M12 5V19"),
    Check("M4 12L10 18L20 6"),
    More("M5 11.6V12.4 M12 11.6V12.4 M19 11.6V12.4"),
    Search("M17 10.5A6.5 6.5 0 1 1 4 10.5A6.5 6.5 0 1 1 17 10.5 M15.5 15.5L21 21"),
    Tune("M3 7H7 M11 7H21 M3 17H13 M17 17H21 M11 7A2 2 0 1 0 7 7A2 2 0 1 0 11 7 M17 17A2 2 0 1 0 13 17A2 2 0 1 0 17 17"),
    Catalog("M3 4H10V11H3Z M14 4H21V11H14Z M3 15H10V21H3Z M14 15H21V21H14Z"),
    History("M3 4V10H9 M3.5 10A9 9 0 1 1 4 16 M12 7V12L15.5 14"),
    Profile("M16 7A4 4 0 1 0 8 7A4 4 0 1 0 16 7 M4 21V19Q4 14 12 14Q20 14 20 19V21"),
    Terminal("M4 5L11 12L4 19 M12 19H21"),
    Cluster("M12 2L21 7V17L12 22L3 17V7Z M3 7L12 12L21 7 M12 12V22"),
    Server("M3 4H21V10H3Z M3 14H21V20H3Z M7 7H8 M7 17H8"),
    Bolt("M14 2L4 14H11L10 22L20 10H13Z"),
    Star("M12 2L15.1 8.5L22 9.5L17 14.5L18.2 21.3L12 18L5.8 21.3L7 14.5L2 9.5L8.9 8.5Z"),
    Clock("M21 12A9 9 0 1 0 3 12A9 9 0 1 0 21 12 M12 7V12L15 14"),
    Book("M12 6Q8 3 2 5V19Q8 17 12 20Q16 17 22 19V5Q16 3 12 6V20"),
    Share("M8 11L16 6 M8 13L16 18 M8 12A3 3 0 1 0 2 12A3 3 0 1 0 8 12 M22 5A3 3 0 1 0 16 5A3 3 0 1 0 22 5 M22 19A3 3 0 1 0 16 19A3 3 0 1 0 22 19"),
    Lock("M5 10H19V21H5Z M8 10V7A4 4 0 0 1 16 7V10 M12 14V17"),
    Eye("M2 12Q12 -3 22 12Q12 27 2 12Z M15 12A3 3 0 1 0 9 12A3 3 0 1 0 15 12"),
    Hidden("M3 3L21 21 M8 6Q16 3 22 12L19 16 M5 8L2 12Q8 21 16 18"),
    Refresh("M20 4V10H14 M20 10A8.3 8.3 0 1 0 20 15"),
    Shuffle("M3 6H5Q8 6 10 10 M14 15Q16 18 18 18H21 M18 15L21 18L18 21 M3 18H5C11 18 12 6 18 6H21 M18 3L21 6L18 9"),
    Keyboard("M2 5H22V19H2Z M6 9H6.1 M10 9H10.1 M14 9H14.1 M18 9H18.1 M8 12H8.1 M12 12H12.1 M16 12H16.1 M8 15H16"),
    Stop("M5 5H19V19H5Z"),
    Focus("M3 9V3H9 M15 3H21V9 M21 15V21H15 M9 21H3V15"),
    ExitFocus("M9 3V9H3 M15 3V9H21 M21 15H15V21 M3 15H9V21");

    val path by lazy { PathParser().parsePathString(data).toPath() }
}

@Composable
internal fun Glyph(mark: Mark, size: Dp = 22.dp, tint: Color = LocalContentColor.current,
                   description: String? = null, filled: Boolean = false) {
    Canvas(Modifier.size(size).then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (filled) drawPath(mark.path, tint)
            drawPath(mark.path, tint, style = Stroke(if (mark == Mark.More) 3.2f else 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun Tool(mark: Mark, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Glyph(mark, description = label) }
}

@Composable
internal fun IconTile(mark: Mark, background: Color = MaterialTheme.colorScheme.primaryContainer,
                      foreground: Color = MaterialTheme.colorScheme.onPrimaryContainer) {
    Box(Modifier.size(42.dp).background(background, ControlShape), contentAlignment = Alignment.Center) {
        Glyph(mark, tint = foreground)
    }
}

@Composable
internal fun PageTitle(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).heightIn(min = 68.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        actions()
    }
}

@Composable
internal fun Subtle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionsSheet(title: String, dismiss: () -> Unit, footer: (@Composable () -> Unit)? = null,
                          content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.semantics { paneTitle = title }) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Tool(Mark.Close, tr("Закрыть", "Close"), onClick = dismiss)
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        if (footer != null) {
            HorizontalDivider()
            Box(Modifier.fillMaxWidth().padding(16.dp)) { footer() }
        }
    }
}
