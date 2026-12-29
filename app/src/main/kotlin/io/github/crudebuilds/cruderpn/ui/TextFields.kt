package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.delete

/** What is longer is cut off, so that a long text can still be pasted. */
fun atMost(characters: Int) = InputTransformation { if (length > characters) delete(characters, length) }
