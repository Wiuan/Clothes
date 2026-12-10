package com.cloth.wardrobe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cloth.wardrobe.data.ClothEntity
import com.cloth.wardrobe.data.CutoutCache
import com.cloth.wardrobe.data.JsonHelpers
import com.cloth.wardrobe.data.MatchEntity
import com.cloth.wardrobe.ui.WardrobeConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val OutfitBg = Color(0xFFF3F1EE)

private data class OutfitSlots(
    val side: ClothEntity? = null,
    val upper: ClothEntity? = null,
    val lower: ClothEntity? = null
)

private fun topLengthCm(cloth: ClothEntity): Double? {
    val raw = JsonHelpers.parseSizes(cloth.sizesJson)["衣长"]?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val n = raw.toDoubleOrNull() ?: return null
    return n.takeIf { it.isFinite() && it > 0 }
}

/**
 * 上衣（没有则长款，再没有则运动）在上，下装在下。
 * 恰好两件上衣加下装，且两件都有衣长时，更长的那件放在左侧。
 * 只有一件时居中。
 */
private fun outfitSlots(clothes: List<ClothEntity>): OutfitSlots {
    val tops = clothes.filter { it.type == "上衣" }
    val lower = clothes.firstOrNull { it.type == "下装" }
    if (tops.size == 2 && lower != null) {
        val a = tops[0]
        val b = tops[1]
        val lenA = topLengthCm(a)
        val lenB = topLengthCm(b)
        if (lenA != null && lenB != null && lenA != lenB) {
            val longer = if (lenA > lenB) a else b
            val shorter = if (longer.id == a.id) b else a
            return OutfitSlots(side = longer, upper = shorter, lower = lower)
        }
    }
    val upper = tops.firstOrNull()
        ?: clothes.firstOrNull { it.type == "长款" }
        ?: clothes.firstOrNull { it.type == "运动" }
    if (upper != null && lower != null && upper.id != lower.id) {
        return OutfitSlots(upper = upper, lower = lower)
    }
    val single = upper ?: lower ?: clothes.firstOrNull()
    return OutfitSlots(upper = single)
}

@Composable
fun OutfitComposite(
    clothes: List<ClothEntity>,
    modifier: Modifier = Modifier
) {
    val slots = outfitSlots(clothes)
    val upper = slots.upper
    val lower = slots.lower
    if (slots.side != null && upper != null && lower != null) {
        Row(
            modifier = modifier
                .background(OutfitBg)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            OutfitPieceImage(
                cloth = slots.side,
                modifier = Modifier
                    .weight(0.86f)
                    .fillMaxHeight()
            )
            Column(
                modifier = Modifier
                    .weight(1.14f)
                    .fillMaxHeight()
            ) {
                OutfitPieceImage(
                    cloth = upper,
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxWidth()
                )
                OutfitPieceImage(
                    cloth = lower,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    } else if (upper != null && lower != null) {
        Column(
            modifier = modifier
                .background(OutfitBg)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            OutfitPieceImage(
                cloth = upper,
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxWidth()
            )
            OutfitPieceImage(
                cloth = lower,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    } else {
        val single = upper ?: lower
        Box(
            modifier = modifier.background(OutfitBg),
            contentAlignment = Alignment.Center
        ) {
            if (single != null) {
                OutfitPieceImage(
                    cloth = single,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun ClothCutoutImage(
    cloth: ClothEntity,
    modifier: Modifier = Modifier,
    contentDescription: String? = cloth.name
) {
    val context = LocalContext.current
    var file by remember(cloth.imageRef) {
        mutableStateOf(CutoutCache.displayFile(context, cloth.imageRef))
    }
    LaunchedEffect(cloth.imageRef) {
        file = withContext(Dispatchers.IO) {
            CutoutCache.ensure(context, cloth.imageRef)
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (file.isFile) {
            AsyncImage(
                ImageRequest.Builder(context).data(file).crossfade(true).build(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun OutfitPieceImage(
    cloth: ClothEntity,
    modifier: Modifier = Modifier
) {
    ClothCutoutImage(cloth = cloth, modifier = modifier)
}

@Composable
fun MatchListCard(
    match: MatchEntity,
    clothes: List<ClothEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val clothCount = JsonHelpers.jsonToStringList(match.clothIdsJson).size

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                1.dp,
                shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .clickable(onClick = onClick),
        color = WardrobeConstants.CardBg,
        shape = shape
    ) {
        Column {
            OutfitComposite(
                clothes = clothes,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    match.name.ifBlank { "未命名搭配" },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF222222),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$clothCount 件",
                    fontSize = 10.sp,
                    color = WardrobeConstants.TextMuted
                )
            }
        }
    }
}
