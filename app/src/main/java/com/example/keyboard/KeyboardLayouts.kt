package com.example.keyboard

enum class KeyboardMode {
  AMHARIC,
  ENGLISH,
  SYMBOLS_PRIMARY,
  SYMBOLS_SECONDARY,
}

enum class KeyKind {
  CONSONANT,
  VOWEL_MODIFIER,
  CHARACTER,
  SHIFT,
  BACKSPACE,
  SYMBOLS_TOGGLE,
  LANGUAGE_SWITCH,
  PUNCTUATION_BLUE,
  SPACE,
  ENTER,
}

data class KeyboardKey(
  val id: String,
  val primaryLabel: String,
  val hintLabel: String? = null,
  val secondaryHintTopLeft: String? = null,
  val kind: KeyKind = KeyKind.CHARACTER,
  val familyId: String? = null,
  val vowelSlot: VowelSlot? = null,
  val longPressOptions: List<String> = emptyList(),
  val weight: Float = 1f,
)

data class SplitKeyboardRow(
  val leftKeys: List<KeyboardKey>,
  val rightKeys: List<KeyboardKey>,
) {
  val combinedKeys: List<KeyboardKey>
    get() = leftKeys + rightKeys
}

object KeyboardLayouts {

  fun buildAmharicRows(
    shifted: Boolean,
    activeFamily: FidelFamily?,
    currentMode: KeyboardMode,
  ): List<SplitKeyboardRow> {
    val activeOrDefault = activeFamily ?: EthiopicPhoneticEngine.defaultVowelFamily

    fun consonantKey(
      normalId: String,
      shiftedId: String? = null,
      extraLongPress: List<String> = emptyList(),
    ): KeyboardKey {
      val id = if (shifted && shiftedId != null) shiftedId else normalId
      val fam = EthiopicPhoneticEngine.findFamily(id)
      val popup = (fam.orders + extraLongPress).distinct()
      return KeyboardKey(
        id = "key_$id",
        primaryLabel = fam.baseGlyph,
        hintLabel = fam.hint,
        kind = KeyKind.CONSONANT,
        familyId = fam.id,
        longPressOptions = popup,
        weight = 1f,
      )
    }

    fun vowelKey(slot: VowelSlot): KeyboardKey {
      return KeyboardKey(
        id = "vowel_${slot.name}",
        primaryLabel = activeOrDefault.glyphForSlot(slot),
        hintLabel = slot.hintLabel,
        kind = KeyKind.VOWEL_MODIFIER,
        vowelSlot = slot,
        longPressOptions = activeOrDefault.orders.distinct(),
        weight = 1f,
      )
    }

    fun numKey(num: String, ethiopicNum: String): KeyboardKey = KeyboardKey(
      id = "num_$num",
      primaryLabel = num,
      hintLabel = ethiopicNum,
      kind = KeyKind.CHARACTER,
      longPressOptions = listOf(ethiopicNum, num),
      weight = 1f,
    )

    val row1 = SplitKeyboardRow(
      leftKeys = listOf(
        numKey("1", "፩"),
        numKey("2", "፪"),
        numKey("3", "፫"),
        numKey("4", "፬"),
        numKey("5", "፭"),
      ),
      rightKeys = listOf(
        numKey("6", "፮"),
        numKey("7", "፯"),
        numKey("8", "፰"),
        numKey("9", "፱"),
        numKey("0", "፲"),
      ),
    )

    val row2 = SplitKeyboardRow(
      leftKeys = listOf(
        consonantKey("q", "Q"),
        consonantKey("w", "W"),
        vowelKey(VowelSlot.SIXTH),
        consonantKey("r"),
        consonantKey("t", "T"),
      ),
      rightKeys = listOf(
        consonantKey("y"),
        vowelKey(VowelSlot.SECOND),
        vowelKey(VowelSlot.THIRD),
        vowelKey(VowelSlot.SEVENTH),
        consonantKey("p", "P"),
      ),
    )

    val row3 = SplitKeyboardRow(
      leftKeys = listOf(
        vowelKey(VowelSlot.FOURTH),
        consonantKey("s", "S", listOf("ሠ", "ፀ")),
        consonantKey("d", "D"),
        consonantKey("f"),
        consonantKey("g", "G"),
        consonantKey("h", "H", listOf("ኀ")),
      ),
      rightKeys = listOf(
        consonantKey("j"),
        consonantKey("k", "K"),
        consonantKey("l"),
        vowelKey(VowelSlot.FIFTH),
        vowelKey(VowelSlot.EIGHTH),
      ),
    )

    val row4 = SplitKeyboardRow(
      leftKeys = listOf(
        KeyboardKey(
          id = "shift",
          primaryLabel = "⇧",
          kind = KeyKind.SHIFT,
          weight = 1.45f,
        ),
        consonantKey("z", "Z"),
        consonantKey("x", "X"),
        consonantKey("c", "C"),
        consonantKey("v", "V"),
      ),
      rightKeys = listOf(
        consonantKey("b"),
        consonantKey("n", "N"),
        consonantKey("m"),
        KeyboardKey(
          id = "backspace",
          primaryLabel = "⌫",
          kind = KeyKind.BACKSPACE,
          weight = 1.55f,
        ),
      ),
    )

    val row5 = buildBottomRow(currentMode = currentMode, isAmharicPunctuation = true)

    return listOf(row1, row2, row3, row4, row5)
  }

  fun buildEnglishRows(
    shifted: Boolean,
    currentMode: KeyboardMode,
  ): List<SplitKeyboardRow> {
    fun charKey(ch: String, weight: Float = 1f): KeyboardKey {
      val label = if (shifted) ch.uppercase() else ch.lowercase()
      return KeyboardKey(
        id = "en_$ch",
        primaryLabel = label,
        kind = KeyKind.CHARACTER,
        weight = weight,
      )
    }

    val row1 = SplitKeyboardRow(
      leftKeys = listOf("1", "2", "3", "4", "5").map { charKey(it) },
      rightKeys = listOf("6", "7", "8", "9", "0").map { charKey(it) },
    )

    val row2 = SplitKeyboardRow(
      leftKeys = listOf("q", "w", "e", "r", "t").map { charKey(it) },
      rightKeys = listOf("y", "u", "i", "o", "p").map { charKey(it) },
    )

    val row3 = SplitKeyboardRow(
      leftKeys = listOf("a", "s", "d", "f", "g").map { charKey(it) },
      rightKeys = listOf("h", "j", "k", "l", "'").map { charKey(it) },
    )

    val row4 = SplitKeyboardRow(
      leftKeys = listOf(
        KeyboardKey(id = "shift", primaryLabel = "⇧", kind = KeyKind.SHIFT, weight = 1.45f),
        charKey("z"),
        charKey("x"),
        charKey("c"),
        charKey("v"),
      ),
      rightKeys = listOf(
        charKey("b"),
        charKey("n"),
        charKey("m"),
        KeyboardKey(id = "backspace", primaryLabel = "⌫", kind = KeyKind.BACKSPACE, weight = 1.55f),
      ),
    )

    val row5 = buildBottomRow(currentMode = currentMode, isAmharicPunctuation = false)

    return listOf(row1, row2, row3, row4, row5)
  }

  fun buildSymbolRows(
    secondary: Boolean,
    currentMode: KeyboardMode,
  ): List<SplitKeyboardRow> {
    fun sym(label: String, longPress: List<String> = emptyList()): KeyboardKey = KeyboardKey(
      id = "sym_$label",
      primaryLabel = label,
      kind = KeyKind.CHARACTER,
      longPressOptions = longPress,
      weight = 1f,
    )

    val row1 = if (!secondary) {
      SplitKeyboardRow(
        leftKeys = listOf("፩", "፪", "፫", "፬", "፭").map { sym(it) },
        rightKeys = listOf("፮", "፯", "፰", "፱", "፲").map { sym(it) },
      )
    } else {
      SplitKeyboardRow(
        leftKeys = listOf("፳", "፴", "፵", "፶", "፷").map { sym(it) },
        rightKeys = listOf("፸", "፹", "፺", "፻", "፼").map { sym(it) },
      )
    }

    val row2 = if (!secondary) {
      SplitKeyboardRow(
        leftKeys = listOf("@", "#", "$", "%", "&").map { sym(it) },
        rightKeys = listOf("-", "+", "(", ")", "/").map { sym(it) },
      )
    } else {
      SplitKeyboardRow(
        leftKeys = listOf("~", "`", "|", "•", "√").map { sym(it) },
        rightKeys = listOf("π", "÷", "×", "{", "}").map { sym(it) },
      )
    }

    val row3 = if (!secondary) {
      SplitKeyboardRow(
        leftKeys = listOf("*", "\"", "'", ":", ";").map { sym(it) },
        rightKeys = listOf("!", "?", "፣", "፤", "።").map { sym(it) },
      )
    } else {
      SplitKeyboardRow(
        leftKeys = listOf("€", "£", "¥", "°", "^").map { sym(it) },
        rightKeys = listOf("=", "[", "]", "<", ">").map { sym(it) },
      )
    }

    val row4 = SplitKeyboardRow(
      leftKeys = listOf(
        KeyboardKey(
          id = "sym_page_toggle",
          primaryLabel = if (secondary) "?12" else "=\\<",
          kind = KeyKind.SYMBOLS_TOGGLE,
          weight = 1.45f,
        ),
        sym(if (secondary) "«" else "፥"),
        sym(if (secondary) "»" else "፦"),
        sym(if (secondary) "§" else "፧"),
        sym(if (secondary) "©" else "፠"),
      ),
      rightKeys = listOf(
        sym(if (secondary) "®" else "_"),
        sym(if (secondary) "™" else "\\"),
        sym(if (secondary) "‰" else "፨"),
        KeyboardKey(id = "backspace", primaryLabel = "⌫", kind = KeyKind.BACKSPACE, weight = 1.55f),
      ),
    )

    val row5 = buildBottomRow(currentMode = currentMode, isAmharicPunctuation = !secondary)

    return listOf(row1, row2, row3, row4, row5)
  }

  private fun buildBottomRow(
    currentMode: KeyboardMode,
    isAmharicPunctuation: Boolean,
  ): SplitKeyboardRow {
    val symbolsLabel = when (currentMode) {
      KeyboardMode.SYMBOLS_PRIMARY, KeyboardMode.SYMBOLS_SECONDARY -> "ሀለ"
      else -> "?12"
    }
    val langLabel = when (currentMode) {
      KeyboardMode.AMHARIC -> "ሀለ\nAB"
      KeyboardMode.ENGLISH -> "AB\nሀለ"
      else -> "ሀለ\nAB"
    }
    val spaceTitle = when (currentMode) {
      KeyboardMode.AMHARIC -> "◀  አማርኛ  ▶"
      KeyboardMode.ENGLISH -> "◀  English  ▶"
      KeyboardMode.SYMBOLS_PRIMARY, KeyboardMode.SYMBOLS_SECONDARY -> "◀  ምልክቶች  ▶"
    }

    val leftPunct = if (isAmharicPunctuation) {
      KeyboardKey(
        id = "punct_comma",
        primaryLabel = "፣",
        kind = KeyKind.PUNCTUATION_BLUE,
        longPressOptions = listOf("፣", ",", "፤", "፥", "፦"),
        weight = 1.0f,
      )
    } else {
      KeyboardKey(
        id = "punct_comma",
        primaryLabel = ",",
        kind = KeyKind.PUNCTUATION_BLUE,
        longPressOptions = listOf(",", "፣", ";", ":"),
        weight = 1.0f,
      )
    }

    val rightPunct = if (isAmharicPunctuation) {
      KeyboardKey(
        id = "punct_period",
        primaryLabel = "።",
        secondaryHintTopLeft = "፡",
        kind = KeyKind.PUNCTUATION_BLUE,
        longPressOptions = listOf("።", "፡", "፧", ".", "?", "!"),
        weight = 1.0f,
      )
    } else {
      KeyboardKey(
        id = "punct_period",
        primaryLabel = ".",
        secondaryHintTopLeft = "?",
        kind = KeyKind.PUNCTUATION_BLUE,
        longPressOptions = listOf(".", "።", "?", "!", ","),
        weight = 1.0f,
      )
    }

    return SplitKeyboardRow(
      leftKeys = listOf(
        KeyboardKey(
          id = "symbols_toggle",
          primaryLabel = symbolsLabel,
          kind = KeyKind.SYMBOLS_TOGGLE,
          weight = 1.25f,
        ),
        KeyboardKey(
          id = "language_switch",
          primaryLabel = langLabel,
          secondaryHintTopLeft = "⚙",
          kind = KeyKind.LANGUAGE_SWITCH,
          weight = 1.15f,
        ),
        leftPunct,
        KeyboardKey(
          id = "space_left",
          primaryLabel = spaceTitle,
          hintLabel = "ኑህ ግዕዝ",
          kind = KeyKind.SPACE,
          weight = 2.6f,
        ),
      ),
      rightKeys = listOf(
        KeyboardKey(
          id = "space_right",
          primaryLabel = spaceTitle,
          hintLabel = "ኑህ ግዕዝ",
          kind = KeyKind.SPACE,
          weight = 2.2f,
        ),
        rightPunct,
        KeyboardKey(
          id = "enter",
          primaryLabel = "↵",
          kind = KeyKind.ENTER,
          weight = 1.45f,
        ),
      ),
    )
  }
}
