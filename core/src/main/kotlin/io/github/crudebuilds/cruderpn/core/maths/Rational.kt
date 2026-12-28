package io.github.crudebuilds.cruderpn.core.maths

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext

/** An exact fraction, always in lowest terms with a positive denominator. */
@Serializable(with = RationalSerializer::class)
class Rational private constructor(val num: BigInteger, val den: BigInteger) {
    val isInteger get() = den == BigInteger.ONE
    val sign get() = num.signum()
    val bits get() = maxOf(num.bitLength(), den.bitLength())

    operator fun plus(o: Rational) = of(num * o.den + o.num * den, den * o.den)

    operator fun minus(o: Rational) = of(num * o.den - o.num * den, den * o.den)

    operator fun times(o: Rational) = of(num * o.num, den * o.den)

    operator fun div(o: Rational) = of(num * o.den, den * o.num)

    operator fun unaryMinus() = Rational(-num, den)

    fun pow(n: Int): Rational = if (n < 0) ONE / pow(-n) else Rational(num.pow(n), den.pow(n))

    fun toDecimal(digits: Int = 30): BigDecimal = BigDecimal(num).divide(BigDecimal(den), MathContext(digits))

    fun toDouble() = toDecimal().toDouble()

    override fun equals(other: Any?) = other is Rational && num == other.num && den == other.den

    override fun hashCode() = 31 * num.hashCode() + den.hashCode()

    override fun toString() = if (isInteger) "$num" else "$num/$den"

    companion object {
        val ONE = of(1)

        fun of(n: Long) = Rational(BigInteger.valueOf(n), BigInteger.ONE)

        fun of(n: BigInteger, d: BigInteger = BigInteger.ONE): Rational {
            if (d.signum() == 0) throw CalcError(Problem.DIVISION_BY_ZERO)
            val g = n.gcd(d).let { if (d.signum() < 0) -it else it }
            return Rational(n / g, d / g)
        }

        fun of(d: BigDecimal): Rational =
            if (d.scale() <= 0) of(d.toBigIntegerExact()) else of(d.unscaledValue(), BigInteger.TEN.pow(d.scale()))

        /** Reads what [toString] writes: 3 or 3/4. */
        fun parse(s: String): Rational = of(s.substringBefore('/').toBigInteger(), s.substringAfter('/', "1").toBigInteger())
    }
}

/** As "3/4". */
internal object RationalSerializer : KSerializer<Rational> {
    override val descriptor = PrimitiveSerialDescriptor("Rational", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Rational) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): Rational = try {
        Rational.parse(decoder.decodeString())
    } catch (e: CalcError) {
        throw SerializationException(e)
    }
}
