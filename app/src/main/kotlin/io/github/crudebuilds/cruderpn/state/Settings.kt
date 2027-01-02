package io.github.crudebuilds.cruderpn.state

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Theme {
    @SerialName("system")
    SYSTEM,

    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,

    @SerialName("oil field")
    OIL_FIELD,
}

/** They are saved, so new ones need a default, and the names have to stay. */
@Serializable
data class Settings(
    val theme: Theme = Theme.SYSTEM,
    val phoneColours: Boolean = true,
    val redNegatives: Boolean = true,
    val vibrate: Boolean = true,
    val layout: KeyLayout = KeyLayout(),
    /** To how many decimal places results are rounded for the eye, or null for all there are. */
    val places: Int? = null,
)
