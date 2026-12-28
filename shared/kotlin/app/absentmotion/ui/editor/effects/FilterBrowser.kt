package app.absentmotion.ui.editor.effects

import app.absentmotion.effects.EffectCatalog
import app.absentmotion.effects.EffectFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.ui.theme.Am

internal fun EffectFilter.label(arabic: Boolean): String = if (arabic && nameAr.isNotBlank()) nameAr else name

/** The filter catalogue tile in the effects browser grid, drawn like the category tiles beside it. */
@Composable
internal fun FilterCategoryTile(catalog: EffectCatalog, filters: List<EffectFilter>, name: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick), Alignment.Center) {
        Thumbnail(catalog, filters.firstOrNull()?.thumb, Modifier.fillMaxSize(), ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** One filter card: its thumbnail and its name, the same shape as an effect tile. */
@Composable
internal fun FilterCard(catalog: EffectCatalog, filter: EffectFilter, width: Float, arabic: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(width.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Thumbnail(catalog, filter.thumb, Modifier.size((width - 7).dp).clip(RoundedCornerShape(5.dp)), ContentScale.Crop)
        Text(
            filter.label(arabic), Modifier.fillMaxWidth().padding(top = 4.dp), color = Am.OnDark,
            fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The strip of filters in the effects home, above the "more effects" bar. */
@Composable
internal fun FilterStrip(catalog: EffectCatalog, filters: List<EffectFilter>, arabic: Boolean, onPick: (EffectFilter) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(filters) { filter -> FilterCard(catalog, filter, 100f, arabic) { onPick(filter) } }
    }
}

/** Every filter, grouped by colour family. */
@Composable
internal fun FilterPage(catalog: EffectCatalog, filters: List<EffectFilter>, arabic: Boolean, onPick: (EffectFilter) -> Unit) {
    val families = filters.groupBy { it.familyAr.ifBlank { "Filters" } }
    LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp)) {
        for ((family, list) in families) {
            item(key = "family-$family", span = { GridItemSpan(maxLineSpan) }) {
                Text(family, Modifier.padding(start = 6.dp, top = 6.dp, bottom = 8.dp), color = Am.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            items(list, key = { it.id }) { filter -> FilterCard(catalog, filter, 100f, arabic) { onPick(filter) } }
        }
    }
}
