package io.github.crudebuilds.cruderpn.state

/** The menu that opens after level [from] was let go on level [onto], with the signs that can go between the two. */
data class Menu(val from: Int, val onto: Int) {
    operator fun contains(level: Int) = level == from || level == onto
}
