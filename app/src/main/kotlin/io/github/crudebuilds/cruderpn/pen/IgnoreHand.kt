package io.github.crudebuilds.cruderpn.pen

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput

/** For so many milliseconds after a pen was near, a touch is the hand that holds it. Fingers have to work again soon after. */
private const val HAND = 700

/** Keeps the hand that holds a pen from touching what is here. */
fun Modifier.ignoreHand() = pointerInput(Unit) {
    var penAt = -HAND.toLong()
    awaitPointerEventScope {
        while (true) {
            for (touch in awaitPointerEvent(PointerEventPass.Initial).changes) {
                if (touch.isPen) penAt = touch.uptimeMillis
                if (touch.type == PointerType.Touch && touch.uptimeMillis - penAt < HAND) touch.consume()
            }
        }
    }
}
