package com.gad57.anihub.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ✅ ТЁМНО-СЕРАЯ КАПСУЛА (premium subtle стиль)
private val CapsuleColor = Color(0xFF2A2A2A)      // Цвет капсулы
private val ActiveTextColor = Color.White          // Активная иконка и текст
private val InactiveColor = Color(0xFF5E5E5E)      // Неактивные элементы

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AnimatedBottomBar(
    items: List<BottomNavItem>,
    selectedRoute: String,
    onItemSelected: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    val itemWidths = remember { mutableStateMapOf<String, Dp>() }

    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    val targetOffset = items.take(selectedIndex).sumOf {
        (itemWidths[it.route]?.value ?: 0f).toDouble()
    }.toFloat().dp

    // Плавная анимация позиции (iOS spring)
    val animatedOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "capsule_offset"
    )

    // Анимация ширины капсулы
    val capsuleWidth by animateDpAsState(
        targetValue = itemWidths[selectedRoute] ?: 80.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "capsule_width"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0D0D0D))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(72.dp)
    ) {
        // ✅ ТЁМНО-СЕРАЯ КАПСУЛА
        Box(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .offset(x = animatedOffset)
                .width(capsuleWidth)
                .height(56.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(50.dp),
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = Color.Black.copy(alpha = 0.3f)
                )
                .clip(RoundedCornerShape(50.dp))
                .background(CapsuleColor)  // ← Тёмно-серый цвет
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.route == selectedRoute

                BottomBarItem(
                    item = item,
                    isSelected = isSelected,
                    onClick = { onItemSelected(item) },
                    onWidthMeasured = { width ->
                        itemWidths[item.route] = width
                    }
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarItem(
    item: BottomNavItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onWidthMeasured: (Dp) -> Unit
) {
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .onGloballyPositioned { coordinates ->
                with(density) {
                    onWidthMeasured(coordinates.size.width.toDp())
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            // ✅ Активная: белая (хороший контраст на тёмно-сером)
            // ✅ Неактивная: приглушённый серый
            tint = if (isSelected) ActiveTextColor else InactiveColor,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.label,
            // ✅ Активная: белая, неактивная: серый
            color = if (isSelected) ActiveTextColor else InactiveColor,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}