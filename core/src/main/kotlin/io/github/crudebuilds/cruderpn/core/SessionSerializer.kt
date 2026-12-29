package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Value
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * What a session looks like when it is saved. Most values are in many of the states that undo keeps, so each is saved once, and the
 * states give its place in [values]. The names are in files on people's phones: new ones need a default, old ones have to stay.
 */
@Serializable
private class SavedSession(
    val values: List<Value>,
    val now: SavedState,
    val past: List<SavedState> = emptyList(),
    val future: List<SavedState> = emptyList(),
    val degrees: Boolean = true,
)

@Serializable
private class SavedState(
    val stack: List<Int> = emptyList(),
    val line: String = "",
    val cursor: Int = line.length,
    val origin: Int? = null,
    val memory: Map<Char, Int> = emptyMap(),
    val level: Int? = null,
    val selected: Int? = null,
)

internal object SessionSerializer : KSerializer<Session> {
    override val descriptor = SavedSession.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Session) {
        val places = LinkedHashMap<Value, Int>()

        fun place(v: Value) = places.getOrPut(v) { places.size }

        fun save(s: State) = SavedState(
            s.stack.map(::place),
            s.entry.text,
            s.entry.cursor,
            s.entry.origin?.let(::place),
            s.memory.mapValues { place(it.value) },
            s.entry.level,
            s.selected,
        )
        val now = save(value.now)
        val past = value.past.map(::save)
        val future = value.future.map(::save)
        val saved = SavedSession(places.keys.toList(), now, past, future, value.degrees)
        encoder.encodeSerializableValue(SavedSession.serializer(), saved)
    }

    override fun deserialize(decoder: Decoder): Session {
        val saved = decoder.decodeSerializableValue(SavedSession.serializer())

        fun value(place: Int) = saved.values.getOrNull(place) ?: throw SerializationException("There is no value $place")

        fun load(s: SavedState) = State(
            s.stack.map(::value),
            Entry(s.line, origin = s.origin?.let(::value), level = s.level?.takeIf { it in 1..s.stack.size }).at(s.cursor),
            s.memory.filterKeys { it in MEMORIES }.mapValues { value(it.value) },
            s.selected?.takeIf { s.level == null && it in 1..s.stack.size },
        )
        return Session(load(saved.now), saved.past.map(::load), saved.future.map(::load), degrees = saved.degrees)
    }
}
