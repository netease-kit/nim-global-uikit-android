package com.netease.yunxin.kit.chatcore.message

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A test of image group merging rules.
 *
 * ## Why must there be testing in this area?
 *
 * There are four conditions for the determination of "combining consecutive pictures into a group", and they must be combined with existing
 * "Fan grouping" and "time separation" are established at the same time, and they cannot fight each other.
 * Once a mistake is made, the interface will appear as "images are rendered repeatedly" or "the entire group disappears".
 * It’s difficult to locate the screenshot by looking at it with your eyes.
 */
class MessageImageRunTest {

    private val now = 1_700_000_000_000L
    private val patterns = MessageTimeFormatter.Patterns(
        formatYear = "yy/MM/dd HH:mm",
        formatOtherDay = "MM/dd HH:mm",
    )

    private fun image(
        id: String,
        sender: String = "user-a",
        isSelf: Boolean = false,
        time: Long = now,
    ): NIMessage = build(
        id = id,
        sender = sender,
        isSelf = isSelf,
        time = time,
        content = Content.Image(url = "https://x/$id.jpg", path = "", width = 200, height = 150),
    )

    private fun text(
        id: String,
        sender: String = "user-a",
        isSelf: Boolean = false,
        time: Long = now,
    ): NIMessage = build(
        id = id,
        sender = sender,
        isSelf = isSelf,
        time = time,
        content = Content.Text("hello-$id"),
    )

    private fun build(
        id: String,
        sender: String,
        isSelf: Boolean,
        time: Long,
        content: Content,
    ): NIMessage = NIMessage(
        key = id,
        messageClientId = id,
        messageServerId = id,
        conversationId = "conv-1|2|user-b",
        conversationType = ConversationType.P2P,
        senderId = sender,
        senderName = sender,
        senderAvatar = "",
        createTime = time,
        isSelf = isSelf,
        status = MessageStatus.SUCCESS,
        progress = 100,
        content = content,
    )

    private fun groupOf(vararg messages: NIMessage): List<MessageGrouper.ListItem.Message> =
        MessageGrouper.group(
            messages = messages.toList(),
            now = now,
            locale = Locale.SIMPLIFIED_CHINESE,
            patterns = patterns,
        ).filterIsInstance<MessageGrouper.ListItem.Message>()

    @Test
    fun threeConsecutiveImagesFormOneRun() {
        val items = groupOf(image("a"), image("b"), image("c"))

        assertEquals(3, items.size)
        // Only the tail of the group renders the entire group
        assertEquals(3, items.last().imageRun.size)
        assertTrue("组尾要标记出来", items.last().isImageRunTail)
        // The first two are continuations and are rendered empty.
        assertTrue(items[0].isContinuation)
        assertTrue(items[1].isContinuation)
        assertFalse(items[0].isImageRunTail)
        assertFalse(items[1].isImageRunTail)
    }

    @Test
    fun singleImageFormsRunOfOne() {
        val items = groupOf(image("a"))

        assertEquals(1, items.size)
        assertFalse("单张图片不是延续", items[0].isContinuation)
        assertTrue(items[0].isImageRunTail)
        assertEquals(1, items[0].imageRun.size)
    }

    @Test
    fun textBetweenImagesBreaksTheRun() {
        // Image A → Text → Image B: Must be split into two independent groups
        val items = groupOf(image("a"), text("t"), image("b"))

        assertEquals(3, items.size)
        // Both images are "group tails" and each renders a single image.
        assertTrue(items[0].isImageRunTail)
        assertEquals(1, items[0].imageRun.size)
        assertTrue(items[2].isImageRunTail)
        assertEquals(1, items[2].imageRun.size)
        assertFalse(items[2].isContinuation)
    }

    @Test
    fun differentSenderBreaksTheRun() {
        // Send two in a row, and the other party inserts one (different sender) → cannot be combined
        val items = groupOf(
            image("a", sender = "me", isSelf = true),
            image("b", sender = "user-a", isSelf = false),
        )

        assertEquals(1, items[0].imageRun.size)
        assertEquals(1, items[1].imageRun.size)
        assertFalse(items[1].isContinuation)
    }

    @Test
    fun sameSenderButFarApartInTimeBreaksTheRun() {
        // Same person but more than 5 minutes apart → not merged (maybe two rounds of conversations)
        val items = groupOf(
            image("a", time = now),
            image("b", time = now + 6 * 60 * 1000L),
        )

        assertEquals(1, items[0].imageRun.size)
        assertEquals(1, items[1].imageRun.size)
        assertFalse(items[1].isContinuation)
    }

    @Test
    fun exactlyFiveMinutesStillMerges() {
        // The threshold judgment is `<=`. Exactly 5 minutes are still considered the same group (consistent with the fan grouping)
        val items = groupOf(
            image("a", time = now),
            image("b", time = now + 5 * 60 * 1000L),
        )

        // A merge has occurred: the last line in the group carries 2 images
        assertEquals(2, items[1].imageRun.size)
        // The end of the group is responsible for rendering, so isContinuation = false
        assertTrue("组尾要自己渲染整组", items[1].isImageRunTail)
        assertFalse(items[1].isContinuation)
    }

    @Test
    fun runOfNineKeepsAllNineForTailCounter() {
        // The UI only renders 3 images, but the data layer must retain all 9 images - the "+6" corner mark is calculated based on this
        val list = (1..9).map { image("img$it") }
        val items = groupOf(*list.toTypedArray())

        assertEquals(9, items.last().imageRun.size)
        assertTrue(items.take(8).all { it.isContinuation })
        assertTrue(items.last().isImageRunTail)
    }

    @Test
    fun allItemsKeepUniqueKeys() {
        // Key constraint: The continuation bar cannot be deleted from the list, otherwise the key,
        // The scroll position and read status will be misaligned
        val items = groupOf(image("a"), image("b"), text("t"), image("c"))

        val keys = items.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }
}
