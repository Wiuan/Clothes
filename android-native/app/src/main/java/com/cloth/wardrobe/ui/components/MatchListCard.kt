package com.cloth.wardrobe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.cloth.wardrobe.data.ImageStore
import com.cloth.wardrobe.data.JsonHelpers
import com.cloth.wardrobe.data.MatchEntity
import com.cloth.wardrobe.ui.WardrobeConstants

private val OutfitBg = Color(0xFFF3F1EE)

/**
 * 上衣（没有则长款，再没有则运动）在上，下装在下。
 * 只有一件时居中。长款不拆成上下两截，有下装时整件叠在裤子上面。
 */
internal fun outfitSlots(clothes: List<ClothEntity>): Pair<ClothEntity?, ClothEntity?> {
    val upper = clothes.firstOrNull { it.type == "上衣" }
        ?: clothes.firstOrNull { it.type == "长款" }
        ?: clothes.firstOrNull { it.type == "运动" }
    val lower = clothes.firstOrNull { it.type == "下装" }
    if (upper != null && lower != null && upper.id != lower.id) {
        return upper to lower
    }
    val single = upper ?: lower ?: clothes.firstOrNull()
    return single to null
}

@Composable
fun OutfitComposite(
    clothes: List<ClothEntity>,
    modifier: Modifier = Modifier
) {
    val (upper, lower) = outfitSlots(clothes)
    if (upper != null && lower != null) {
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
private fun OutfitPieceImage(
    cloth: ClothEntity,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val img = ImageStore.fileForRef(context, cloth.imageRef)
    Box(modifier, contentAlignment = Alignment.Center) {
        if (img.isFile) {
            AsyncImage(
                ImageRequest.Builder(context).data(img).crossfade(true).build(),
                contentDescription = cloth.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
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
