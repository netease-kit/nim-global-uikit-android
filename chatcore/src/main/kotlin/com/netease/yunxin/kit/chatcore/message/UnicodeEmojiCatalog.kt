package com.netease.yunxin.kit.chatcore.message

/**
 * The only authoritative directory of the Unicode emoticon protocol.
 *
 * The main library and the top shortcut row are two independent pieces of data:
 * - [entries]: 112 main database emoticons (7 columns × 16 rows), maintaining the complete directory of message text and Reaction;
 * - [reactionQuickEntries]: The top shortcut line of the message reply/quick comment panel;
 * - [composerQuickEntries]: The top shortcut row of the bottom input box panel.
 *
 * The current contents of the two shortcut rows are the same, but they are deliberately maintained as independent lists: when subsequent products adjust the shortcut emoticons of the reply panel,
 * There is no need to change the input box panel in conjunction; vice versa.
 *
 * [Entry.wireId] is the identity of the quick comment protocol. It will not be renumbered with the adjustment of the display order or shortcut list after publishing.
 */
object UnicodeEmojiCatalog {
    /** iOS Overseas legacy QuickComment protocol: numeric index 1...112, empty marker. */
    const val SERVER_EXTENSION = ""
    const val WIRE_ID_MIN = 1L
    const val WIRE_ID_MAX = 112L
    const val ENTRY_COUNT = 112

    data class Entry(
        val wireId: Long,
        val unicode: String,
        val canonicalKey: String,
    )

    /** Main library: Arrange strictly according to the natural order of attachment EMOJIS categories. Subsequent additions/adjustments will only be made to the order, and IDs will not be reused. */
    val entries: List<Entry> = listOf(
        Entry(1L, "💯", "1F4AF"),
        Entry(2L, "🎯", "1F3AF"),
        Entry(3L, "👌", "1F44C"),
        Entry(4L, "🤝", "1F91D"),
        Entry(5L, "🙏", "1F64F"),
        Entry(6L, "✌️", "270C-FE0F"),
        Entry(7L, "🤙", "1F919"),
        Entry(8L, "🤞", "1F91E"),
        Entry(9L, "💪", "1F4AA"),
        Entry(10L, "👋", "1F44B"),
        Entry(11L, "✋", "270B"),
        Entry(12L, "🖐️", "1F590-FE0F"),
        Entry(13L, "🙌", "1F64C"),
        Entry(14L, "🤲", "1F932"),
        Entry(15L, "🫶", "1FAF6"),
        Entry(16L, "🫰", "1FAF0"),
        Entry(17L, "👉", "1F449"),
        Entry(18L, "👈", "1F448"),
        Entry(19L, "👍", "1F44D"),
        Entry(20L, "👏", "1F44F"),
        Entry(21L, "✅", "2705"),
        Entry(22L, "❌", "274C"),
        Entry(23L, "👀", "1F440"),
        Entry(24L, "💬", "1F4AC"),
        Entry(25L, "🥇", "1F947"),
        Entry(26L, "🏆", "1F3C6"),
        Entry(27L, "😍", "1F60D"),
        Entry(28L, "😘", "1F618"),
        Entry(29L, "😎", "1F60E"),
        Entry(30L, "🤔", "1F914"),
        Entry(31L, "😅", "1F605"),
        Entry(32L, "😭", "1F62D"),
        Entry(33L, "😡", "1F621"),
        Entry(34L, "🥰", "1F970"),
        Entry(35L, "😇", "1F607"),
        Entry(36L, "🤩", "1F929"),
        Entry(37L, "😋", "1F60B"),
        Entry(38L, "😜", "1F61C"),
        Entry(39L, "🙄", "1F644"),
        Entry(40L, "😱", "1F631"),
        Entry(41L, "😴", "1F634"),
        Entry(42L, "🤗", "1F917"),
        Entry(43L, "😏", "1F60F"),
        Entry(44L, "😢", "1F622"),
        Entry(45L, "😤", "1F624"),
        Entry(46L, "🤯", "1F92F"),
        Entry(47L, "😳", "1F633"),
        Entry(48L, "🥳", "1F973"),
        Entry(49L, "😬", "1F62C"),
        Entry(50L, "🤓", "1F913"),
        Entry(51L, "😈", "1F608"),
        Entry(52L, "💀", "1F480"),
        Entry(53L, "🤡", "1F921"),
        Entry(54L, "👻", "1F47B"),
        Entry(55L, "🤖", "1F916"),
        Entry(56L, "😺", "1F63A"),
        Entry(57L, "😸", "1F638"),
        Entry(58L, "😹", "1F639"),
        Entry(59L, "😻", "1F63B"),
        Entry(60L, "😼", "1F63C"),
        Entry(61L, "😽", "1F63D"),
        Entry(62L, "🙀", "1F640"),
        Entry(63L, "😿", "1F63F"),
        Entry(64L, "😾", "1F63E"),
        Entry(65L, "❤️", "2764-FE0F"),
        Entry(66L, "🧡", "1F9E1"),
        Entry(67L, "💛", "1F49B"),
        Entry(68L, "💚", "1F49A"),
        Entry(69L, "💙", "1F499"),
        Entry(70L, "💜", "1F49C"),
        Entry(71L, "🖤", "1F5A4"),
        Entry(72L, "🤍", "1F90D"),
        Entry(73L, "💔", "1F494"),
        Entry(74L, "💖", "1F496"),
        Entry(75L, "💗", "1F497"),
        Entry(76L, "💓", "1F493"),
        Entry(77L, "💞", "1F49E"),
        Entry(78L, "💕", "1F495"),
        Entry(79L, "❣️", "2763-FE0F"),
        Entry(80L, "💘", "1F498"),
        Entry(81L, "💝", "1F49D"),
        Entry(82L, "💟", "1F49F"),
        Entry(83L, "🐶", "1F436"),
        Entry(84L, "🐱", "1F431"),
        Entry(85L, "🐭", "1F42D"),
        Entry(86L, "🐹", "1F439"),
        Entry(87L, "🐰", "1F430"),
        Entry(88L, "🦊", "1F98A"),
        Entry(89L, "🐻", "1F43B"),
        Entry(90L, "🐼", "1F43C"),
        Entry(91L, "🐨", "1F428"),
        Entry(92L, "🐯", "1F42F"),
        Entry(93L, "🦁", "1F981"),
        Entry(94L, "🐮", "1F42E"),
        Entry(95L, "🐷", "1F437"),
        Entry(96L, "🐸", "1F438"),
        Entry(97L, "🐵", "1F435"),
        Entry(98L, "🐔", "1F414"),
        Entry(99L, "🐧", "1F427"),
        Entry(100L, "🐦", "1F426"),
        Entry(101L, "🦄", "1F984"),
        Entry(102L, "🐝", "1F41D"),
        Entry(103L, "🐙", "1F419"),
        Entry(104L, "🦀", "1F980"),
        Entry(105L, "🌞", "1F31E"),
        Entry(106L, "⭐", "2B50"),
        Entry(107L, "🌟", "1F31F"),
        Entry(108L, "✨", "2728"),
        Entry(109L, "⚡", "26A1"),
        Entry(110L, "🔥", "1F525"),
        Entry(111L, "🌈", "1F308"),
        Entry(112L, "🌸", "1F338"),
    )

    /**
     * Shortcut row at the top of the message reply/quick comment panel.
     *
     * Initial attachment FAV order; independent of [composerQuickEntries], can be adjusted separately later.
     * These 7 items still exist in the original category position of [entries] and will not be deleted or prepended.
     */
    val reactionQuickEntries: List<Entry> = listOf("👌", "🙏", "💯", "✅", "❤️", "👍", "👏")
        .map { unicode -> entries.first { it.unicode == unicode } }

    /**
     * Expression classification.
     *
     * `label` is the name used for UI display. chatcore does not depend on `R.string`, so only put it here
     * Stable category id; the copy is mapped by resource by the UI layer (the current expression panel does not display the category copy).
     */
    enum class Category(val key: String) {
        GESTURE("gesture"),
        CONFIRM("confirm"),
        SMILE("smile"),
        HEART("heart"),
        ANIMAL("animal"),
        NATURE("nature"),
    }

    data class CategoryEntries(
        val category: Category,
        val entries: List<Entry>,
    )

    /** The main grid is divided according to attachment categories; the shortcut rows are independent and do not belong to category filtering. */
    val categories: List<CategoryEntries> = listOf(
        CategoryEntries(Category.GESTURE, entriesOf(0, 20)),
        CategoryEntries(Category.CONFIRM, entriesOf(20, 26)),
        CategoryEntries(Category.SMILE, entriesOf(26, 64)),
        CategoryEntries(Category.HEART, entriesOf(64, 82)),
        CategoryEntries(Category.ANIMAL, entriesOf(82, 104)),
        CategoryEntries(Category.NATURE, entriesOf(104, 112)),
    )

    fun entriesInCategory(category: Category): List<Entry> =
        categories.first { it.category == category }.entries

    private fun entriesOf(fromIndex: Int, toIndexExclusive: Int): List<Entry> =
        entries.subList(fromIndex, toIndexExclusive)

    /**
     * Shortcut row at the top of the bottom input box panel.
     *
     * The initial content is also the attachment FAV, but is maintained as an independent list; when subsequent products adjust the shortcut expressions of this panel
     * Do not modify [reactionQuickEntries].
     */
    val composerQuickEntries: List<Entry> = listOf("👌", "🙏", "💯", "✅", "❤️", "👍", "👏")
        .map { unicode -> entries.first { it.unicode == unicode } }

    /** Compatible with old calls: Default quick comment directory (main reply panel). */
    val quickEntries: List<Entry> get() = reactionQuickEntries

    private val byId: Map<Long, Entry> by lazy { entries.associateBy { it.wireId } }
    private val byUnicode: Map<String, Entry> by lazy { entries.associateBy { it.unicode } }

    fun byWireId(wireId: Long): Entry? = byId[wireId]

    fun byUnicode(unicode: String): Entry? = byUnicode[unicode]

    fun isValidWireId(wireId: Long): Boolean = byId.containsKey(wireId)

    /** A one-time frozen wireId mapping in attachment order; used for generation and cross-end consistency checks. */
    fun byCanonicalKey(key: String): Entry? = entries.firstOrNull { it.canonicalKey == key }

    /** Only accepted IDs within a limited, integer, candidate Int32 namespace that are published. */
    fun resolveWireId(value: Double): Entry? {
        // Do a safe integer range check first, and then convert to Long to avoid silent truncation in case of extreme Double overflow.
        if (!value.isFinite() || value % 1.0 != 0.0) return null
        if (kotlin.math.abs(value) > MAX_SAFE_INTEGER.toDouble()) return null
        if (value < Int.MIN_VALUE.toDouble() || value > Int.MAX_VALUE.toDouble()) return null
        val id = value.toLong()
        if (value != id.toDouble()) return null
        return byWireId(id)
    }

    private const val MAX_SAFE_INTEGER = 9_007_199_254_740_991L
}
