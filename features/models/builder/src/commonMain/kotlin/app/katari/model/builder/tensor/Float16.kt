package app.katari.model.builder.tensor

/** IEEE 754 binary16 bits of [value], rounded to nearest with ties to even like every IEEE conversion. */
internal fun halfBits(value: Float): Short {
    val bits = value.toRawBits()
    val sign = (bits ushr 16) and 0x8000
    val exponent = (bits ushr 23) and 0xFF
    val mantissa = bits and 0x7FFFFF
    if (exponent == 0xFF) {
        return (sign or 0x7C00 or if (mantissa != 0) 0x200 else 0).toShort()
    }
    val halfExponent = exponent - 127 + 15
    if (halfExponent >= 0x1F) return (sign or 0x7C00).toShort()
    if (halfExponent <= 0) {
        if (halfExponent < -10) return sign.toShort()
        val full = mantissa or 0x800000
        val shift = 14 - halfExponent
        return (sign or roundShift(full, shift)).toShort()
    }
    // A mantissa that rounds up past 0x3FF carries into the exponent, which is the correct result.
    return (sign or ((halfExponent shl 10) + roundShift(mantissa, 13))).toShort()
}

internal fun halfToFloat(bits: Int): Float {
    val sign = (bits and 0x8000) shl 16
    val exponent = (bits ushr 10) and 0x1F
    val mantissa = bits and 0x3FF
    return when {
        exponent == 0x1F -> Float.fromBits(sign or 0x7F800000 or (mantissa shl 13))
        exponent != 0 -> Float.fromBits(sign or ((exponent - 15 + 127) shl 23) or (mantissa shl 13))
        mantissa == 0 -> Float.fromBits(sign)
        else -> (if (sign != 0) -1f else 1f) * mantissa * HALF_SUBNORMAL_UNIT
    }
}

private const val HALF_SUBNORMAL_UNIT = 1f / (1 shl 24)

private fun roundShift(value: Int, shift: Int): Int {
    val kept = value ushr shift
    val remainder = value and ((1 shl shift) - 1)
    val half = 1 shl (shift - 1)
    return if (remainder > half || (remainder == half && kept and 1 == 1)) kept + 1 else kept
}
