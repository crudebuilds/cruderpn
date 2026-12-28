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
}

/** They are saved, so new ones need a default, and the names have to stay. */
@Serializable
data class Settings(
    val theme: Theme = Theme.SYSTEM,
    val phoneColours: Boolean = true,
    val redNegatives: Boolean = true,
    val fingerWrites: Boolean = true,
    val vibrate: Boolean = true,
    val layout: KeyLayout = KeyLayout(),
)
