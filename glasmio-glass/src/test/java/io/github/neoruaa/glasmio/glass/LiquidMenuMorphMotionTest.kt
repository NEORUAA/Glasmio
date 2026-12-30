package io.github.neoruaa.glasmio.glass

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.hypot
import kotlin.math.ceil
import kotlin.math.atan2

class LiquidMenuMorphMotionTest {
    private val source = Rect(676f, 183f, 996f, 321f)
    private val destination = Rect(242f, 185f, 996f, 687f)

    @Test
    fun widerButtonCanBeTheLargerLayerEvenWhenItIsShorterThanTheMenu() {
        val button = Rect(45f, 8f, 383f, 56f)
        val menu = Rect(21f, 8f, 245f, 62f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 26f)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        // UIKit uses the absorb branch for a 338 x 48 button and 224 x 54 list.
        motion.advanceBy(.055833f)
        val frame = motion.frame
        assertRectEquals(Rect(Offset(68.1544f, -9.2793f), Size(283.3348f, 82.5585f)),
            requireNotNull(frame.sourceLobe), .02f)
        assertRectEquals(Rect(Offset(183.9915f, 22.2469f), Size(31.814f, 20.5508f)), frame.bounds, .02f)
        assertEquals(.174093f, frame.contentProgress, .0001f)
        assertEquals(19.3384f, frame.lensHeight, .005f)
        assertEquals(-2.8211f, frame.lensAmount, .005f)
        motion.retarget(false)
        assertEquals(frame, motion.frame)
        motion.advanceBy(.02f)
        motion.retarget(true)
        motion.advanceBy(2f)
        assertRectEquals(menu, motion.frame.bounds)
        assertRectEquals(Rect(178f, 20f, 202f, 44f), requireNotNull(motion.frame.sourceLobe))
        motion.retarget(false)
        motion.advanceBy(.09375f)
        val returning = motion.frame
        assertRectEquals(Rect(Offset(169.2876f, 17.5815f), Size(52.1234f, 30.2186f)), returning.bounds, .05f)
        assertRectEquals(Rect(Offset(99.9029f, -19.6982f), Size(208.3796f, 103.3964f)),
            requireNotNull(returning.sourceLobe), .05f)
        motion.advanceBy(2f)
        assertRectEquals(button, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun equalAreaReusesTheVisiblePortalOnlyWhenInterrupted() {
        val button = Rect(95f, 78f, 383f, 120f)
        val menu = Rect(46f, 8f, 270f, 62f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 26f)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(.66f)
        val active = motion.menuViewport
        motion.retarget(false)
        assertRectEquals(active, motion.menuViewport)
        motion.advanceBy(.075f)
        // A live transaction shares the restoring portal across the two foregrounds.
        assertRectEquals(Rect(Offset(59.4833f, 21.7442f), Size(241.5585f, 50.7035f)), motion.menuViewport, .2f)
        assertRectEquals(Rect(Offset(192.8177f, 48.9683f), Size(21.2996f, 21.297f)), motion.frame.bounds, .2f)
        val live = motion.menuViewport
        motion.retarget(true)
        assertRectEquals(live, motion.menuViewport)
        motion.retarget(false)
        assertRectEquals(live, motion.menuViewport)
        motion.advanceBy(2f)
        assertRectEquals(Rect(228.5f, 88.5f, 249.5f, 109.5f), motion.frame.bounds)
        assertRectEquals(button, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun interruptedEqualAreaTransferKeepsTheRetiringButtonOnItsOriginalLayer() {
        val button = Rect(95f, 18f, 383f, 60f)
        val menu = Rect(46f, 8f, 270f, 62f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 26f, 1f, button, sourceHasGlassBackground = false)
        motion.retarget(true)
        motion.advanceBy(.054565f)
        val before = motion.frame
        val oldButton = motion.buttonForeground(button.size)
        motion.retarget(false)
        assertEquals(before, motion.frame)
        val first = requireNotNull(motion.buttonForeground(button.size).previous)
        assertRectEquals(oldButton.viewport, first.viewport)
        assertEquals(oldButton.opacity, first.opacity, .0001f)
        motion.advanceBy(.05f)
        val returning = motion.buttonForeground(button.size)
        val retiring = requireNotNull(returning.previous)
        // Three live portals from the same display refresh on 26C62.
        assertEquals(.565870f, retiring.opacity, .0001f)
        assertEquals(.145422f, returning.opacity, .0001f)
        assertEquals(.288707f, motion.menuForeground(menu.size).opacity, .0001f)
        assertEquals(167.3706f, retiring.viewport.width / motion.frame.sourceZoom, .01f)
        assertEquals(78.9196f, returning.viewport.width / motion.frame.sourceZoom, .01f)
        motion.advanceBy(2f)
        assertNull(motion.buttonForeground(button.size).previous)
    }

    @Test
    fun equalAreaDismissalAfterRestCreatesTwoNewPortals() {
        val source = Rect(95f, 18f, 383f, 60f)
        val menu = Rect(46f, 8f, 270f, 62f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, menu, 26f, 1f, source, sourceHasGlassBackground = false)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        assertRectEquals(menu, motion.menuViewport)
        assertEquals(10.5f, requireNotNull(motion.buttonViewport).width, .001f)
        motion.advanceBy(.026648f)
        assertRectEquals(Rect(Offset(54.8681f, 18.2797f), Size(214.1358f, 59.5189f)), motion.menuViewport, .01f)
        assertRectEquals(Rect(Offset(212.2445f, 31.7549f), Size(15.4547f, 12.0307f)),
            requireNotNull(motion.buttonViewport), .01f)
    }

    @Test
    fun dismissingTheStackUsesTheVisibleRootAndLeavesTheReturningButtonUnscaled() {
        val plate = Rect(254f, 20f, 298f, 64f)
        val root = Rect(105.5f, 8f, 329.5f, 214f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(plate, root, 26f)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.adoptMenuTransform(.9409f, Offset(1f, 0f), 0f)
        motion.retarget(false)
        assertRectEquals(Rect(Offset(118.7384f, 8f), Size(210.7616f, 193.8254f)), motion.frame.bounds)
        assertEquals(11f, requireNotNull(motion.frame.sourceLobe).width, .001f)
        motion.advanceBy(2f)
        assertRectEquals(plate, requireNotNull(motion.frame.sourceLobe))
        assertEquals(22f, motion.frame.bounds.width, .001f)
    }

    @Test
    fun shortMenuMatchesBothUIKitPresentationLayersOnEjectAndAbsorb() {
        // 26C62, _UIContextMenuLiquidMorphPresentationAnimation. These are the
        // two CASDFElementLayer frames in points, including their local kicks.
        val motion = LiquidMenuMorphMotion().apply {
            initialize(Rect(303f, 155f, 383f, 199f), Rect(150f, 8f, 374f, 138f), 26f)
            setDestinationAnchorY(0f)
            retarget(true)
            advanceBy(.05372237f)
        }
        val open = motion.frame
        assertRectEquals(Rect(Offset(280.5534f, 122.5456f), Size(79.1001f, 69.7171f)), open.bounds, .02f)
        assertRectEquals(Rect(Offset(312.5988f, 147.2265f), Size(49.4955f, 34.6718f)),
            requireNotNull(open.sourceLobe), .02f)
        assertEquals(19.06266f, open.smoothing, .01f)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.075f)
        val close = motion.frame
        assertRectEquals(Rect(Offset(199.995f, 68.4711f), Size(168.5084f, 117.2188f)), close.bounds, .2f)
        assertRectEquals(Rect(Offset(316.2059f, 132.5477f), Size(24.5754f, 20.0655f)),
            requireNotNull(close.sourceLobe), .02f)
    }

    @Test
    fun nativeElementCornersStayCircularWhenTheMenuAspectRatioChanges() {
        // A 148 pt glass button opening a short menu and a 44 pt plain button
        // opening a tall menu in the same UIKit presentation container.
        fun frame(button: Rect, menu: Rect, seconds: Float) = LiquidMenuMorphMotion().apply {
            initialize(button, menu, 26f)
            setDestinationAnchorY(0f)
            retarget(true)
            advanceBy(seconds)
        }.frame
        val wide = frame(Rect(235f, 567f, 383f, 611f), Rect(116f, 160f, 340f, 290f), .05143162f)
        val tall = frame(Rect(339f, 155f, 383f, 199f), Rect(168f, 8f, 392f, 366f), .05814315f)
        assertRectEquals(Rect(Offset(249.8118f, 468.1204f), Size(75.4836f, 67.0967f)), wide.bounds, .02f)
        assertRectEquals(Rect(Offset(295.0268f, 153.3911f), Size(80.5129f, 95.8045f)), tall.bounds, .02f)
        assertEquals(33.5483f, wide.radiusX, .01f)
        assertEquals(40.2564f, tall.radiusY, .01f)
        assertEquals(wide.radiusX, wide.radiusY, .001f)
        assertEquals(tall.radiusX, tall.radiusY, .001f)
    }

    @Test
    fun menuFlexRetargetAddsVelocityOnlyForChangesInDestination() {
        val spring = LiquidMenuSpring()
        val tracking = LiquidMenuSpringSpec(0.5f, 0.15f)
        val release = LiquidMenuSpringSpec(0.5f, 0.60f)
        spring.reset(2.5f)
        spring.target(0f, release, 0.016f)
        assertEquals(-4.38649f, spring.velocity, 0.0001f)
        spring.advance(0.016f)
        val position = spring.value
        val velocity = spring.velocity
        spring.target(0f, release, 0.016f)
        assertEquals(velocity, spring.velocity, 0f)
        spring.target(2.5f, tracking, 0.016f)
        assertEquals(position, spring.value, 0f)
        assertEquals(velocity + 70.18385f, spring.velocity, 0.001f)
    }

    @Test
    fun nonCoaxialReactionFieldKeepsItsLobesAndDetachedDotsWithoutFillingTheAllocation() {
        val pillHeight = 64.24f
        val emoji = Offset(240f, pillHeight + 14.3f)
        val medium = emoji + Offset(23.584f * cos(Math.toRadians(124.0)).toFloat(),
            23.584f * sin(Math.toRadians(124.0)).toFloat())
        val small = medium + Offset(14.96f * cos(Math.toRadians(127.0)).toFloat(),
            14.96f * sin(Math.toRadians(127.0)).toFloat())
        // The dot radii differ, so their center midpoint still lies inside the medium dot.
        val tailAxis = (small - medium) / 14.96f
        val mediumEdge = medium + tailAxis * 7.92f
        val smallEdge = small - tailAxis * 3.96f
        val gapCenter = (mediumEdge + smallEdge) * .5f
        assertEquals("The native detached-dot edge gap is preserved", 3.08f, (smallEdge - mediumEdge).getDistance(), .001f)
        fun circle(center: Offset, radius: Float): LiquidContactCapsule {
            val bounds = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
            return LiquidContactCapsule(bounds.size, bounds)
        }
        val pill = Rect(0f, 0f, 360f, pillHeight)
        val shape = NavigationGlassUnionShape(RectangleShape, listOf(
            LiquidContactCapsule(pill.size, pill), circle(emoji, 22f),
            circle(medium, 7.92f), circle(small, 3.96f),
        ), 1.66f, pillHeight)
        for (point in listOf(pill.center, emoji, medium, small)) {
            assertTrue("Every noncoaxial lobe retains material at $point", shape.field(point.x, point.y)[0] < 0f)
        }
        for (point in listOf(Offset(20f, 90f), Offset(340f, 90f), Offset(2f, 2f), gapCenter)) {
            assertTrue("The 114pt allocation and detached-dot gap stay empty at $point", shape.field(point.x, point.y)[0] > 0f)
        }
        assertEquals("Optical depth follows the pill, excluding the tail allocation", pillHeight, shape.minimumDimension, 0f)
    }

    @Test
    fun parallelEnvelopesContractBeforeTheyFormTheMenu() {
        val motion = motion()
        assertFalse(motion.isExpandedSettled)
        motion.retarget(true)
        motion.advanceBy(0.05f)
        assertFalse(motion.isExpandedSettled)
        val early = motion.frame
        val lobe = requireNotNull(early.sourceLobe)
        assertTrue("The fused source contracts rather than detaching", lobe.width < source.width * 0.75f)
        assertTrue("The incoming menu starts as a rounded droplet", early.radiusX > early.bounds.width * 0.3f)
        assertTrue("The optical field joins both lobes", early.smoothing > 0f)
        assertTrue("The physical kick bends the path downward", early.bounds.center.y > source.center.y + 40f)
        motion.advanceBy(3f)
        assertTrue(motion.isExpandedSettled)
        assertRectEquals(destination, motion.frame.bounds)
        assertEquals(102f, motion.frame.radiusX, 0.001f)
        assertEquals(102f, motion.frame.radiusY, 0.001f)
        assertEquals(0f, motion.frame.smoothing, 0.001f)
        assertEquals(1f, motion.frame.contentProgress, 0.001f)
    }

    @Test
    fun leftToolbarMenusOpenFromTheSameTriggerPositionThroughDifferentPressedSurfaces() {
        val button = Rect(16f, 72f, 60f, 116f)
        val pressedBack = Rect(8f, 64f, 68f, 124f)
        val pressedMoreGroup = Rect(12f, 68f, 116f, 120f)
        val menu = Rect(20f, button.top, 20f + 238f, button.top + 152f)
        val back = LiquidMenuMorphMotion().apply {
            initialize(pressedBack, menu, 34f, through = button)
        }
        val more = LiquidMenuMorphMotion().apply {
            initialize(pressedMoreGroup, menu, 34f, through = button)
        }
        assertRectEquals(pressedBack, requireNotNull(back.frame.sourceLobe))
        assertRectEquals(pressedMoreGroup, requireNotNull(more.frame.sourceLobe))
        val openingCenter = back.frame.bounds.center
        back.retarget(true)
        more.retarget(true)
        repeat(24) {
            assertRectEquals(more.frame.bounds, back.frame.bounds)
            back.advanceBy(1f / 60f)
            more.advanceBy(1f / 60f)
        }
        assertTrue(back.frame.bounds.center.x > openingCenter.x && back.frame.bounds.center.y > openingCenter.y)
        back.advanceBy(2f)
        assertRectEquals(menu, back.frame.bounds)
    }

    @Test
    fun overroundedOpeningFramesKeepRoundEndsOnEitherAxis() {
        for ((height, density, above) in listOf(Triple(152f, 1f, false), Triple(372f, 2.625f, true))) {
            val top = if (above) 444f - height else 400f
            val anchor = Rect(174f * density, 400f * density, 238f * density, 444f * density)
            val target = Rect(0f, top * density, 238f * density, (top + height) * density)
            val motion = LiquidMenuMorphMotion().apply {
                initialize(anchor, target, 34f * density, density)
                setOpeningDirection(above)
                retarget(true)
            }
            repeat(7) {
                motion.advanceBy(.01f)
                val frame = motion.frame
                val radius = frame.bounds.size.minDimension * 0.5f
                assertEquals(radius, frame.radiusX, .001f)
                assertEquals(radius, frame.radiusY, .001f)
                val skin = LiquidMenuContour(frame.bounds, Offset(frame.radiusX, frame.radiusY), null, Offset.Zero, 0f)
                // The continuous corner sampler can deviate from a geometric arc.
                // Check its rendered edge against the field on both axes.
                val edge = skin.sampleBoundary(frame.bounds.size)
                for (index in edge.indices step 2) {
                    val point = Offset(edge[index], edge[index + 1])
                    assertEquals("Clip at $point", 0f, skin.rawDistance(point), 1f / 32f)
                }
            }
        }
    }

    @Test
    fun tallMenuRevealsRowsAtTheirWidthScaleFromTheTopOfThePanel() {
        // 26C62, 224 x 510 list. The content layer retains its full height
        // while the transform layer is only 344.5091 pt high.
        val menu = Size(224f, 510f)
        val target = Rect(Offset(168f, 8f), menu)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(Rect(339f, 8f, 383f, 52f), target, 26f)
        motion.retarget(true)
        motion.advanceBy(.0713322f)
        val content = motion.menuForeground(menu)
        assertEquals(99.976f, content.viewport.width / motion.frame.contentZoom, .001f)
        assertEquals(153.7619f, content.viewport.height / motion.frame.contentZoom, .001f)
        assertEquals(content.viewport.width, menu.width * content.scale, .001f)
        assertTrue(menu.height * content.scale > content.viewport.height)
        motion.advanceBy(2f)
        assertRectEquals(target, motion.menuForeground(menu).viewport)
        assertEquals(1f, motion.menuForeground(menu).scale, .0001f)
    }

    @Test
    fun plainIconAndMenuKeepTheirOwnClipsThroughoutTheReturn() {
        val icon = Rect(347f, 18f, 383f, 48f)
        val menu = Rect(170f, 8f, 394f, 100f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(icon, menu, 26f, 1f, icon, sourceHasGlassBackground = false)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.08125f)
        val list = motion.menuForeground(menu.size)
        val button = motion.buttonForeground(icon.size)
        val zoom = motion.frame.contentZoom
        // The list extends beyond its clip. A new button portal starts at its preview aspect.
        assertEquals(159.5039f, list.viewport.width / zoom, .01f)
        assertEquals(230.1192f, menu.width * list.scale / zoom, .01f)
        assertEquals(94.5132f, menu.height * list.scale / zoom, .01f)
        assertEquals(15.3348f, button.viewport.width / zoom, .01f)
        assertEquals(15.3348f, icon.width * button.scale / zoom, .01f)
        assertEquals(14.4434f, button.viewport.height / zoom, .01f)
        assertFalse(list.continuous)
        assertTrue(button.continuous)
        assertEquals(motion.frame.radiusX, list.radius / zoom, .001f)
        assertEquals(motion.frame.sourceRadiusX, button.radius / zoom, .001f)
    }

    @Test
    fun plainButtonChangesAxisWithTheEjectCorrection() {
        val source = Rect(329f, 28f, 383f, 64f)
        val menu = Rect(163f, 8f, 387f, 138f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, menu, 26f, 1f, source, sourceHasGlassBackground = false)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        // 26C62 display callback 9. The model has changed, the presented portal hasn't.
        motion.advanceDisplayFrame(.0524612f, .0764772f)
        val initial = motion.buttonForeground(source.size)
        assertEquals(36.2911f, source.width * initial.scale / motion.frame.sourceZoom, .002f)
        assertFalse(initial.continuous)
        assertTrue(motion.menuForeground(menu.size).continuous)
        motion.advanceDisplayFrame(.00625f, .0827272f)
        val corrected = motion.buttonForeground(source.size)
        val zoom = motion.frame.sourceZoom
        assertEquals(33.8036f, corrected.viewport.width / zoom, .002f)
        assertEquals(.758515f, corrected.scale / zoom, .0001f)
        assertEquals(source.height * corrected.scale, corrected.viewport.height, .002f)
        motion.advanceDisplayFrame(.15f, .232776f)
        assertEquals(15.3548f, motion.frame.bounds.top, .005f)
        assertEquals(50.5072f, motion.frame.radiusX, .005f)
    }

    @Test
    fun newlyCreatedPortalsUseThePreviewAndAnInterruptedPortalUsesItsLiveSize() {
        val menu = Rect(163f, 8f, 387f, 138f)
        fun returning(plate: Rect, preview: Rect, time: Float): LiquidMenuMorphMotion {
            val motion = LiquidMenuMorphMotion()
            motion.initialize(plate, menu, 26f, 1f, preview, plate != preview)
            motion.retarget(true)
            motion.advanceBy(time)
            motion.retarget(false)
            motion.advanceBy(.05f)
            return motion
        }
        val source = Rect(329f, 28f, 383f, 64f)
        val plate = Rect(238f, 62f, 386f, 106f)
        val trigger = Rect(290f, 62f, 334f, 106f)
        val fresh = returning(source, source, 2f).buttonForeground(source.size)
        assertEquals(fresh.viewport.width, source.width * fresh.scale, .001f)
        val shared = returning(plate, trigger, 2f).buttonForeground(plate.size)
        assertEquals(shared.viewport.height, plate.height * shared.scale, .001f)
        val interrupted = returning(source, source, .16f).buttonForeground(source.size)
        assertEquals(interrupted.viewport.height, source.height * interrupted.scale, .001f)
        val early = returning(source, source, .08f).menuForeground(menu.size)
        assertEquals(early.viewport.width, menu.width * early.scale, .001f)
        val late = returning(source, source, .16f).menuForeground(menu.size)
        assertEquals(late.viewport.height, menu.height * late.scale, .001f)
    }

    @Test
    fun closingListFitsTheTriggerPreviewEvenWhenThePlateContainsOtherButtons() {
        // Visible transform layer relative to its own material, before the shared lens zoom.
        fun fit(width: Float, height: Float = 44f, rowsHeight: Float = 130f, plate: Float = width): Float {
            val menu = Rect(Offset(16f, 8f), Size(224f, rowsHeight))
            val preview = Rect(Offset(16f, 8f), Size(width, height))
            val motion = LiquidMenuMorphMotion()
            motion.initialize(Rect(preview.topLeft, Size(plate, height)), menu, 26f, 1f, preview, plate != width)
            motion.retarget(true)
            motion.advanceBy(2f)
            motion.retarget(false)
            motion.advanceBy(.075f)
            val content = motion.menuForeground(menu.size)
            return content.scale * menu.width / content.viewport.width
        }
        // 26C62, 224 x 130 list at 72.5289% opacity. The tie uses width.
        assertEquals(1.198614f, fit(75f), .0001f)
        assertEquals(1f, fit(76f), .0001f)
        assertEquals(1f, fit(112f, 65f), .0001f)
        assertEquals(1.198614f, fit(44f, plate = 148f), .0001f)
        assertEquals(1f, fit(44f, rowsHeight = 358f), .0001f)
        // A wider trigger can cross the same relative-change boundary again.
        assertEquals(1f, fit(340f, rowsHeight = 92f), .0001f)
        assertEquals(1.394107f, fit(341f, rowsHeight = 92f), .0001f)
    }

    @Test
    fun sourceOwnsBothHandoffFramesAndYieldsToTheGlassDuringTravel() {
        val motion = motion()
        assertEquals(1f, motion.renderedSourceBlend, 0f)
        motion.retarget(true)
        assertEquals(1f, motion.renderedSourceBlend, 0f)
        motion.advanceBy(.025f)
        val opening = motion.renderedSourceBlend
        assertTrue(opening in 0f..1f && opening < 1f)
        motion.retarget(false)
        assertEquals(opening, motion.renderedSourceBlend, .0001f)
        motion.advanceBy(2f)
        assertEquals(1f, motion.renderedSourceBlend, 0f)
        motion.retarget(true)
        motion.advanceBy(.075f)
        assertEquals(0f, motion.renderedSourceBlend, 0f)
    }

    @Test
    fun returningPreviewHasItsOwnKickAndTheLensFollowsTheReceivingLayer() {
        val motion = LiquidMenuMorphMotion().apply {
            initialize(Rect(339f, 155f, 383f, 199f), Rect(168f, 8f, 392f, 138f), 26f)
            setDestinationAnchorY(0f)
        }
        assertEquals(20f, motion.frame.lensHeight, .001f)
        assertEquals(-.001f, motion.frame.lensAmount, .0001f)
        motion.retarget(true)
        motion.advanceBy(.05753f)
        val open = motion.frame
        // 26C62, 44 x 44 glass preview and 224 x 130 compact menu.
        assertEquals(25.940f, open.lensHeight, .01f)
        assertEquals(-12.194f, open.lensAmount, .01f)
        assertEquals(2.0534f, open.portalBlur, .01f)
        assertEquals(.31265f, open.contentProgress, .0001f)
        assertEquals(.68735f, open.sourceOpacity, .0001f)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.05625f)
        val close = motion.frame
        assertRectEquals(Rect(Offset(200.0644f, 53.8328f), Size(188.4098f, 123.2734f)), close.bounds, .02f)
        assertRectEquals(Rect(Offset(336.1162f, 130.9975f), Size(16.8142f, 16.8142f)),
            requireNotNull(close.sourceLobe), .02f)
        assertEquals(2.3403f, close.lensHeight, .02f)
        assertEquals(2.0058f, close.portalBlur, .01f)
        assertEquals(.17619f, close.sourceOpacity, .0001f)
    }

    @Test
    fun plainPreviewStartsWithAnUndisplacedLensAndKeepsBothChannelsOnReversal() {
        // 26C62, 54 x 36 pop-up button, 224 x 130 compact menu.
        val button = Rect(329f, 28f, 383f, 64f)
        for (density in listOf(1f, 3f)) {
            val motion = LiquidMenuMorphMotion()
            val source = Rect(button.topLeft * density, button.size * density)
            val menu = Rect(Offset(163f, 8f) * density, Size(224f, 130f) * density)
            motion.initialize(source, menu, 26f * density, density, source, sourceHasGlassBackground = false)
            motion.retarget(true)
            assertEquals(20f, motion.frame.lensHeight / density, .001f)
            motion.advanceBy(.05900141f)
            val before = motion.frame
            assertEquals(.324274f, before.contentProgress, .0001f)
            assertEquals(26.1612f, before.lensHeight / density, .001f)
            assertEquals(-12.64735f, before.lensAmount / density, .001f)
            motion.retarget(false)
            assertEquals(before, motion.frame)
            motion.advanceBy(.03f)
            val closing = motion.frame
            motion.retarget(true)
            assertEquals(closing, motion.frame)
            motion.advanceBy(2f)
            assertEquals(0f, motion.frame.lensHeight, .001f)
            motion.retarget(false)
            assertEquals(0f, motion.frame.lensHeight, .001f)
        }
    }

    @Test
    fun backgroundRefractionBelongsToTheReceivingMaterialNotTheForegroundLens() {
        val source = Rect(329f, 10f, 383f, 46f)
        val target = Rect(163f, 8f, 387f, 138f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, target, 26f, 1f, source, sourceHasGlassBackground = false)
        motion.retarget(true)
        motion.advanceBy(.05900141f)
        val plain = motion.backdropRefraction(null)
        // One native sample has three different optical inputs at the same progress.
        assertEquals(6.4855f, plain.height, .001f)
        assertEquals(19.4564f, plain.amount, .001f)
        assertEquals(26.1612f, motion.frame.lensHeight, .001f)
        motion.retarget(false)
        assertEquals(plain.amount, motion.backdropRefraction(null).amount, .001f)
        motion.advanceBy(2f)
        motion.retarget(true)
        motion.advanceBy(2f)
        assertEquals(20f, motion.backdropRefraction(null).height, .001f)
        assertEquals(60f, motion.backdropRefraction(null).amount, .001f)
        motion.retarget(false)
        motion.advanceBy(.075f)
        assertTrue(motion.frame.lensHeight > 0f)
        assertEquals(0f, motion.backdropRefraction(null).amount, .001f)
    }

    @Test
    fun prominentButtonKeepsTheSharpAndSmoothMaterialGroupsSeparate() {
        val source = Rect(237f, 155f, 383f, 199f)
        val panel = Rect(117f, 8f, 341f, 176f)
        val plate = navigationGlassGeometryProfile(44f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, panel, 26f)
        motion.retarget(true)
        motion.advanceBy(.05900141f)
        val opening = motion.prominentMaterials(plate)
        assertEquals(.675726f, opening.departing.opacity, .0001f)
        assertEquals(.324274f, opening.receiving.opacity, .0001f)
        assertEquals(0f, opening.departing.panelWeight, 0f)
        assertEquals(1f, opening.receiving.panelWeight, 0f)
        assertEquals(6.4855f, opening.departing.refraction.height, .001f)
        assertEquals(19.4564f, opening.departing.refraction.amount, .001f)
        assertEquals(20f, opening.receiving.refraction.height, .001f)
        assertEquals(60f, opening.receiving.refraction.amount, .001f)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.05f)
        val closing = motion.prominentMaterials(plate)
        assertEquals(1f, closing.departing.panelWeight, 0f)
        assertEquals(0f, closing.receiving.panelWeight, 0f)
        assertEquals(.854578f, closing.departing.opacity, .0001f)
        assertEquals(.145422f, closing.receiving.opacity, .0001f)
        for (group in listOf(closing.departing, closing.receiving)) {
            assertEquals(11f, group.refraction.height, .001f)
            assertEquals(22f, group.refraction.amount, .001f)
        }
    }

    @Test
    fun glassButtonRestoresItsOwnRefractionFromTheNeutralBackdrop() {
        val source = Rect(235f, 28f, 383f, 72f)
        val plate = navigationGlassGeometryProfile(44f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, Rect(120f, 8f, 344f, 138f), 26f)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.05f)
        val returning = motion.backdropRefraction(plate)
        assertEquals(1.59964f, returning.height, .001f)
        assertEquals(3.19929f, returning.amount, .001f)
        motion.retarget(true)
        assertEquals(returning.amount, motion.backdropRefraction(plate).amount, .001f)
        motion.advanceBy(2f)
        assertEquals(60f, motion.backdropRefraction(plate).amount, .001f)
    }

    @Test
    fun wideCapsuleKeepsBothIndependentShapesDuringTheHandoff() {
        val button = Rect(16f, 524f, 184f, 560f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, Rect(16f, 220f, 254f, 560f), 34f)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.2f)
        val frame = motion.frame
        val capsule = requireNotNull(frame.sourceLobe)
        val glass = frame.surfaceContour(Offset.Zero, hasPreview = true)
        val label = frame.surfaceContour(Offset.Zero, hasPreview = false)
        assertTrue("Both rounded ends are visible", capsule.width > frame.bounds.width + 2 * capsule.height)
        assertRectEquals(frame.bounds, glass.incoming)
        assertRectEquals(capsule, requireNotNull(glass.outgoing))
        assertTrue(glass.distance(capsule.center) < 0f)
        assertTrue(glass.distance(frame.bounds.center) < 0f)
        assertEquals(frame.bounds, label.incoming)
        assertNull(label.outgoing)
        motion.retarget(true)
        val reversed = motion.frame.surfaceContour(Offset.Zero, hasPreview = true)
        assertRectEquals(glass.incoming, reversed.incoming)
        assertRectEquals(requireNotNull(glass.outgoing), requireNotNull(reversed.outgoing))
    }

    @Test
    fun reversalDuringResizePreservesPortalMagnification() {
        val motion = motion()
        motion.retarget(true)
        motion.advanceBy(.07f)
        motion.updateTarget(destination.copy(bottom = destination.top + 1200f), 102f)
        val zoom = motion.frame.contentZoom
        motion.retarget(false)
        assertEquals(zoom, motion.frame.contentZoom, .0001f)
        assertEquals(zoom, motion.frame.sourceZoom, .0001f)
    }

    @Test
    fun unconfiguredTextAndImageSourcesStartWithTheirOwnUnroundedBounds() {
        fun sample(width: Float, height: Float, menuHeight: Float, seconds: Float): LiquidMenuMorphFrame {
            val source = Rect(Offset(16f, 18f), Size(width, height))
            val motion = LiquidMenuMorphMotion()
            motion.initialize(source, Rect(Offset(16f, 8f), Size(224f, menuHeight)), 26f,
                density = 1f, through = source, sourceCornerRadius = 0f)
            assertEquals(0f, motion.frame.sourceRadiusX, 0f)
            motion.retarget(true)
            motion.advanceBy(seconds)
            val sample = motion.frame
            motion.advanceBy(2f)
            motion.retarget(false)
            motion.advanceBy(.05f)
            assertFalse(motion.buttonForeground(source.size).continuous)
            motion.advanceBy(2f)
            assertEquals(0f, motion.frame.sourceRadiusX, 0f)
            return sample
        }
        assertEquals(5.1591f, sample(69f, 34f, 168f, .041656f).sourceRadiusX, .002f)
        assertEquals(6.7349f, sample(44f, 44f, 244f, .042025f).sourceRadiusX, .002f)
    }

    @Test
    fun transparentPreviewContributesToTheFieldWhileItsMaterialFadesIn() {
        val button = Rect(329f, 28f, 383f, 64f)
        val panel = Rect(163f, 8f, 387f, 138f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, panel, 26f, 1f, button, sourceHasGlassBackground = false)
        motion.setOpeningDirection(false)
        assertEquals(17f, motion.frame.sourceRadiusX, .001f)
        motion.retarget(true)
        assertEquals(0f, motion.frame.contentProgress, 0f)
        motion.advanceBy(.05276f)
        val frame = motion.frame
        val plain = frame.surfaceContour(Offset.Zero, hasPreview = true)
        val missing = frame.surfaceContour(Offset.Zero, hasPreview = false)
        assertTrue("The label is still visible", frame.sourceOpacity > .5f)
        assertRectEquals(requireNotNull(frame.sourceLobe), requireNotNull(plain.outgoing))
        assertNull(missing.outgoing)
        assertEquals(0f, plain.unionSmoothness, 0f)
        assertNotNull(plain.sampledField())
        assertEquals(17.4681f * 28.5719f / 36f, frame.sourceRadiusX, .002f)
        assertTrue(plain.distance(frame.bounds.center) < 0f)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(2f)
        assertEquals(0f, motion.frame.contentProgress, 0f)
        assertEquals(1f, motion.frame.sourceOpacity, 0f)
        assertEquals(17f, motion.frame.sourceRadiusX, .001f)
    }

    @Test
    fun materialAndForegroundUseTheSameContourWithDifferentNormals() {
        val motion = LiquidMenuMorphMotion()
        motion.initialize(Rect(290f, 62f, 386f, 106f), Rect(145f, 8f, 369f, 176f),
            26f, through = Rect(293f, 66f, 331f, 102f))
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(.12f)
        val shape = motion.frame.surfaceContour(Offset.Zero, hasPreview = true)
        val material = requireNotNull(shape.sampledField())
        val portal = LiquidMenuGaussianField()
        val lensShape = shape.copy(ovalizedNormals = true)
        assertSame(portal, portal.update(lensShape))
        assertEquals(material.width, portal.width)
        assertEquals(material.height, portal.height)
        assertEquals(material.origin, portal.origin)
        assertEquals(material.step, portal.step, 0f)
        var normalDifference = 0f
        for (i in 0 until material.width * material.height * 4 step 4) {
            assertEquals(material.rgba[i], portal.rgba[i], .0001f)
            normalDifference = maxOf(normalDifference, abs(material.rgba[i + 1] - portal.rgba[i + 1]))
        }
        assertTrue("The glass uses shape normals while the portal ovalizes them", normalDifference > .01f)
        portal.clear()
        assertTrue(portal.rgba.isEmpty())
        assertSame(portal, portal.update(lensShape))
    }

    @Test
    fun menuJoinUsesFilteredContoursOnOpeningAndReturn() {
        val motion = motion()
        motion.retarget(true)
        motion.advanceBy(.05f)
        val opening = motion.frame
        assertTrue(opening.smoothing > 0f)
        assertNotNull(contour(opening).sampledField())
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.05f)
        val closing = motion.frame
        assertTrue(closing.smoothing > 0f)
        assertNotNull(contour(closing).sampledField())
        motion.retarget(true)
        assertEquals(closing.smoothing, motion.frame.smoothing, 0f)
        motion.advanceBy(2f)
        assertNull(contour(motion.frame).sampledField())
    }

    @Test
    fun shortMenuContractsAlongBothAxesWithItsTravel() {
        val button = Rect(16f, 48f, 60f, 92f)
        val menu = Rect(24f, 48f, 262f, 200f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 34f)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        repeat(12) {
            motion.advanceBy(1f / 120f)
            val panel = motion.frame.bounds
            val remaining = (panel.width - 22f) / (menu.width - 22f)
            assertEquals(button.center.x + (menu.center.x - button.center.x) * remaining, panel.center.x, .01f)
            // The vertical impulse points away from the source until it decays.
            val baseline = button.center.y + (menu.center.y - button.center.y) * remaining
            assertTrue(panel.center.y >= baseline - .01f)
        }
    }

    @Test
    fun pivotUsesTheInsetRectangleBeforeRoundingTheBaseOrigin() {
        val button = Rect(0f, 0f, 44f, 44f)
        val menu = Rect(72f, 72f, 310f, 310f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 34f)
        motion.retarget(true)
        motion.advanceBy(2f)
        val orb = requireNotNull(motion.frame.sourceLobe)
        // The inset is 44 / 8, followed by nearest-point rounding of the base origin.
        assertEquals(Offset(78f, 78f), orb.center)
        assertEquals(11f, orb.width, .001f)
    }

    @Test
    fun retargetingPreservesTheLiveGeometryAndMomentum() {
        val motion = motion()
        motion.retarget(true)
        motion.advanceBy(0.08f)
        val before = motion.frame
        motion.retarget(false)
        assertEquals("Changing direction cannot replace the shape",
            before, motion.frame)
        motion.advanceBy(0.004f)
        assertTrue("Momentum carries the existing eject through the reversal", motion.frame.bounds.width > before.bounds.width)
        val closing = motion.frame
        motion.retarget(true)
        assertEquals(closing, motion.frame)
        motion.advanceBy(0.02f)
        assertTrue(motion.frame.bounds.width.isFinite())
        motion.retarget(false)
        motion.advanceBy(3f)
        assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
        assertEquals(0f, motion.frame.contentProgress, 0.001f)
    }

    @Test
    fun contentResizingRetargetsLiveAndSettledMenusWithoutReplayingOptics() {
        for (opensAbove in listOf(false, true)) {
            for (elapsed in listOf(0.04f, 0.15f, 0.4f, 3f)) {
                val motion = motion()
                val control = motion()
                motion.retarget(true)
                control.retarget(true)
                motion.advanceBy(elapsed)
                control.advanceBy(elapsed)
                val shorter = if (opensAbove) Rect(destination.left + 60f, destination.bottom - 248f,
                    destination.right, destination.bottom)
                else Rect(destination.left + 60f, destination.top, destination.right, destination.top + 248f)
                val before = motion.frame
                assertTrue(motion.updateTarget(shorter, 102f))
                assertEquals("A new content size retains every live presentation channel", before, motion.frame)
                assertTrue("A repeated layout report is not a new retarget", !motion.updateTarget(shorter, 102f))
                repeat(6) {
                    motion.advanceBy(1f / 240f)
                    control.advanceBy(1f / 240f)
                    assertCornersFit(motion.frame)
                }
                assertEquals("Resizing must not replay the content reveal",
                    control.frame.contentProgress, motion.frame.contentProgress, 0.00001f)
                assertEquals("Resizing must retain the lens release timeline",
                    control.frame.lensProgress, motion.frame.lensProgress, 0.00001f)
                assertEquals("The opening transaction keeps its portal optics",
                    control.frame.contentZoom, motion.frame.contentZoom, 0.00001f)
                assertEquals(control.frame.portalBlur, motion.frame.portalBlur, 0.00001f)
                motion.advanceBy(4f)
                assertTrue(motion.isExpandedSettled)
                assertRectEquals(shorter, motion.frame.bounds)
                assertEquals(102f, motion.frame.radiusY, 0.001f)

                val taller = Rect(shorter.left - 36f, shorter.top - 44f, shorter.right + 12f, shorter.top + 660f)
                val settled = motion.frame
                assertTrue(motion.updateTarget(taller, 102f))
                assertFalse(motion.isExpandedSettled)
                assertEquals("A settled menu also retains its presentation before resizing", settled, motion.frame)
                motion.advanceBy(4f)
                assertTrue(motion.isExpandedSettled)
                assertRectEquals(taller, motion.frame.bounds)
                motion.retarget(false)
                assertFalse(motion.isExpandedSettled)
                motion.advanceBy(4f)
                assertFalse(motion.isExpandedSettled)
                assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
            }
        }

        val moving = motion()
        moving.retarget(true)
        moving.advanceBy(.08f)
        val before = moving.frame
        moving.updateTarget(Rect(destination.left, destination.top, destination.right, destination.top + 180f), 90f)
        moving.advanceBy(.001f)
        assertTrue("A shorter target must not discard the menu's existing upward size velocity",
            moving.frame.bounds.height > before.bounds.height)
    }

    @Test
    fun distanceFieldKeepsOneContinuousSkinThroughOpeningAndReversal() {
        val scenes = buildList {
            add(Triple(source, destination, source))
            listOf(4, 5).forEach { itemCount ->
                listOf(132f, 320f).forEach { sourceWidth ->
                    listOf(false, true).forEach { opensAbove ->
                        val top = if (opensAbove) 1900f else 185f
                        val source = Rect(1072f - sourceWidth, top, 1072f, top + 132f)
                        val height = (20f + 44f * itemCount) * 3f
                        val menuTop = if (opensAbove) source.bottom - height else source.top
                        val through = Rect(source.right - source.height, source.top, source.right, source.bottom)
                        add(Triple(source, Rect(358f, menuTop, 1072f, menuTop + height), through))
                    }
                }
            }
        }
        scenes.forEachIndexed { scene, (source, destination, through) ->
            val motion = LiquidMenuMorphMotion().apply {
                initialize(source, destination, 102f, 3f, through = through)
            }
            val workspace = LiquidMenuContourWorkspace()
            val initial = contour(motion.frame)
            listOf(
                Offset(source.left, source.center.y), Offset(source.right, source.center.y),
                Offset(source.center.x, source.top), Offset(source.center.x, source.bottom),
            ).forEach { edge ->
                assertEquals("Scene $scene starts at the original capsule", 0f, initial.distance(edge), 0.001f)
            }
            assertTrue(initial.distance(source.center) < 0f)
            assertTrue("Scene $scene keeps the capsule corner outside the skin", initial.distance(source.topLeft) > 0f)

            motion.retarget(true)
            repeat(720) { index ->
                // Cover the complete initial eject before testing a mid-close reversal.
                if (index == 144 || index == 288) motion.retarget(false)
                if (index == 168) motion.retarget(true)
                motion.advanceBy(1f / 240f)
                val frame = motion.frame
                assertCornersFit(frame)
                val skin = contour(frame, workspace)
                val sourceCenter = requireNotNull(frame.sourceLobe).center
                repeat(65) { sample ->
                    val point = sourceCenter + (frame.bounds.center - sourceCenter) * (sample / 64f)
                    val distance = skin.distance(point)
                    assertTrue("Scene $scene has a finite field at frame $index", distance.isFinite())
                }
                // Gaussian smoothing can absorb the tiny raw source orb completely.
                // Test the physical negative region instead of requiring that erased orb's
                // center and its straight line to the menu remain inside the final skin.
                assertSingleSkin(skin, source.height, "Scene $scene, frame $index")
                listOf(frame.bounds.topLeft, frame.bounds.bottomRight, sourceCenter).forEach {
                    assertTrue("Scene $scene has a finite exterior at frame $index", skin.distance(it).isFinite())
                }
            }
        }
    }

    @Test
    fun absorptionRoundsTheMenuBeforeItReturnsToTheCapsule() {
        val motion = motion()
        motion.retarget(true)
        motion.advanceBy(3f)
        val openRoundness = motion.frame.radiusX / motion.frame.bounds.width
        motion.retarget(false)
        motion.advanceBy(0.1f)
        assertTrue("The closing surface becomes a droplet as its area shrinks",
            motion.frame.radiusX / motion.frame.bounds.width > openRoundness + 0.1f)
        motion.advanceBy(3f)
        assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun closingContourFollowsOneTrajectoryThroughTheRestingAnchor() {
        val toolbarSource = Rect(source.right - source.height, source.top, source.right, source.bottom)
        val above = destination.translate(Offset(0f, toolbarSource.bottom - destination.bottom))
        val scenes = listOf(
            Triple(source, destination, source),
            Triple(toolbarSource, above, toolbarSource),
            Triple(source, above, toolbarSource),
        )
        for ((anchor, menu, through) in scenes) {
            val motion = LiquidMenuMorphMotion().apply { initialize(anchor, menu, 102f, 3f, through) }
            motion.retarget(true)
            motion.advanceBy(3f)
            motion.retarget(false)

            val frameTime = 1f / 60f
            repeat(18) {
                assertFalse(motion.advanceBy(frameTime))
                val frame = motion.frame
                val shell = requireNotNull(frame.sourceLobe)
                assertTrue(shell.width > 0f && shell.height > 0f)
                assertTrue(frame.smoothing >= 0f)
            }
            val stretched = requireNotNull(motion.frame.sourceLobe)
            motion.retarget(true)
            assertRectEquals(stretched, requireNotNull(motion.frame.sourceLobe))
            assertTrue(motion.advanceBy(3f))
            assertRectEquals(menu, motion.frame.bounds)

            motion.retarget(false)
            var previous = requireNotNull(motion.frame.sourceLobe)
            var finished = false
            for (step in 1..90) {
                finished = motion.advanceBy(frameTime)
                val current = requireNotNull(motion.frame.sourceLobe)
                if (finished) {
                    assertRectEquals(anchor, previous, 0.5f)
                    assertRectEquals(anchor, current)
                    break
                }
                previous = current
            }
            assertTrue(finished)
            val finalFrame = motion.frame
            assertEquals(1f, motion.renderedSourceBlend, 0f)
            assertTrue(motion.advanceBy(frameTime))
            assertEquals(finalFrame, motion.frame)
        }
    }

    @Test
    fun toolbarReturnShrinksBeforeCrossingTheWindowEdge() {
        for (right in listOf(false, true)) {
            val buttonLeft = if (right) 330f else 16f
            val menuLeft = if (right) 128f else 24f
            val button = Rect(buttonLeft, 60f, buttonLeft + 44f, 104f)
            val menu = Rect(menuLeft, 60f, menuLeft + 238f, 300f)
            for (removed in listOf(false, true)) {
                val motion = LiquidMenuMorphMotion()
                motion.initialize(button, menu, 34f)
                motion.retarget(true)
                motion.advanceBy(3f)
                if (removed) motion.closeWithoutButton(button)
                motion.retarget(false)
                repeat(120) {
                    motion.advanceBy(1f / 120f)
                    val bounds = motion.frame.bounds
                    assertTrue("Menu crossed the window edge: $bounds", bounds.left >= 0f && bounds.right <= 390f)
                }
                assertEquals(button.center.x, motion.frame.bounds.center.x, 0.01f)
            }
        }
    }

    @Test
    fun glassMenuReturnKeepsPanelAndAnchorInsideBothEdges() {
        for (right in listOf(false, true)) {
            fun atEdge(inset: Float, width: Float, height: Float): Rect {
                val left = if (right) 390f - inset - width else inset
                return Rect(left, 100f, left + width, 100f + height)
            }
            for (width in listOf(44f, 108f, 220f)) {
                val anchor = atEdge(16f, width, 44f)
                for (through in listOf(anchor, atEdge(16f, 44f, 44f))) {
                    for (height in listOf(64f, 240f, 540f)) {
                        val motion = LiquidMenuMorphMotion()
                        motion.initialize(anchor, atEdge(12f, 238f, height), 34f, through = through)
                        motion.retarget(true)
                        motion.advanceBy(3f)
                        motion.retarget(false)
                        repeat(120) {
                            motion.advanceBy(1f / 120f)
                            val frame = motion.frame
                            for (rect in listOfNotNull(frame.bounds, frame.sourceLobe)) {
                                assertTrue("Edge overflow for $anchor: $rect", rect.left >= 0f && rect.right <= 390f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun disabledSystemAnimationsFinishBothMenuHandoffsOnTheFirstFrame() {
        val disabled = object : MotionDurationScale {
            override val scaleFactor = 0f
        }
        var count = 0
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
                onFrame(++count * 16_000_000L)
        }
        val motion = motion()
        runBlocking(clock + disabled) {
            motion.animateTo(true)
            assertTrue(motion.isExpandedSettled)
            assertRectEquals(destination, motion.frame.bounds)
            assertTrue(count <= 1)
            motion.animateTo(false)
            assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
            assertEquals(1f, motion.renderedSourceBlend, 0f)
            assertTrue(count <= 2)
        }
    }

    @Test
    fun backHistoryCanRetargetAnAncestorOrDismissWithoutTheOriginalSurface() {
        val source = Rect(16f, 60f, 60f, 104f)
        val pressed = source.inflate(6f)
        val menu = Rect(24f, 60f, 262f, 212f)
        val moved = source.translate(Offset(18f, 6f))
        for (removed in listOf(false, true)) {
            val motion = LiquidMenuMorphMotion()
            motion.initialize(pressed, menu, 34f)
            motion.retarget(true)
            motion.advanceBy(2f)
            if (removed) motion.closeWithoutButton(source) else motion.updateSource(source)
            motion.retarget(false)
            motion.advanceBy(.05f)
            val beforeMove = motion.frame
            motion.updateSource(moved)
            assertEquals(beforeMove, motion.frame)
            repeat(90) {
                motion.advanceBy(1f / 120f)
                val frame = motion.frame
                assertTrue(frame.bounds.left >= 0f)
                if (removed) {
                    assertEquals(0f, frame.sourceOpacity, 0f)
                    assertEquals(0f, motion.renderedSourceBlend, 0f)
                    if (frame.contentProgress > 0f) {
                        assertTrue("A removed button has no bounce target", frame.bounds.center.y >= source.center.y - .01f)
                    }
                }
            }
            motion.advanceBy(2f)
            val landing = if (removed) source else moved
            assertRectEquals(landing, requireNotNull(motion.frame.sourceLobe))
            assertEquals(landing.center, motion.frame.bounds.center)
        }
    }

    @Test
    fun closingWithoutAButtonReturnsToOriginalButton() {
        val trigger = Rect(15.25f, 72.5f, 59.25f, 116.5f)
        val pressedSource = Rect(4f, 63f, 78f, 125f)
        val target = Rect(20f, 80f, 250f, 290f)
        val motion = LiquidMenuMorphMotion().apply {
            initialize(pressedSource, target, 34f, through = trigger)
            retarget(true)
            advanceBy(3f)
        }

        motion.closeWithoutButton(trigger)
        motion.retarget(false)
        assertRectEquals(target, motion.frame.bounds)
        assertFalse(motion.advanceBy(.2f))
        assertTrue(motion.frame.bounds.width < target.width)
        assertEquals(0f, motion.frame.sourceOpacity, 0f)
        assertEquals(0f, motion.renderedSourceBlend, 0f)

        motion.updateSource(pressedSource.translate(Offset(80f, 40f)))
        assertTrue(motion.advanceBy(2f))
        val point = Rect(trigger.center - Offset(11f, 11f), Size(22f, 22f))
        assertRectEquals(point, motion.frame.bounds)
        assertRectEquals(trigger, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun viewportClampingDoesNotReverseTheReboundFromTheResolvedOpeningEdge() {
        for (opensAbove in listOf(false, true)) {
            val side = if (opensAbove) -1f else 1f
            val menu = destination.translate(Offset(0f, source.center.y - destination.center.y - 40f * side))
            val motion = motion(source, menu)
            motion.setOpeningDirection(opensAbove)
            motion.retarget(true)
            motion.advanceBy(3f)
            motion.retarget(false)
            motion.advanceBy(0.25f)
            val center = requireNotNull(motion.frame.sourceLobe).center
            assertTrue("The button rebounds opposite the chosen opening edge", (source.center.y - center.y) * side > 7.5f)
            assertTrue(motion.advanceBy(1f))
            assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
        }
    }

    @Test
    fun centeredMenuDoesNotInventVerticalTravelOnDismissal() {
        val menu = Rect(source.center - Offset(180f, 120f), Size(360f, 240f))
        val motion = motion(source, menu)
        motion.retarget(true)
        motion.advanceBy(3f)
        motion.retarget(false)
        repeat(60) {
            motion.advanceBy(1f / 60f)
            assertEquals(source.center.y, requireNotNull(motion.frame.sourceLobe).center.y, 1.6f)
        }
    }

    @Test
    fun growingMenuCaptureRetainsTheAnchorsNativeMipGrid() {
        val anchor = Offset(129.25f, 73.75f)
        val viewport = Rect(22.7f, -32.05f, 410f, 702f)
        val lod = 2.4f
        val scale = 0.5f
        val padding = navigationGlassMipSupport(lod) + 12.25f
        val first = alignNavigationGlassCapture(viewport, anchor, padding, scale, lod)
        val expanded = alignNavigationGlassCapture(viewport.inflate(23f), anchor, padding, scale, lod)
        for (capture in listOf(first, expanded)) {
            val textureOrigin = (anchor - capture.topLeft) * scale
            assertEquals(0f, (textureOrigin.x - padding) % 8f, 0.0001f)
            assertEquals(0f, (textureOrigin.y - padding) % 8f, 0.0001f)
        }
        assertTrue(first.left <= viewport.left && first.top <= viewport.top)
        assertEquals(viewport.bottomRight, first.bottomRight)
    }

    @Test
    fun settledReturnUsesTheLatestPreviewWhileInterruptedReturnKeepsItsPosition() {
        val pressed = Rect(4f, 4f, 64f, 64f)
        val resting = Rect(38f, 18f, 82f, 62f)
        val panel = Rect(20f, 20f, 220f, 220f)
        for (settled in listOf(false, true)) {
            val motion = LiquidMenuMorphMotion()
            motion.initialize(pressed, panel, 34f)
            motion.retarget(true)
            motion.advanceBy(if (settled) 2f else .06f)
            val previous = requireNotNull(motion.frame.sourceLobe)
            motion.updateSource(resting)
            motion.retarget(false)
            val start = requireNotNull(motion.frame.sourceLobe)
            if (settled) {
                assertEquals(Offset(75f, 60f), start.center)
                assertEquals(11f, start.width, .001f)
            } else {
                assertRectEquals(previous, start)
            }
            motion.advanceBy(2f)
            assertRectEquals(resting, requireNotNull(motion.frame.sourceLobe))
        }
    }

    @Test
    fun wideButtonPhysicalWidthPeaksAfterThePanelOnReturn() {
        val motion = motion()
        fun peakTimes(opening: Boolean): Pair<Int, Int> {
            motion.retarget(opening)
            var panelPeak = 0f
            var buttonPeak = 0f
            var panelTime = 0
            var buttonTime = 0
            for (ms in 1..150) {
                val previous = motion.frame
                motion.advanceBy(.001f)
                val panelStep = abs(motion.frame.bounds.width - previous.bounds.width)
                val buttonStep = abs(requireNotNull(motion.frame.sourceLobe).width - requireNotNull(previous.sourceLobe).width)
                if (panelStep > panelPeak) {
                    panelPeak = panelStep
                    panelTime = ms
                }
                if (buttonStep > buttonPeak) {
                    buttonPeak = buttonStep
                    buttonTime = ms
                }
            }
            return panelTime to buttonTime
        }
        val opening = peakTimes(true)
        assertTrue(opening.first in 59..63)
        assertTrue(opening.second < opening.first)
        motion.advanceBy(2f)
        val closing = peakTimes(false)
        assertTrue(closing.first in 82..86)
        // The product of the recovering 320 x 138 local bounds and transform
        // reaches maximum physical width velocity later than either factor.
        assertTrue(closing.second in 120..124)
    }

    @Test
    fun toolbarBackUsesTheEdgeAnchorWhileThePanelExpands() {
        val back = Rect(16f, 62f, 60f, 106f)
        val menu = Rect(27f, 62f, 277f, 124f)
        fun expanding(anchorY: Float) = LiquidMenuMorphMotion().apply {
            initialize(back, menu, 32f)
            setDestinationAnchorY(anchorY)
            retarget(true)
            advanceBy(.108f)
        }
        val top = expanding(0f).frame
        val center = expanding(.5f).frame
        assertEquals(center.bounds.width, top.bounds.width, .001f)
        assertTrue("A top attachment must carry the short menu further downward during expansion",
            top.bounds.top > center.bounds.top + 8f)
    }

    @Test
    fun sharedPlateUsesTheContinuingPreviewInBothDirections() {
        // Captured at 56.25 ms of absorption with a 224 x 168 menu on 26C62.
        // Each pair is the left edge of the menu element and the plate element.
        fun checkItem(plateLeft: Float, menuLeft: Float, triggerLeft: Float, panelX: Float, plateX: Float) {
            val plate = Rect(plateLeft, 62f, 386f, 106f)
            val trigger = Rect(triggerLeft, 62f, triggerLeft + 44f, 106f)
            val target = Rect(menuLeft, 8f, menuLeft + 224f, 176f)
            val motion = LiquidMenuMorphMotion()
            motion.initialize(plate, target, 26f, through = trigger)
            motion.setOpeningDirection(false)
            assertEquals(trigger.center, motion.frame.bounds.center)
            motion.retarget(true)
            motion.advanceBy(2f)
            assertRectEquals(target, motion.frame.bounds)
            motion.retarget(false)
            motion.advanceBy(.05625f)
            assertRectEquals(Rect(Offset(panelX, 53.046f), Size(188.4098f, 149.605f)), motion.frame.bounds, .02f)
            val plateWidth = if (plate.width == 96f) 20.3154f else 23.8165f
            assertRectEquals(Rect(Offset(plateX, 75.163f), Size(plateWidth, 16.8142f)),
                requireNotNull(motion.frame.sourceLobe), .02f)
            motion.advanceBy(2f)
            assertEquals(trigger.center, motion.frame.bounds.center)
            assertRectEquals(plate, requireNotNull(motion.frame.sourceLobe))
        }
        checkItem(290f, 145f, 290f, 172.484f, 294.889f)
        checkItem(290f, 145f, 342f, 181.645f, 327.019f)
        checkItem(238f, 119f, 238f, 141.904f, 251.486f)
        checkItem(238f, 119f, 290f, 151.064f, 283.615f)
    }

    @Test
    fun sharedToolbarReturnFollowsEachTriggerWhileThePlateRestores() {
        val plate = Rect(283f, 62f, 386f, 106f)
        // Give both triggers the same destination so placement cannot explain the difference.
        val menu = Rect(125f, 62f, 375f, 229f)
        for (density in listOf(1f, 3f)) {
            val left = Rect(284f, 62f, 328f, 106f)
            val right = Rect(342f, 62f, 386f, 106f)
            fun Rect.physical() = Rect(this.left * density, top * density, this.right * density, bottom * density)
            fun returnFrom(trigger: Rect) = LiquidMenuMorphMotion().apply {
                initialize(plate.physical(), menu.physical(), 34f * density, density, trigger.physical())
                retarget(true)
                advanceBy(2f)
                retarget(false)
                advanceBy(.217f)
            }
            val leading = returnFrom(left)
            val trailing = returnFrom(right)
            assertTrue(trailing.frame.bounds.center.x - leading.frame.bounds.center.x > 40f * density)
            for (motion in listOf(leading, trailing)) {
                val frame = motion.frame
                assertTrue(abs(requireNotNull(frame.sourceLobe).center.x - plate.center.x * density) < 11f * density)
                val shape = frame.surfaceContour(Offset.Zero, hasPreview = true)
                val underLeft = shape.distance(300f * density, 109f * density)
                val underRight = shape.distance(349f * density, 109f * density)
                if (motion === leading) assertTrue(underLeft < 0f && underRight > 0f)
                else assertTrue(underRight < 0f && underLeft > 0f)
                motion.retarget(true)
                assertRectEquals(frame.bounds, motion.frame.bounds)
                assertRectEquals(requireNotNull(frame.sourceLobe), requireNotNull(motion.frame.sourceLobe))
                motion.advanceBy(2f)
                motion.retarget(false)
                motion.advanceBy(2f)
                assertRectEquals(plate.physical(), requireNotNull(motion.frame.sourceLobe))
                val trigger = if (motion === leading) left else right
                assertEquals(trigger.physical().center, motion.frame.bounds.center)
            }
        }
    }

    @Test
    fun nativeThroughPreviewRemainsIndependentOfTheFusedSource() {
        val through = Rect(source.right - source.height, source.top, source.right, source.bottom)
        val motion = LiquidMenuMorphMotion().apply {
            initialize(source, destination, 102f, 3f, through = through)
        }
        assertEquals(Offset(926f, 251f), motion.frame.bounds.center)
        assertEquals(destination.width * 0.5f * through.height / maxOf(destination.width, destination.height),
            motion.frame.bounds.width, 0.001f)
        assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
        motion.retarget(true)
        motion.advanceBy(3f)
        assertEquals(Offset(849f, 297f), requireNotNull(motion.frame.sourceLobe).center)
        assertEquals(source.size.minDimension * 0.25f, requireNotNull(motion.frame.sourceLobe).width, 0.001f)
        motion.retarget(false)
        motion.advanceBy(3f)
        // The same point-aligned square base is used in either direction.
        assertEquals(Offset(926f, 251f), motion.frame.bounds.center)
        assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun fractionalToolbarButtonRestoresItsOwnBoundsAtTheAlignedPanelLanding() {
        // 26C62 two-item navigation bar, inner item. The actual control keeps
        // its fractional position while the synthetic 224 pt base rounds to x=201.
        val trigger = Rect(291.5f, 45f, 334f, 81f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(trigger, Rect(120f, 8f, 344f, 176f), 26f)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        motion.advanceBy(2f)
        motion.retarget(false)
        motion.advanceBy(.05f)
        assertRectEquals(Rect(Offset(146.7557f, 46.5654f), Size(194.043f, 152.5856f)), motion.frame.bounds, .02f)
        motion.advanceBy(2f)
        assertRectEquals(Rect(304f, 54f, 322f, 72f), motion.frame.bounds)
        assertRectEquals(trigger, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun morphCentersTolerateIndependentRoundingAndOversizedAnchors() {
        val source = Rect(160f, 180f, 260f, 280f)
        val destination = Rect(0f, 0f, 400f, 400f)
        val anchors = listOf(
            Rect(180f, 200f, 220f, 240f) to Offset(200f, 220f),
            source to source.center,
            Rect(160f, 180f, 260.5f, 280.5f) to source.center,
            // An oversized preview can still move inside the standardized inset range.
            Rect(120f, 150f, 300f, 330f) to Offset(210f, 240f),
            Rect(120f, 200f, 300f, 240f) to Offset(210f, 220f),
            Rect(180f, 150f, 220f, 330f) to Offset(200f, 240f),
            Rect(260f, 280f, 300f, 320f) to Offset(240f, 260f),
        )
        listOf(1f, 1.25f, 2.625f, 3f).forEach { density ->
            fun Rect.scaled() = Rect(left * density, top * density, right * density, bottom * density)
            anchors.forEach { (through, expectedCenter) ->
                val motion = LiquidMenuMorphMotion().apply {
                    initialize(source.scaled(), destination.scaled(), 32f * density, density, through.scaled())
                }
                val label = "Through $through at density $density"
                assertEquals("$label clamps the horizontal center to the inset range",
                    expectedCenter.x * density, motion.frame.bounds.center.x, 0.001f)
                assertEquals("$label clamps the vertical center to the inset range",
                    expectedCenter.y * density, motion.frame.bounds.center.y, 0.001f)
                motion.retarget(true)
                motion.advanceBy(3f)
                assertRectEquals(destination.scaled(), motion.frame.bounds)
                motion.retarget(false)
                motion.advanceBy(3f)
                assertRectEquals(source.scaled(), requireNotNull(motion.frame.sourceLobe))
            }

            // A compact destination can also be smaller than the source's pivot inset.
            val compact = Rect(204f, 224f, 216f, 236f).scaled()
            val motion = LiquidMenuMorphMotion().apply {
                initialize(source.scaled(), compact, 6f * density, density)
            }
            motion.retarget(true)
            motion.advanceBy(3f)
            assertRectEquals(compact, motion.frame.bounds)
            val pivot = requireNotNull(motion.frame.sourceLobe).center
            assertEquals(compact.center.x, pivot.x, 0.001f)
            assertEquals(compact.center.y, pivot.y, 0.001f)
        }
    }

    @Test
    fun nativeUIKitGeometryKeepsTheThroughPreviewAndLargestAxisScale() {
        val source = Rect(284.33334f, 62f, 386f, 106f)
        val through = Rect(344f, 66f, 382f, 102f)
        val destination = Rect(136f, 62f, 386f, 250f)
        val motion = LiquidMenuMorphMotion().apply {
            initialize(source, destination, 32f, 1f, through = through)
        }
        // Live ARM64 register capture at 0x1de40b6ac / b754: center (363,84), scale .072.
        assertEquals(Offset(363f, 84f), motion.frame.bounds.center)
        assertEquals(18f, motion.frame.bounds.width, 0.001f)
        motion.retarget(true)
        motion.advanceBy(0.3f)
        val springFrame = motion.frame
        val sourceScale = requireNotNull(springFrame.sourceLobe).height / source.height
        val ejectProgress = (1f - sourceScale) / 0.75f
        assertTrue("Native source transform retains the main eject spring's overshoot", sourceScale < 0.25f)
        assertEquals(84f + (102f - 84f) * ejectProgress,
            requireNotNull(springFrame.sourceLobe).center.y, 0.001f)
        assertTrue("The source's explicit bounds spring remains critically damped",
            requireNotNull(springFrame.sourceLobe).width / sourceScale >= source.height)
        motion.advanceBy(3f)
        assertEquals(Offset(338f, 102f), requireNotNull(motion.frame.sourceLobe).center)
        assertEquals(11f, requireNotNull(motion.frame.sourceLobe).height, 0.001f)
        motion.retarget(false)
        motion.advanceBy(3f)
        assertRectEquals(Rect(354f, 75f, 372f, 93f), motion.frame.bounds, 0.001f)
        assertRectEquals(source, requireNotNull(motion.frame.sourceLobe))
    }

    @Test
    fun nativeUnionKeepsParallelEdgesAndBlendsFacingNormals() {
        val circle = Rect(0f, 0f, 100f, 100f)
        val radii = Offset(50f, 50f)
        listOf(0f, 20f, 80f).forEach { smoothness ->
            val identical = LiquidMenuContour(circle, radii, circle, radii, smoothness)
            assertEquals("Parallel unit normals do not inflate an already unified edge",
                0f, identical.rawDistance(Offset(100f, 50f)), 0.0001f)
            val tangent = LiquidMenuContour(circle, radii, circle.translate(Offset(100f, 0f)), radii, smoothness)
            assertEquals("CASDF's opposing-normal contact receives smoothness / 4 lift",
                -smoothness / 4f, tangent.rawDistance(Offset(100f, 50f)), 0.0001f)
            assertEquals("Outside the effective blend band, union is the nearer field",
                0f, tangent.rawDistance(Offset(0f, 50f)), 0.0001f)
        }
    }

    @Test
    fun nativeRoundedSamplerPreservesRawOverrounding() {
        val bounds = Rect(0f, 0f, 240f, 200f)
        val resting = LiquidMenuContour(bounds, Offset(34f, 34f), null, Offset.Zero, 0f)
        // Samples executed from QuartzCore's original ARM64 sampler, including its 1/127 quantization.
        assertEquals(0.48031496f, resting.distance(Offset(240f, 166f)), 0.02f)
        val overrounded = LiquidMenuContour(bounds, Offset(240f, 240f), null, Offset.Zero, 0f)
        assertEquals(37.8582677f, overrounded.distance(Offset(240f, 100f)), 0.06f)
        assertEquals(28.3307087f, overrounded.distance(Offset(120f, 200f)), 0.06f)
    }

    @Test
    fun wideButtonRestoresLocalBoundsAndScaleTogetherAndCanReopenMidReturn() {
        val button = Rect(16f, 420f, 184f, 456f)
        val menu = Rect(16f, 116f, 254f, 456f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 34f)
        motion.retarget(true)
        motion.advanceBy(3f)
        val start = requireNotNull(motion.frame.sourceLobe)
        motion.retarget(false)
        repeat(24) {
            motion.advanceBy(1f / 120f)
            val shape = requireNotNull(motion.frame.sourceLobe)
            val scale = shape.height / button.height
            val rawWidth = shape.width / scale
            val horizontal = (rawWidth - button.height) / (button.width - button.height)
            val vertical = (shape.height - start.height) / (button.height - start.height)
            assertEquals(vertical, horizontal, 0.001f)
        }
        val before = requireNotNull(motion.frame.sourceLobe)
        motion.retarget(true)
        assertRectEquals(before, requireNotNull(motion.frame.sourceLobe))
        motion.advanceBy(3f)
        assertRectEquals(menu, motion.frame.bounds)
    }

    @Test
    fun nativeAbsorptionRestoresTheSourceWithTheMainAbsorbSpring() {
        val motion = motion()
        motion.retarget(true)
        motion.advanceBy(3f)
        motion.retarget(false)
        motion.advanceBy(0.05f)
        val source = requireNotNull(motion.frame.sourceLobe)
        // AnimationKit mainAbsorbSpring: damping .8, response .7, withSpeed(.7).
        // Its 50 ms solution is 0.14542210, shared by bounds and transform scale.
        val restored = 0.14542210f
        val expectedScale = 0.25f + 0.75f * restored
        assertEquals(138f * expectedScale, source.height, 0.002f)
        assertEquals((138f + (320f - 138f) * restored) * expectedScale, source.width, 0.002f)
        assertTrue("The native absorb turn enables the liquid union before releasing it", motion.frame.smoothing > 40f)
        assertTrue("Portal blur is a separate native track, not content opacity", motion.frame.portalBlur > 1f)
        assertEquals(restored, motion.frame.sourceOpacity, 0.0001f)
        assertEquals(1f - restored, motion.frame.contentProgress, 0.0001f)
        assertEquals(12f * (1f - restored), motion.frame.sourceBlur, 0.002f)
        assertEquals(12f * restored, motion.frame.contentBlur, 0.002f)
        assertEquals(motion.frame.sourceZoom, motion.frame.contentZoom, 0f)
        assertEquals(75f * 3f * (138f / (250f * 3f)) * motion.frame.lensProgress,
            motion.frame.lensHeight, 0.001f)
        assertEquals(-6.02304f, motion.frame.lensAmount, .001f)
        var recoiledBelowIdentity = false
        repeat(120) {
            motion.updateSource(this.source)
            motion.advanceBy(1f / 240f)
            if (motion.frame.contentZoom < 1f) recoiledBelowIdentity = true
            assertTrue("Blur radius remains valid during transform recoil", motion.frame.portalBlur >= 0f)
        }
        assertTrue("Native transform recoil is not clamped at identity", recoiledBelowIdentity)
        assertTrue("Geometry tracking does not restart the released lens", motion.frame.lensProgress < 0.02f)
    }

    @Test
    fun skippedDisplayCallbackDoesNotDeferAnAlreadyCommittedCorrection() {
        val source = Rect(209f, 43f, 383f, 87f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(source, Rect(103f, 8f, 327f, 252f), 26f)
        motion.setOpeningDirection(false)
        motion.retarget(true)
        val timerStart = .00851534f
        // The native callback gap doubles between samples 9 and 10. The dispatch timer
        // has already delivered both actions when the list becomes visible again.
        motion.advanceTimedFrame(.0412769f, .0610828f, timerStart)
        motion.advanceTimedFrame(.00625f, .0672978f, timerStart)
        motion.advanceTimedFrame(.0125f, .0798214f, timerStart)
        assertEquals(.7507124f, motion.buttonForeground(source.size).scale / motion.frame.sourceZoom, .0001f)
        motion.advanceTimedFrame(.00625f, .0860179f, timerStart)
        assertEquals(66.88886f, motion.frame.bounds.top, .001f)
        motion.advanceTimedFrame(.08125f, .1672925f, timerStart)
        assertEquals(90.18641f, motion.frame.radiusX, .003f)
    }

    @Test
    fun timelineChecksTheQueueFromTimerInstallationIndependentlyOfDisplayRefresh() {
        // Measured MorphTimeline epochs and timer installation in the owned 26C62 presentation.
        val start = .01091f
        assertEquals(.05891f, menuTimelineTime(.072f, start), .00001f)
        assertEquals(.07491f, menuTimelineTime(.076f, start), .00001f)
        assertEquals(.07491f, menuTimelineTime(.090f, start), .00001f)
        assertEquals(.09091f, menuTimelineTime(.092f, start), .00001f)
        // Both deadlines fall on the same tick when setup finishes earlier.
        assertEquals(.06890f, menuTimelineTime(.084f, .00490f), .00001f)
        assertEquals(.08490f, menuTimelineTime(.086f, .00490f), .00001f)
    }

    @Test
    fun displayClockDispatchesTheCornerAndKickTogetherAtTheLiveSpringState() {
        val high = LiquidMenuMorphMotion().apply {
            initialize(Rect(339f, 40f, 383f, 84f), Rect(168f, 8f, 392f, 518f), 26f)
            setOpeningDirection(false)
            retarget(true)
        }
        // The model changes on callback 10. The new spring starts at callback 11's state.
        high.advanceDisplayFrame(.0596513f, .0763345f)
        high.advanceDisplayFrame(.00625f, .0825845f)
        high.advanceDisplayFrame(.15f, .2326337f)
        assertEquals(226.55471f, high.frame.bounds.width, .002f)
        assertEquals(19.53965f, high.frame.bounds.top, .005f)
        assertEquals(51.56877f, high.frame.radiusX, .005f)

        // A different first frame changes the spring age at dispatch.
        val plate = LiquidMenuMorphMotion().apply {
            initialize(Rect(238f, 62f, 386f, 106f), Rect(119f, 8f, 343f, 176f), 26f,
                through = Rect(290f, 62f, 334f, 106f))
            setOpeningDirection(false)
            retarget(true)
        }
        plate.advanceDisplayFrame(.0505867f, .0676293f)
        plate.advanceDisplayFrame(.00625f, .0738793f)
        plate.advanceDisplayFrame(.00625f, .0801293f)
        plate.advanceDisplayFrame(.15f, .2301293f)
        assertEquals(18.47484f, plate.frame.bounds.top, .005f)
        assertEquals(51.15641f, plate.frame.radiusX, .005f)
    }

    @Test
    fun oscillatorAndTimelineAreIndependentOfFrameSubdivision() {
        val whole = motion()
        val split = motion()
        whole.retarget(true)
        split.retarget(true)
        whole.advanceBy(0.7f)
        repeat(70) { split.advanceBy(0.01f) }
        assertRectEquals(whole.frame.bounds, split.frame.bounds, 0.01f)
        assertEquals(whole.frame.radiusX, split.frame.radiusX, 0.01f)
        assertEquals(whole.frame.radiusY, split.frame.radiusY, 0.01f)
        assertEquals(whole.frame.smoothing, split.frame.smoothing, 0.01f)
        whole.retarget(false)
        split.retarget(false)
        whole.advanceBy(0.24f)
        repeat(24) { split.advanceBy(0.01f) }
        assertRectEquals(whole.frame.bounds, split.frame.bounds, 0.01f)
        assertRectEquals(requireNotNull(whole.frame.sourceLobe), requireNotNull(split.frame.sourceLobe), 0.01f)
        assertEquals(whole.frame.smoothing, split.frame.smoothing, 0.01f)
        assertEquals(whole.frame.contentBlur, split.frame.contentBlur, 0.01f)
        assertEquals(whole.frame.lensProgress, split.frame.lensProgress, 0.01f)
        val spring = LiquidMenuSpring()
        spring.reset(0f)
        spring.target(100f, LiquidMenuSpringSpec(0.75f, 0.5f))
        spring.advance(0.1f)
        val value = spring.value
        val velocity = spring.velocity
        spring.target(0f, LiquidMenuSpringSpec(0.9f, 0.3f))
        assertEquals(value, spring.value, 0f)
        assertEquals(velocity, spring.velocity, 0f)
        spring.advance(10f)
        assertTrue(abs(spring.value) < 0.001f)
        assertTrue(abs(spring.velocity) < 0.001f)
    }

    @Test
    fun liquidCoverageRemainsStableAcrossRightAndBottomTextureGridBoundaries() {
        listOf(101.4f, 101.7f, 101.9f, 101.99f, 102.01f, 102.2f).forEach { extent ->
            listOf(false, true).forEach { vertical ->
                val bounds = if (vertical) Rect(0f, 0f, 81.9f, extent) else Rect(0f, 0f, extent, 81.9f)
                val field = requireNotNull(LiquidMenuContour(
                    bounds, Offset(10f, 10f), null, Offset.Zero, 1f,
                ).sampledField())
                val point = if (vertical) Offset(40f, extent - 0.1f) else Offset(extent - 0.1f, 40f)
                val distance = field.distance(point.x, point.y)
                // Match the portal's forward-difference coverage at a straight edge.
                val aa = abs(field.distance(point.x + 1f, point.y) - distance) +
                    abs(field.distance(point.x, point.y + 1f) - distance)
                val label = "extent=$extent vertical=$vertical"
                assertEquals("$label keeps its outward derivative", 1f, aa, 0.002f)
                assertEquals("$label keeps subpixel coverage", 0.6f,
                    (-distance / aa + 0.5f).coerceIn(0f, 1f), 0.002f)
            }
        }
    }

    @Test
    fun tallHistoryPanelKeepsTheButtonConnectedThroughoutTheJoin() {
        val motion = LiquidMenuMorphMotion()
        val workspace = LiquidMenuContourWorkspace()
        motion.initialize(Rect(10f, 54f, 66f, 110f), Rect(24f, 60f, 262f, 744f), 34f)
        motion.retarget(true)
        repeat(24) { frame ->
            motion.advanceBy(1f / 120f)
            val skin = motion.frame.surfaceContour(Offset.Zero, hasPreview = true)
            val field = workspace.gaussianField(skin) ?: return@repeat
            var loops = 0
            field.traceBoundary { _, _, move -> if (move) loops++ }
            assertEquals("History menu disconnected at frame $frame", 1, loops)
        }
    }

    @Test
    fun tallMenuCornersFollowTheOpticalFieldBetweenSamples() {
        val workspace = LiquidMenuContourWorkspace()
        val bounds = Rect(0f, 0f, 238f, 684f)
        val contour = LiquidMenuContour(bounds, Offset(34f, 34f), null, Offset.Zero, 0f)
        val points = workspace.vertices(contour, bounds.size)
        val controls = workspace.controlPoints(contour, bounds.size)
        repeat(points.size / 2) { segment ->
            for (fraction in 1..7) {
                val (x, y) = cubicVector(points, controls, segment, fraction / 8.0)
                assertEquals("Visible corner must follow the optical field", 0f, contour.distance(x.toFloat(), y.toFloat()), .25f)
            }
        }
    }

    @Test
    fun glassJoinFollowsTheFilteredEdgeThroughAReentrantCurve() {
        val button = Rect(16f, 698f, 184f, 732f)
        val menu = Rect(16f, 188f, 254f, 732f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(button, menu, 34f)
        motion.retarget(true)
        motion.advanceBy(.05f)
        motion.retarget(false)
        val contour = motion.frame.surfaceContour(Offset.Zero, hasPreview = true)
        val field = requireNotNull(contour.sampledField())
        var previous = Offset.Zero
        var start = Offset.Zero
        var loops = 0
        field.traceBoundary { x, y, move ->
            val point = Offset(x, y)
            if (move) {
                loops++
                start = point
            } else {
                val midpoint = (previous + point) * .5f
                assertEquals("The clip must follow the optical edge", 0f, contour.distance(midpoint), .25f)
            }
            previous = point
        }
        assertEquals(1, loops)
        assertEquals(start.x, previous.x, .001f)
        assertEquals(start.y, previous.y, .001f)
    }

    @Test
    fun cachedContourPreservesSubpixelRootsAcrossOvershootAndReversal() {
        var evaluations = 0L
        var sampledFrames = 0
        var maximumError = 0f
        listOf(
            source to destination,
            Rect(784f, 155f, 1072f, 287f) to Rect(358f, 155f, 1072f, 779f),
        ).forEach { (source, destination) ->
            val motion = motion(source, destination)
            val workspace = LiquidMenuContourWorkspace()
            motion.retarget(true)
            repeat(180) { index ->
                if (index == 72 || index == 120) motion.retarget(false)
                if (index == 84) motion.retarget(true)
                motion.advanceBy(1f / 120f)
                if (index % 3 != 0) return@repeat
                val frame = motion.frame
                val skin = contour(frame)
                val outgoing = requireNotNull(frame.sourceLobe)
                val size = Size(
                    maxOf(frame.bounds.right, outgoing.right) - minOf(frame.bounds.left, outgoing.left),
                    maxOf(frame.bounds.bottom, outgoing.bottom) - minOf(frame.bounds.top, outgoing.top),
                )
                val beforeEvaluations = workspace.totalFieldEvaluations
                val vertices = workspace.vertices(skin, size)
                evaluations += workspace.totalFieldEvaluations - beforeEvaluations
                sampledFrames++
                val unchangedEvaluations = workspace.totalFieldEvaluations
                assertSame("Stable geometry reuses the numeric contour", vertices, workspace.vertices(skin.copy(), size))
                assertEquals(unchangedEvaluations, workspace.totalFieldEvaluations)
                val sourceArea = outgoing.width * outgoing.height
                val incomingArea = frame.bounds.width * frame.bounds.height
                val center = (outgoing.center * sourceArea + frame.bounds.center * incomingArea) / (sourceArea + incomingArea)
                repeat(96) { ray ->
                    val angle = ray * (2.0 * PI / 96.0)
                    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    var low = 0f
                    var high = hypot(size.width, size.height)
                    repeat(25) {
                        val radius = (low + high) / 2f
                        if (skin.distance(center + direction * radius) <= 0f) low = radius else high = radius
                    }
                    val expected = center + direction * ((low + high) / 2f)
                    val actual = Offset(vertices[ray * 2], vertices[ray * 2 + 1])
                    val error = (actual - expected).getDistance()
                    maximumError = maxOf(maximumError, error)
                    assertTrue("A certified root stays subpixel at frame $index, ray $ray: $error", error <= 0.08f)
                }
            }
        }
        val previousEvaluations = sampledFrames.toLong() * 96 * 14
        assertTrue("Root certification uses fewer field evaluations than blind bisection",
            evaluations < previousEvaluations * 0.8)
        println("Liquid contour: $evaluations / $previousEvaluations field evaluations; max error $maximumError px")
    }

    @Test
    fun gaussianFieldReusesGrowthCapacityAndReleasesInactiveBuffers() {
        val field = LiquidMenuGaussianField()
        fun activeMenu(width: Float) = LiquidMenuContour(
            Rect(0f, 0f, width, 548f), Offset(34f, 34f), null, Offset.Zero, 1f,
        )
        // Exercise an actual growth before measuring retained capacity, as a menu does while
        // expanding. Exact-size allocation would still replace the backing on the next +2px.
        assertSame(field, field.update(activeMenu(236f)))
        assertSame(field, field.update(activeMenu(238f)))
        val backing = field.rgba
        val grown = activeMenu(240f)
        assertSame(field, field.update(grown))
        assertSame("A small extent increase reuses the amortized backing", backing, field.rgba)
        assertEquals("Gaussian convolution preserves a linear straight-edge distance",
            -1f, field.distance(grown.incoming.center.x, 1f), 0.002f)

        // Zero sigma and a positive sigma whose discrete kernel becomes identity are separate
        // early-return paths. Both must release the dense transition grid while the menu rests.
        listOf(0f, 0.01f).forEach { inactiveSigma ->
            assertNull("Sigma $inactiveSigma has no active discrete Gaussian",
                field.update(grown.copy(smoothing = inactiveSigma)))
            assertTrue("Sigma $inactiveSigma releases the CPU backing", field.rgba.isEmpty())
            assertSame("Reopening rebuilds the reusable field", field, field.update(grown))
            assertEquals("Reopening after sigma $inactiveSigma keeps the physical field",
                -1f, field.distance(grown.incoming.center.x, 1f), 0.002f)
        }
    }

    @Test
    fun restingMenuCornerTangentsAndCurvatureDoNotDependOnMenuHeight() {
        val workspace = LiquidMenuContourWorkspace()
        listOf(1f, 3f).forEach { density ->
            listOf(152f, 437f, 532f, 548f, 578f).forEach { height ->
                val bounds = Rect(0f, 0f, 238f * density, height * density)
                val skin = LiquidMenuContour(bounds, Offset(34f * density, 34f * density), null, Offset.Zero, 0f)
                val vertices = workspace.vertices(skin, bounds.size)
                val controls = workspace.controlPoints(skin, bounds.size)
                fun diagonalDifference(segment: Int, t: Double): Double {
                    val (x, y) = cubicVector(vertices, controls, segment, t)
                    return (bounds.right - x) - (bounds.bottom - y)
                }
                // The scalar corner is symmetric under exchanging its physical X/Y insets.
                // Find that geometric diagonal independently of the polar sample locations.
                val segment = (0 until 24).first {
                    diagonalDifference(it, 0.0) <= 0.0 && diagonalDifference(it, 1.0) >= 0.0
                }
                var low = 0.0
                var high = 1.0
                repeat(48) {
                    val t = (low + high) / 2.0
                    if (diagonalDifference(segment, t) < 0.0) low = t else high = t
                }
                val t = (low + high) / 2.0
                val (dx, dy) = cubicVector(vertices, controls, segment, t, derivative = 1)
                val (ddx, ddy) = cubicVector(vertices, controls, segment, t, derivative = 2)
                val angle = atan2(abs(dy), abs(dx)) * 180.0 / PI
                val speed = hypot(dx, dy)
                val curvature = abs(dx * ddy - dy * ddx) / (speed * speed * speed)
                val label = "238x$height at density $density"
                assertEquals("$label keeps the diagonal tangent symmetric", 45.0, angle, 0.75)
                // Analytic one-sided curvature of the native scalar polynomial at r=34.
                // It is not 1/r; tiny coefficient-fit error makes a central Hessian at the
                // exact diagonal an unstable oracle, so use this independent analytic value.
                val nativeCurvature = 0.03305453160755543 / density
                assertEquals("$label keeps the native physical corner curvature",
                    nativeCurvature, curvature, nativeCurvature * 0.15)
            }
        }
    }

    @Test
    fun restingMenuStraightSegmentsStayInsideTheirOwnUnequallySpacedChords() {
        val workspace = LiquidMenuContourWorkspace()
        listOf(1f, 3f).forEach { density ->
            listOf(152f, 437f, 532f, 548f, 578f).forEach { height ->
                val bounds = Rect(0f, 0f, 238f * density, height * density)
                val skin = LiquidMenuContour(bounds, Offset(34f * density, 34f * density), null, Offset.Zero, 0f)
                val vertices = workspace.vertices(skin, bounds.size)
                val controls = workspace.controlPoints(skin, bounds.size)
                val cornerBand = 34f * density * 1.5286649465560913f + 0.125f
                var straightSegments = 0
                var shortestChord = Double.POSITIVE_INFINITY
                var longestChord = 0.0
                repeat(96) { segment ->
                    val start = segment * 2
                    val end = (segment + 1) % 96 * 2
                    val x0 = vertices[start].toDouble()
                    val y0 = vertices[start + 1].toDouble()
                    val x1 = vertices[end].toDouble()
                    val y1 = vertices[end + 1].toDouble()
                    val vertical = abs(x0 - x1) < 0.08 &&
                        (abs(x0) < 0.08 || abs(x0 - bounds.right) < 0.08) &&
                        minOf(y0, y1) > cornerBand && maxOf(y0, y1) < bounds.bottom - cornerBand
                    val horizontal = abs(y0 - y1) < 0.08 &&
                        (abs(y0) < 0.08 || abs(y0 - bounds.bottom) < 0.08) &&
                        minOf(x0, x1) > cornerBand && maxOf(x0, x1) < bounds.right - cornerBand
                    if (!vertical && !horizontal) return@repeat
                    straightSegments++
                    val chord = hypot(x1 - x0, y1 - y0)
                    shortestChord = minOf(shortestChord, chord)
                    longestChord = maxOf(longestChord, chord)
                    val label = "238x$height density $density segment $segment"
                    val control = segment * 4
                    listOf(controls[control] to controls[control + 1], controls[control + 2] to controls[control + 3]).forEach { (x, y) ->
                        assertTrue("$label has finite controls", x.isFinite() && y.isFinite())
                        assertTrue("$label keeps each control in its own X interval",
                            x.toDouble() in (minOf(x0, x1) - 0.08)..(maxOf(x0, x1) + 0.08))
                        assertTrue("$label keeps each control in its own Y interval",
                            y.toDouble() in (minOf(y0, y1) - 0.08)..(maxOf(y0, y1) + 0.08))
                    }
                    repeat(9) { sample ->
                        val (x, y) = cubicVector(vertices, controls, segment, sample / 8.0)
                        assertTrue("$label does not overshoot its straight X interval",
                            x in (minOf(x0, x1) - 0.08)..(maxOf(x0, x1) + 0.08))
                        assertTrue("$label does not overshoot its straight Y interval",
                            y in (minOf(y0, y1) - 0.08)..(maxOf(y0, y1) + 0.08))
                    }
                }
                assertTrue("The fixture must exercise straight contour segments", straightSegments > 0)
                assertTrue("Polar rays must exercise unequal physical chord lengths", longestChord > shortestChord * 1.2)
            }
        }
    }

    @Test
    fun singleLobeReflectionsMatchTheFullContinuousContour() {
        val single = LiquidMenuContourWorkspace()
        val full = LiquidMenuContourWorkspace()
        for (height in listOf(152f, 548f)) {
            val bounds = Rect(11.25f, -24.5f, 249.25f, height - 24.5f)
            val radii = Offset(58f, 34f)
            val skin = LiquidMenuContour(bounds, radii, null, Offset.Zero, 0f)
            // A zero-smoothing union with an identical lobe has the same boundary,
            // but the union solver samples every ray and tangent independently.
            val union = skin.copy(outgoing = bounds, outgoingRadii = radii)
            assertArrayEquals(full.vertices(union, bounds.size), single.vertices(skin, bounds.size), 0.065f)
            assertArrayEquals(full.controlPoints(union, bounds.size), single.controlPoints(skin, bounds.size), 0.1f)
            assertTrue(single.fieldEvaluations < full.fieldEvaluations / 2)
        }
    }

    private fun cubicVector(
        vertices: FloatArray,
        controls: FloatArray,
        segment: Int,
        t: Double,
        derivative: Int = 0,
    ): Pair<Double, Double> {
        val start = segment * 2
        val end = (segment + 1) % (vertices.size / 2) * 2
        val control = segment * 4
        fun coordinate(axis: Int): Double {
            val a = vertices[start + axis].toDouble()
            val b = controls[control + axis].toDouble()
            val c = controls[control + 2 + axis].toDouble()
            val d = vertices[end + axis].toDouble()
            return when (derivative) {
                1 -> 3 * (1 - t) * (1 - t) * (b - a) + 6 * (1 - t) * t * (c - b) + 3 * t * t * (d - c)
                2 -> 6 * (1 - t) * (c - 2 * b + a) + 6 * t * (d - 2 * c + b)
                else -> (1 - t) * (1 - t) * (1 - t) * a + 3 * (1 - t) * (1 - t) * t * b +
                    3 * (1 - t) * t * t * c + t * t * t * d
            }
        }
        return coordinate(0) to coordinate(1)
    }

    private fun assertSingleSkin(skin: LiquidMenuContour, sourceHeight: Float, label: String) {
        val bounds = skin.exteriorBounds()
        val step = minOf(sourceHeight / 12f, maxOf(bounds.width, bounds.height) / 96f).coerceAtLeast(1f)
        val columns = ceil(bounds.width / step).toInt() + 1
        val rows = ceil(bounds.height / step).toInt() + 1
        val inside = BooleanArray(columns * rows)
        var seed = -1
        var count = 0
        repeat(rows) { row ->
            repeat(columns) { column ->
                val distance = skin.distance(bounds.left + column * step, bounds.top + row * step)
                assertTrue("$label has a finite physical field", distance.isFinite())
                if (distance < 0f) {
                    val index = row * columns + column
                    inside[index] = true
                    if (seed < 0) seed = index
                    count++
                }
            }
        }
        assertTrue("$label retains a visible skin", seed >= 0)
        val queue = IntArray(count)
        var head = 0
        var tail = 1
        queue[0] = seed
        inside[seed] = false
        while (head < tail) {
            val index = queue[head++]
            val row = index / columns
            val column = index % columns
            for (dy in -1..1) for (dx in -1..1) {
                val y = row + dy
                val x = column + dx
                if (x !in 0 until columns || y !in 0 until rows) continue
                val neighbor = y * columns + x
                if (inside[neighbor]) {
                    inside[neighbor] = false
                    queue[tail++] = neighbor
                }
            }
        }
        assertEquals("$label has one connected physical skin", count, tail)
    }

    private fun contour(frame: LiquidMenuMorphFrame, workspace: LiquidMenuContourWorkspace? = null) = LiquidMenuContour(
        frame.bounds, Offset(frame.radiusX, frame.radiusY), frame.sourceLobe,
        Offset(frame.sourceRadiusX, frame.sourceRadiusY), frame.smoothing, workspace, unionSmoothness = 0f,
    )

    private fun assertCornersFit(frame: LiquidMenuMorphFrame) {
        // Screen-space Rect endpoints can round independently at fractional positions.
        assertTrue("Horizontal radius ${frame.radiusX} fits ${frame.bounds}",
            frame.radiusX in 0f..(frame.bounds.width / 2f + 0.001f))
        assertTrue("Vertical radius ${frame.radiusY} fits ${frame.bounds}",
            frame.radiusY in 0f..(frame.bounds.height / 2f + 0.001f))
    }

    private fun motion(
        source: Rect = this.source,
        destination: Rect = this.destination,
    ) = LiquidMenuMorphMotion().also {
        it.initialize(source, destination, targetRadius = 102f, density = 3f)
    }

    private fun assertRectEquals(expected: Rect, actual: Rect, tolerance: Float = 0.001f) {
        assertEquals(expected.left, actual.left, tolerance)
        assertEquals(expected.top, actual.top, tolerance)
        assertEquals(expected.right, actual.right, tolerance)
        assertEquals(expected.bottom, actual.bottom, tolerance)
    }
}
