package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.components.OptionMenuButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DICE_TURN_DEGREES = 360f
private const val DICE_ROLL_DURATION_MS = 900
private const val DICE_FACE_CHANGES = 5
private const val DICE_FACE_DELAY_MS = 150L
private const val DICE_FACE_COUNT = 6
private const val DICE_THREE = 3
private const val DICE_FOUR = 4
private const val DICE_FIVE = 5
private const val PIP_LOW = 0.28f
private const val PIP_HIGH = 0.72f
private const val PIP_TOP = 0.25f
private const val PIP_BOTTOM = 0.75f

/**
 * Sticky toolbar above a list: a sort-option picker on the left, and a dice button on the right
 * that rolls through random faces, shuffles, and plays a random track from the current order.
 */
@Composable
internal fun LibraryToolbar(
    sortOption: LibrarySortOption,
    onSortOptionSelect: (LibrarySortOption) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    availableSortOptions: ImmutableList<LibrarySortOption> = (LibrarySortOption.entries).toImmutableList(),
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OptionMenuButton(
            selected = sortOption,
            options = availableSortOptions,
            label = { it.label },
            icon = { it.icon },
            onSelect = onSortOptionSelect,
        )

        ShuffleDiceButton(onShuffleClick = onShuffleClick)
    }
}

/**
 * The dice icon button shared by every "shuffle play this list" affordance in the library: it
 * spins and rapidly cycles random faces before settling and actually triggering [onShuffleClick].
 */
@Composable
fun ShuffleDiceButton(
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    // The roll takes a moment; the shuffle that follows must act on the list as it is then, not as it was at the tap.
    val currentOnShuffleClick by rememberUpdatedState(onShuffleClick)
    val diceRotation = remember { Animatable(0f) }
    var diceFace by remember { mutableIntStateOf(1) }
    var isRolling by remember { mutableStateOf(false) }

    IconButton(
        enabled = !isRolling,
        onClick = {
            isRolling = true
            coroutineScope.launch {
                launch {
                    diceRotation.animateTo(
                        targetValue = diceRotation.value + DICE_TURN_DEGREES,
                        animationSpec = tween(durationMillis = DICE_ROLL_DURATION_MS, easing = FastOutSlowInEasing),
                    )
                }
                // Rapidly cycle random faces so the dice appears to actually roll a number.
                repeat(DICE_FACE_CHANGES) {
                    diceFace = (1..DICE_FACE_COUNT).random()
                    delay(DICE_FACE_DELAY_MS)
                }
                isRolling = false
                currentOnShuffleClick()
            }
        },
        modifier = modifier.semantics { contentDescription = "Shuffle play" },
    ) {
        DiceFace(
            value = diceFace,
            modifier =
                Modifier
                    .size(26.dp)
                    .graphicsLayer { rotationZ = diceRotation.value },
        )
    }
}

/**
 * Draws an actual six-sided die face (rounded square + pip dots) for the given [value] (1-6),
 * rather than a printed digit.
 */
@Composable
private fun DiceFace(
    value: Int,
    modifier: Modifier = Modifier,
) {
    val faceColor = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier) {
        val corner = size.minDimension * 0.22f
        drawRoundRect(color = faceColor, cornerRadius = CornerRadius(corner, corner))

        val dotRadius = size.minDimension * 0.09f
        val positions = dicePips(value)
        positions.forEach { (fx, fy) ->
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(fx * size.width, fy * size.height))
        }
    }
}

// Pip positions as fractions of the die's face, shared across draws instead of rebuilt each time.
private val PIPS_ONE = listOf(0.5f to 0.5f)
private val PIPS_TWO = listOf(PIP_LOW to PIP_LOW, PIP_HIGH to PIP_HIGH)
private val PIPS_THREE = listOf(PIP_LOW to PIP_LOW, 0.5f to 0.5f, PIP_HIGH to PIP_HIGH)
private val PIPS_FOUR = listOf(PIP_LOW to PIP_LOW, PIP_HIGH to PIP_LOW, PIP_LOW to PIP_HIGH, PIP_HIGH to PIP_HIGH)
private val PIPS_FIVE =
    listOf(
        PIP_LOW to PIP_LOW,
        PIP_HIGH to PIP_LOW,
        0.5f to 0.5f,
        PIP_LOW to PIP_HIGH,
        PIP_HIGH to PIP_HIGH,
    )
private val PIPS_SIX =
    listOf(
        PIP_LOW to PIP_TOP,
        PIP_HIGH to PIP_TOP,
        PIP_LOW to 0.5f,
        PIP_HIGH to 0.5f,
        PIP_LOW to PIP_BOTTOM,
        PIP_HIGH to PIP_BOTTOM,
    )

private fun dicePips(value: Int): List<Pair<Float, Float>> =
    when (value) {
        1 -> PIPS_ONE
        2 -> PIPS_TWO
        DICE_THREE -> PIPS_THREE
        DICE_FOUR -> PIPS_FOUR
        DICE_FIVE -> PIPS_FIVE
        else -> PIPS_SIX
    }
