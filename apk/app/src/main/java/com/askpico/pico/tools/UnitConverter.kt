package com.askpico.pico.tools

/**
 * Local unit converter (spec 3.8): pure logic, no network. Text result, spoken in voice mode.
 * Parses inputs like "5 kg to pounds", "10 miles in km", "100 fahrenheit to celsius".
 */
object UnitConverter {
    private data class UnitDef(val names: List<String>, val toBase: (Double) -> Double, val fromBase: (Double) -> Double, val family: String)

    private val units = listOf(
        // weight (base: kg)
        UnitDef(listOf("kilogram", "kilo", "kg", "کلوگرام", "کلو"), { it }, { it }, "weight"),
        UnitDef(listOf("pound", "pounds", "lb", "lbs", "پاؤنڈ"), { it * 0.45359237 }, { it / 0.45359237 }, "weight"),
        UnitDef(listOf("gram", "grams", "g", "گرام"), { it / 1000.0 }, { it * 1000.0 }, "weight"),
        // length (base: km)
        UnitDef(listOf("km", "kilometer", "kilometre"), { it }, { it }, "length"),
        UnitDef(listOf("mile", "miles"), { it * 1.609344 }, { it / 1.609344 }, "length"),
        UnitDef(listOf("meter", "metre", "m"), { it / 1000.0 }, { it * 1000.0 }, "length"),
        UnitDef(listOf("feet", "foot", "ft"), { it * 0.0003048 }, { it / 0.0003048 }, "length"),
        UnitDef(listOf("inch", "inches"), { it * 0.0000254 }, { it / 0.0000254 }, "length"),
        // volume (base: litre)
        UnitDef(listOf("litre", "liter", "litres", "liters", "l"), { it }, { it }, "volume"),
        UnitDef(listOf("gallon", "gallons", "gal"), { it * 3.785411784 }, { it / 3.785411784 }, "volume"),
    )

    data class Result(val value: Double, val fromUnit: String, val toUnit: String, val converted: Double)

    /** Null when the text is not a parseable conversion or the units do not share a family. */
    fun parse(text: String): Result? {
        val lower = normalizeDigits(text).lowercase().trim().replace("kilo gram", "kilogram").replace("کلو گرام", "کلوگرام")
        val number = Regex("(-?\\d+(?:\\.\\d+)?)").find(lower)?.value?.toDoubleOrNull() ?: return null
        // Temperature handled separately because the transforms are affine.
        parseTemperature(lower, number)?.let { return it }
        val matches = units.mapNotNull { def ->
            def.names.firstNotNullOfOrNull { name ->
                val index = unitIndex(lower, name)
                if (index >= 0) Triple(def, name, index) else null
            }
        }.sortedBy { it.third } // text order decides direction: first unit is the source
        if (matches.size < 2) return null
        val from = matches[0].first
        val to = matches.firstOrNull { it.first != from && it.first.family == from.family }?.first ?: return null
        val base = from.toBase(number)
        return Result(number, matches[0].second, matches.first { it.first == to }.second, to.fromBase(base))
    }

    private fun normalizeDigits(text: String): String = buildString(text.length) {
        text.forEach { ch ->
            append(
                when (ch) {
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch
                },
            )
        }
    }

    /** Unicode-aware word search; Regex word boundaries are unreliable around Urdu letters. */
    private fun unitIndex(text: String, unit: String): Int {
        var start = 0
        while (start <= text.length) {
            val index = text.indexOf(unit, start)
            if (index < 0) return -1
            val end = index + unit.length
            val before = index == 0 || !text[index - 1].isLetter()
            val after = end == text.length || !text[end].isLetter()
            if (before && after) return index
            start = index + 1
        }
        return -1
    }

    private fun parseTemperature(text: String, number: Double): Result? {
        val hasC = Regex("\\b(celsius|centigrade|c)\\b").containsMatchIn(text)
        val hasF = Regex("\\b(fahrenheit|f)\\b").containsMatchIn(text)
        return when {
            hasC && hasF && text.indexOf("f") > text.indexOf("c") ->
                Result(number, "celsius", "fahrenheit", number * 9 / 5 + 32)
            hasC && hasF ->
                Result(number, "fahrenheit", "celsius", (number - 32) * 5 / 9)
            else -> null
        }
    }

    fun format(result: Result): String {
        val value = if (result.converted % 1.0 == 0.0) result.converted.toLong().toString()
        else "%.2f".format(result.converted).trimEnd('0').trimEnd('.')
        val input = if (result.value % 1.0 == 0.0) result.value.toLong().toString() else result.value.toString()
        return "$input ${result.fromUnit} = $value ${result.toUnit}"
    }
}
