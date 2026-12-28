package org.stylorpn.state

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.migrations.SharedPreferencesMigration
import androidx.datastore.migrations.SharedPreferencesView
import org.stylorpn.core.OldSession

/**
 * Brings over what versions 0.2 to 0.3.2 of the app saved, once, and then removes it.
 * It can go when nobody updates from those any more, together with [OldSession].
 */
internal fun oldPreferences(context: Context): DataMigration<Saved> =
    SharedPreferencesMigration(context, "calculator", OLD_NAMES) { old, _ -> readOld(old) }

private val OLD_NAMES = setOf("session", "pen", "theme", "phoneColours", "fingerWrites", "vibrate", "keys", "layout")

private fun readOld(old: SharedPreferencesView): Saved {
    val standard = Settings()
    val settings = Settings(
        theme = Theme.entries.find { it.name == old.getString("theme") } ?: standard.theme,
        phoneColours = old.getBoolean("phoneColours", standard.phoneColours),
        fingerWrites = old.getBoolean("fingerWrites", standard.fingerWrites),
        vibrate = old.getBoolean("vibrate", standard.vibrate),
        layout = old.getString("keys")?.let(::readLayout) ?: old.getString("layout")?.let(::readFirstLayout) ?: standard.layout,
    )
    return Saved(OldSession.decode(old.getString("session")), settings, paper = old.getBoolean("pen", false))
}

/** The front board's name, then the boards that were arranged: CLASSIC;MODERN=X,PAREN,… */
internal fun readLayout(saved: String): KeyLayout {
    val parts = saved.split(';')
    val boards = parts.filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=').split(',') }
    return keyLayout(parts.first(), boards)
}

/** Until version 0.3.1 every board was saved, arranged or not, and so was the one in front, chosen or not. */
internal fun readFirstLayout(saved: String): KeyLayout {
    val arranged = saved.split(';').drop(1).filter { it !in FIRST_STANDARD }
    return readLayout((listOf(Board.CLASSIC.name) + arranged).joinToString(";"))
}

private val FIRST_STANDARD = setOf(
    "MODERN=X,PAREN,POW,SQRT,D7,D8,D9,DIV,BACK,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,NEG,D0,DOT,APPROX,ADD,EQUALS,SWAP,ENTER,PI",
    "CLASSIC=X,PAREN,POW,SQRT,ENTER,NEG,EEX,BACK,SWAP,D7,D8,D9,DIV,APPROX,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,EQUALS,D0,DOT,PI,ADD",
    "FUNCTIONS=SIMPLIFY,EXPAND,FACTOR,SOLVE,DIFF,INTEGRATE,EQUATION,Y,EEX,SQUARE,INV,ROOT,ABS,MOD," +
        "PCT_ADD,PCT_SUB,PCT_CHANGE,PCT_TOTAL,ROUND2,WHOLE,FRACTION,MIN,MAX,BACK,ROT,OVER,DUP,CLEAR,ENTER",
)
