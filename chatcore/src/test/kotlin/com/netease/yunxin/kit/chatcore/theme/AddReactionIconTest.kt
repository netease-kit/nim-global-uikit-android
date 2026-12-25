package com.netease.yunxin.kit.chatcore.theme

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import com.netease.yunxin.kit.chatcore.theme.token.CommonTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Geometry locking of the "Quickly Add Expression" icon (`Frame.svg`).
 *
 * ## Why do we need this test?
 *
 * This icon has undergone a **rework**: the first version was based on the design draft bounding box using `Canvas`
 * Derived approximate shape (φ15 ring + straight line + quadratic Bezier),
 * The curve control points are calculated by myself, and there are bound to be deviations from the real ones. They are not visible to the naked eye but will be revealed when zooming/large screens.
 *
 * The user later exported the original `Frame.svg` and nailed its geometric features here.
 * This prevents someone from going back when they "conveniently optimize" it into a circle + a straight line in the future.
 *
 * ## Use geometric assertions instead of comparing source text
 *
 * Comparing the `d` string can only prove "the file has not changed", but cannot prove "the drawn shape is correct".
 * Here we take the expanded `PathNode` of `ImageVector` and directly calculate the number of bounding boxes and vertices.
 */
class AddReactionIconTest {

    private val icon: ImageVector = CommonTokens.icons.menu.addReaction.light

    /** Expand into a single PathNode list (the icon has only one path, the first element of `root` is VectorPath). */
    private fun nodes(): List<PathNode> {
        val path = icon.root.first() as VectorPath
        return path.pathData
    }

    @Test
    fun `视口是 18 乘 18，与设计稿一致`() {
        assertEquals("viewportWidth", 18f, icon.viewportWidth, 0.01f)
        assertEquals("viewportHeight", 18f, icon.viewportHeight, 0.01f)
        assertEquals("只有一条 path", 1, icon.root.size)
    }

    @Test
    fun `图形包围盒与设计稿一致`() {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        fun acc(x: Float, y: Float) {
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)
        }

        nodes().forEach { n ->
            when (n) {
                is PathNode.MoveTo -> acc(n.x, n.y)
                is PathNode.LineTo -> acc(n.x, n.y)
                is PathNode.CurveTo -> {
                    acc(n.x1, n.y1); acc(n.x2, n.y2); acc(n.x3, n.y3)
                }
                is PathNode.QuadTo -> {
                    acc(n.x1, n.y1); acc(n.x2, n.y2)
                }
                else -> Unit
            }
        }

        // Actual extreme value of design draft `Frame.svg` (statistics after all 6 paths are baked and transformed):
        // x[0.580, 17.402]、y[0.599, 17.421]
        //
        // ⚠️ The upper edge is 0.599, not 0.75 at the tip of the plus sign: both ends of the ring gap (9.855, 2.304),
        // The west control point y=0.599 of (10.694,1.655) is the highest point in the whole map.
        // I wrote the first version as "plus sign upper edge 0.75" and was corrected by testing.
        assertEquals("左缘", 0.58f, minX, 0.02f)
        assertEquals("右缘", 17.40f, maxX, 0.02f)
        assertEquals("上缘", 0.60f, minY, 0.02f)
        assertEquals("下缘", 17.42f, maxY, 0.02f)
    }

    @Test
    fun `是曲线轮廓而不是圆加直线`() {
        val curves = nodes().count { it is PathNode.CurveTo }
        val lines = nodes().count { it is PathNode.LineTo }

        // The actual number of measured segments in each path of the genuine file (the converter counts each segment one by one):
        //   0 circle curve 20 / line 36
        //   3 mouth curve 12 / line 20
        //   1·2·4·5 Eyes and Plus Signs each curve 4 / line 10
        // Total curve 48, line 96.
        //
        // The first version is `drawCircle + drawLine + quadraticBezierTo`,
        // The radius of the ring and the control points of the mouth are all derived from the bounding box - they are not visible to the naked eye, and there will be deviations in scaling.
        assertEquals("曲线段数应与真件一致", 48, curves)
        assertEquals("直线段数应与真件一致", 96, lines)
    }

    @Test
    fun `加号是独立的一段小环而不是贯穿全图的十字`() {
        // In the original document, the plus sign is 4.5 in length both horizontally and vertically, crossing at (14.25, 3.75).
        // In the first version, the horizontal line drawn as 12→16.5 happened to be correct, but the vertical line drawn as 1.5→6 was missing 0.75.
        // Here we use "There are vertices in the upper right corner area" for rough inspection to prevent the entire block from being lost.
        val topRight = nodes().any { n ->
            when (n) {
                is PathNode.MoveTo -> n.x > 13f && n.y < 4f
                is PathNode.LineTo -> n.x > 13f && n.y < 4f
                is PathNode.CurveTo -> n.x3 > 13f && n.y3 < 4f
                else -> false
            }
        }
        assertTrue("右上角应存在加号的顶点", topRight)
    }
}
