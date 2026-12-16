package com.mobilador.ff.domain.engine

import com.mobilador.ff.Assert
import com.mobilador.ff.Test
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.ReferenceArea

class ScreenGeometryTest {

    @Test
    fun fullScreenAreaMatchesDimensions() {
        val geo = ScreenGeometry(1920, 1080)
        val area = geo.area(ReferenceArea.FULL_SCREEN)
        Assert.assertEquals(0f, area.left)
        Assert.assertEquals(0f, area.top)
        Assert.assertEquals(1920f, area.width)
        Assert.assertEquals(1080f, area.height)
    }

    @Test
    fun safeAreaSubtractsInsets() {
        val geo = ScreenGeometry(1920, 1080, insetLeft = 50, insetTop = 100, insetRight = 50, insetBottom = 80)
        val area = geo.area(ReferenceArea.SAFE_AREA)
        Assert.assertEquals(50f, area.left)
        Assert.assertEquals(100f, area.top)
        Assert.assertEquals(1820f, area.width)   // 1920 - 50 - 50
        Assert.assertEquals(900f, area.height)    // 1080 - 100 - 80
    }

    @Test
    fun toPixelsCenterFullScreen() {
        val geo = ScreenGeometry(1920, 1080)
        val center = NormalizedPoint(0.5f, 0.5f)
        val (px, py) = geo.toPixels(center, ReferenceArea.FULL_SCREEN)
        Assert.assertEquals(960f, px)
        Assert.assertEquals(540f, py)
    }

    @Test
    fun toPixelsOrigin() {
        val geo = ScreenGeometry(1920, 1080)
        val origin = NormalizedPoint(0.0f, 0.0f)
        val (px, py) = geo.toPixels(origin, ReferenceArea.FULL_SCREEN)
        Assert.assertEquals(0f, px)
        Assert.assertEquals(0f, py)
    }

    @Test
    fun toPixelsBottomRight() {
        val geo = ScreenGeometry(1920, 1080)
        val br = NormalizedPoint(1.0f, 1.0f)
        val (px, py) = geo.toPixels(br, ReferenceArea.FULL_SCREEN)
        Assert.assertEquals(1919f, px)   // clamped to width-1
        Assert.assertEquals(1079f, py)   // clamped to height-1
    }

    @Test
    fun toPixelsSafeAreaWithInsets() {
        val geo = ScreenGeometry(1000, 500, insetLeft = 100, insetTop = 50, insetRight = 100, insetBottom = 50)
        // safe area: left=100, top=50, width=800, height=400
        val center = NormalizedPoint(0.5f, 0.5f)
        val (px, py) = geo.toPixels(center, ReferenceArea.SAFE_AREA)
        // x = 100 + 0.5 * 800 = 500
        // y = 50 + 0.5 * 400 = 250
        Assert.assertEquals(500f, px)
        Assert.assertEquals(250f, py)
    }

    @Test
    fun toNormalizedRoundTrip() {
        val geo = ScreenGeometry(1920, 1080)
        val original = NormalizedPoint(0.3f, 0.7f)
        val (px, py) = geo.toPixels(original, ReferenceArea.FULL_SCREEN)
        val back = geo.toNormalized(px, py, ReferenceArea.FULL_SCREEN)
        Assert.assertTrue("x roundtrip", Math.abs(back.x - original.x) < 0.01f)
        Assert.assertTrue("y roundtrip", Math.abs(back.y - original.y) < 0.01f)
    }

    @Test
    fun toNormalizedClampsTo01() {
        val geo = ScreenGeometry(1920, 1080)
        val result = geo.toNormalized(-100f, 2000f, ReferenceArea.FULL_SCREEN)
        Assert.assertTrue("x >= 0", result.x >= 0.0f)
        Assert.assertTrue("x <= 1", result.x <= 1.0f)
        Assert.assertTrue("y >= 0", result.y >= 0.0f)
        Assert.assertTrue("y <= 1", result.y <= 1.0f)
    }

    @Test
    fun toPixelsClampsBeyondScreen() {
        val geo = ScreenGeometry(1920, 1080)
        val edge = NormalizedPoint(1.0f, 1.0f)
        val (px, py) = geo.toPixels(edge, ReferenceArea.FULL_SCREEN)
        Assert.assertTrue("px < width", px < 1920f)
        Assert.assertTrue("py < height", py < 1080f)
    }

    @Test
    fun zeroInsetsFullScreenEqualsSafeArea() {
        val geo = ScreenGeometry(1920, 1080)
        val full = geo.area(ReferenceArea.FULL_SCREEN)
        val safe = geo.area(ReferenceArea.SAFE_AREA)
        Assert.assertEquals(full.width, safe.width)
        Assert.assertEquals(full.height, safe.height)
    }
}
