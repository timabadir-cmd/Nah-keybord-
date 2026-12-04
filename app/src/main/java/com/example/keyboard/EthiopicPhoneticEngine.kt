package com.example.keyboard

enum class VowelSlot(val index: Int, val hintLabel: String) {
  SIXTH(5, "e"),
  SECOND(1, "u"),
  THIRD(2, "i"),
  FOURTH(3, "a"),
  FIFTH(4, "ie"),
  SEVENTH(6, "o"),
  EIGHTH(7, "?"),
}

data class FidelFamily(
  val id: String,
  val baseGlyph: String,
  val hint: String,
  val orders: List<String>,
) {
  fun glyphForSlot(slot: VowelSlot): String =
    orders.getOrElse(slot.index) { orders.first() }
}

object EthiopicPhoneticEngine {

  val defaultVowelFamily = FidelFamily(
    id = "aleph",
    baseGlyph = "አ",
    hint = "x",
    orders = listOf("አ", "ኡ", "ኢ", "ኣ", "ኤ", "እ", "ኦ", "ኧ"),
  )

  val familiesById: Map<String, FidelFamily> = listOf(
    FidelFamily("q", "ቀ", "q", listOf("ቀ", "ቁ", "ቂ", "ቃ", "ቄ", "ቅ", "ቆ", "ቋ")),
    FidelFamily("Q", "ቐ", "Q", listOf("ቐ", "ቑ", "ቒ", "ቓ", "ቔ", "ቕ", "ቖ", "ቛ")),
    FidelFamily("w", "ወ", "w", listOf("ወ", "ዉ", "ዊ", "ዋ", "ዌ", "ው", "ዎ", "ዏ")),
    FidelFamily("W", "ቈ", "W", listOf("ቈ", "ቊ", "ቋ", "ቌ", "ቍ", "ቈ", "ቈ", "ቋ")),
    FidelFamily("r", "ረ", "r", listOf("ረ", "ሩ", "ሪ", "ራ", "ሬ", "ር", "ሮ", "ሯ")),
    FidelFamily("t", "ተ", "t", listOf("ተ", "ቱ", "ቲ", "ታ", "ቴ", "ት", "ቶ", "ቷ")),
    FidelFamily("T", "ጠ", "T", listOf("ጠ", "ጡ", "ጢ", "ጣ", "ጤ", "ጥ", "ጦ", "ጧ")),
    FidelFamily("y", "የ", "y", listOf("የ", "ዩ", "ዪ", "ያ", "ዬ", "ይ", "ዮ", "ዯ")),
    FidelFamily("p", "ፐ", "p", listOf("ፐ", "ፑ", "ፒ", "ፓ", "ፔ", "ፕ", "ፖ", "ፗ")),
    FidelFamily("P", "ጰ", "P", listOf("ጰ", "ጱ", "ጲ", "ጳ", "ጴ", "ጵ", "ጶ", "ጷ")),

    FidelFamily("s", "ሰ", "s", listOf("ሰ", "ሱ", "ሲ", "ሳ", "ሴ", "ስ", "ሶ", "ሷ")),
    FidelFamily("S", "ጸ", "S", listOf("ጸ", "ጹ", "ጺ", "ጻ", "ጼ", "ጽ", "ጾ", "ጿ")),
    FidelFamily("ss", "ሠ", "ŝ", listOf("ሠ", "ሡ", "ሢ", "ሣ", "ሤ", "ሥ", "ሦ", "ሧ")),
    FidelFamily("SS", "ፀ", "Ŝ", listOf("ፀ", "ፁ", "ፂ", "ፃ", "ፄ", "ፅ", "ፆ", "ፇ")),
    FidelFamily("d", "ደ", "d", listOf("ደ", "ዱ", "ዲ", "ዳ", "ዴ", "ድ", "ዶ", "ዷ")),
    FidelFamily("D", "ዸ", "D", listOf("ዸ", "ዹ", "ዺ", "ዻ", "ዼ", "ዽ", "ዾ", "ዿ")),
    FidelFamily("f", "ፈ", "f", listOf("ፈ", "ፉ", "ፊ", "ፋ", "ፌ", "ፍ", "ፎ", "ፏ")),
    FidelFamily("g", "ገ", "g", listOf("ገ", "ጉ", "ጊ", "ጋ", "ጌ", "ግ", "ጎ", "ጓ")),
    FidelFamily("G", "ጕ", "G", listOf("ጕ", "ጒ", "ጓ", "ጔ", "ጕ", "ጕ", "ጕ", "ጓ")),
    FidelFamily("h", "ሀ", "h", listOf("ሀ", "ሁ", "ሂ", "ሃ", "ሄ", "ህ", "ሆ", "ኋ")),
    FidelFamily("H", "ሐ", "H", listOf("ሐ", "ሑ", "ሒ", "ሓ", "ሔ", "ሕ", "ሖ", "ሗ")),
    FidelFamily("hh", "ኀ", "ĥ", listOf("ኀ", "ኁ", "ኂ", "ኃ", "ኄ", "ኅ", "ኆ", "ኋ")),
    FidelFamily("j", "ጀ", "j", listOf("ጀ", "ጁ", "ጂ", "ጃ", "ጄ", "ጅ", "ጆ", "ጇ")),
    FidelFamily("k", "ከ", "k", listOf("ከ", "ኩ", "ኪ", "ካ", "ኬ", "ክ", "ኮ", "ኳ")),
    FidelFamily("K", "ኸ", "K", listOf("ኸ", "ኹ", "ኺ", "ኻ", "ኼ", "ኽ", "ኾ", "ዃ")),
    FidelFamily("l", "ለ", "l", listOf("ለ", "ሉ", "ሊ", "ላ", "ሌ", "ል", "ሎ", "ሏ")),

    FidelFamily("z", "ዘ", "z", listOf("ዘ", "ዙ", "ዚ", "ዛ", "ዜ", "ዝ", "ዞ", "ዟ")),
    FidelFamily("Z", "ዠ", "Z", listOf("ዠ", "ዡ", "ዢ", "ዣ", "ዤ", "ዥ", "ዦ", "ዧ")),
    FidelFamily("x", "አ", "x", defaultVowelFamily.orders),
    FidelFamily("X", "ዐ", "X", listOf("ዐ", "ዑ", "ዒ", "ዓ", "ዔ", "ዕ", "ዖ", "ዏ")),
    FidelFamily("c", "ቸ", "c", listOf("ቸ", "ቹ", "ቺ", "ቻ", "ቼ", "ች", "ቾ", "ቿ")),
    FidelFamily("C", "ጨ", "C", listOf("ጨ", "ጩ", "ጪ", "ጫ", "ጬ", "ጭ", "ጮ", "ጯ")),
    FidelFamily("v", "ሸ", "v", listOf("ሸ", "ሹ", "ሺ", "ሻ", "ሼ", "ሽ", "ሾ", "ሿ")),
    FidelFamily("V", "ቨ", "V", listOf("ቨ", "ቩ", "ቪ", "ቫ", "ቬ", "ቭ", "ቮ", "ቯ")),
    FidelFamily("b", "በ", "b", listOf("በ", "ቡ", "ቢ", "ባ", "ቤ", "ብ", "ቦ", "ቧ")),
    FidelFamily("n", "ነ", "n", listOf("ነ", "ኑ", "ኒ", "ና", "ኔ", "ን", "ኖ", "ኗ")),
    FidelFamily("N", "ኘ", "N", listOf("ኘ", "ኙ", "ኚ", "ኛ", "ኜ", "ኝ", "ኞ", "ኟ")),
    FidelFamily("m", "መ", "m", listOf("መ", "ሙ", "ሚ", "ማ", "ሜ", "ም", "ሞ", "ሟ")),
  ).associateBy { it.id }

  private val glyphToFamily: Map<String, FidelFamily> = buildMap {
    familiesById.values.forEach { family ->
      family.orders.forEach { glyph ->
        if (!containsKey(glyph)) put(glyph, family)
      }
    }
  }

  fun findFamily(id: String): FidelFamily = familiesById[id] ?: defaultVowelFamily

  fun findFamilyByGlyph(glyph: String): FidelFamily? = glyphToFamily[glyph]

  fun resolveVowelOutput(
    activeFamily: FidelFamily?,
    currentGlyph: String?,
    slot: VowelSlot,
  ): Pair<String, Boolean> {
    if (activeFamily == null) {
      return defaultVowelFamily.glyphForSlot(slot) to false
    }
    // If user taps 'e' (SIXTH) when already on SIXTH order, toggle back to 1st order (baseGlyph)
    val target = if (slot == VowelSlot.SIXTH && currentGlyph == activeFamily.glyphForSlot(VowelSlot.SIXTH)) {
      activeFamily.baseGlyph
    } else {
      activeFamily.glyphForSlot(slot)
    }
    return target to true
  }

  val quickAmharicPhrases = listOf(
    "ሰላም",
    "እንዴት ነህ",
    "እንዴት ነሽ",
    "አመሰግናለሁ",
    "እሺ",
    "በጣም ጥሩ",
    "መልካም ቀን",
  )
}
