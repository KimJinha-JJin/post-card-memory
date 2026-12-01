package com.postcardmemory.utils

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 149일차 C4 라벨 재질 엔진(LabelMaterialShading)을 HTML 목업의 실제 계산과 숫자로 대조한다.
 *
 * 아래 기준값은 승인된 목업(docs/ai/mockups/day149-label-embossing-study.html)의
 * hash2·vnoise·grain·boxesForGauss·blur·drawPhysicalText 소스를 그대로 Node로 실행해
 * 얻은 값이다(캔버스만 배열 대역으로 바꿈). 브라우저 글꼴 차이를 빼려고 글자 마스크는
 * 작은 합성 배열을 쓴다 — 계산 과정(노이즈 정수 연산·블러·법선·백화·명암·반사·요철)이
 * 목업과 같은지를 본다.
 */
class LabelMaterialShadingTest {

    @Test
    fun c4Values_matchApprovedMockup() {
        assertEquals(0.045, LabelMaterialC4.SIGMA_EM, 0.0)
        assertEquals(0.098, LabelMaterialC4.HEIGHT_EM, 0.0)
        assertEquals(0.55, LabelMaterialC4.LIT, 0.0)
        assertEquals(0.62, LabelMaterialC4.DARK, 0.0)
        assertEquals(0.76, LabelMaterialC4.OUTSIDE, 0.0)
        assertEquals(0.17, LabelMaterialC4.OUTSIDE_LIT, 0.0)
        assertEquals(0.008, LabelMaterialC4.EDGE_EM, 0.0)
        assertEquals(0.79, LabelMaterialC4.CORE, 0.0)
        assertEquals(0.24, LabelMaterialC4.EDGE_BOOST, 0.0)
        assertEquals(0.14, LabelMaterialC4.HAZE, 0.0)
        assertEquals(0.28, LabelMaterialC4.SPEC, 0.0)
        assertEquals(24.0, LabelMaterialC4.SHININESS, 0.0)
        assertEquals(0.05, LabelMaterialC4.GRAIN, 0.0)
        assertEquals(0.12, LabelMaterialC4.WHITEN_VAR, 0.0)
        assertEquals(0.062, LabelMaterialC4.GRAIN_COARSE_EM, 0.0)
        assertEquals(0.062, LabelMaterialC4.WHITEN_CELL_EM, 0.0)
        assertEquals(0.026, LabelMaterialC4.GRAIN_FINE_EM, 0.0)
        assertEquals(0.35, LabelMaterialC4.GRAIN_FINE_WEIGHT, 0.0)
        assertEquals(0.4, LabelMaterialC4.GRAIN_ON_LETTER, 0.0)
        assertEquals(149, LabelMaterialC4.SEED)
        assertEquals(7, LabelMaterialC4.FINE_SEED_OFFSET)
        assertEquals(21, LabelMaterialC4.WHITEN_SEED_OFFSET)
    }

    @Test
    fun hash2_matchesJsImulAndUnsignedShift() {
        assertEquals(0.9611158037933325, LabelMaterialShading.hash2(0, 0, 149), 1e-15)
        assertEquals(0.09643882724839235, LabelMaterialShading.hash2(1, 0, 149), 1e-15)
        assertEquals(0.4884581620545262, LabelMaterialShading.hash2(-1, 5, 156), 1e-15)
        assertEquals(0.41179251959821966, LabelMaterialShading.hash2(123456, -98765, 170), 1e-15)
        assertEquals(0.23582931403904905, LabelMaterialShading.hash2(2147483, 7, 149), 1e-15)
    }

    @Test
    fun valueNoise_matchesMockup() {
        assertEquals(0.689315304492279, LabelMaterialShading.valueNoise(0.25, 0.75, 149), 1e-12)
        assertEquals(0.6256675811020349, LabelMaterialShading.valueNoise(3.5, -2.25, 156), 1e-12)
        assertEquals(0.4804244833326163, LabelMaterialShading.valueNoise(-7.125, 10.5, 170), 1e-12)
        assertEquals(0.5370175422155327, LabelMaterialShading.valueNoise(100.9, 0.01, 149), 1e-12)
    }

    @Test
    fun grain_matchesMockupC4Cells() {
        assertEquals(0.1314908977955579, LabelMaterialShading.grain(0.1, 0.2), 1e-12)
        assertEquals(-0.402181714039665, LabelMaterialShading.grain(1.37, 0.44), 1e-12)
        assertEquals(0.2922772311656038, LabelMaterialShading.grain(5.0, 1.85), 1e-12)
        assertEquals(-0.37300748588634386, LabelMaterialShading.grain(-0.3, 0.9), 1e-12)
    }

    @Test
    fun boxesForGauss_matchesMockup() {
        assertArrayEquals(intArrayOf(3, 3, 5), LabelMaterialShading.boxesForGauss(1.8, 3))
        assertArrayEquals(intArrayOf(1, 1, 3), LabelMaterialShading.boxesForGauss(0.72, 3))
        assertArrayEquals(intArrayOf(7, 9, 9), LabelMaterialShading.boxesForGauss(4.05, 3))
        assertArrayEquals(intArrayOf(21, 21, 23), LabelMaterialShading.boxesForGauss(10.8, 3))
    }

    @Test
    fun blur_matchesMockupFloat32Result() {
        val w = 12
        val h = 7
        val src = FloatArray(w * h) { i -> ((i * 37) % 11) / 10f }
        val expected = floatArrayOf(0.11081481724977493f, 0.16118519008159637f, 0.21481481194496155f, 0.24716049432754517f, 0.2648888826370239f, 0.27303704619407654f, 0.27249380946159363f, 0.2621728479862213f, 0.2406419813632965f, 0.20395062863826752f, 0.1486913561820984f, 0.09886419773101807f, 0.16118519008159637f, 0.23422221839427948f, 0.3113086521625519f, 0.3558518588542938f, 0.3767407238483429f, 0.38232097029685974f, 0.3759506046772003f, 0.35871604084968567f, 0.32913580536842346f, 0.2809876501560211f, 0.2069629728794098f, 0.14029629528522491f, 0.21481482684612274f, 0.3113086521625519f, 0.41155555844306946f, 0.4656296372413635f, 0.4860246777534485f, 0.48577776551246643f, 0.47249382734298706f, 0.4494321048259735f, 0.4149135649204254f, 0.3585185408592224f, 0.26765432953834534f, 0.18444444239139557f, 0.24029630422592163f, 0.34696295857429504f, 0.4551111161708832f, 0.508197546005249f, 0.5211851596832275f, 0.5112098455429077f, 0.49037036299705505f, 0.4651851952075958f, 0.4337283968925476f, 0.3812839686870575f, 0.2893333435058594f, 0.20350617170333862f, 0.23219753801822662f, 0.33392593264579773f, 0.4345185160636902f, 0.47866666316986084f, 0.48232096433639526f, 0.4641481339931488f, 0.4394567906856537f, 0.41639506816864014f, 0.39318516850471497f, 0.3521481454372406f, 0.27180248498916626f, 0.19476543366909027f, 0.1850864291191101f, 0.26548147201538086f, 0.34340742230415344f, 0.37432098388671875f, 0.3717036843299866f, 0.35229629278182983f, 0.3301728367805481f, 0.31293827295303345f, 0.2987160384654999f, 0.27180248498916626f, 0.21269135177135468f, 0.15441974997520447f, 0.13471604883670807f, 0.19244444370269775f, 0.2469135820865631f, 0.2656296193599701f, 0.2598518431186676f, 0.24301233887672424f, 0.2267160564661026f, 0.2163950651884079f, 0.21022221446037292f, 0.19476543366909027f, 0.15441974997520447f, 0.11298765242099762f)
        val actual = LabelMaterialShading.blur(src, w, h, 1.8)
        assertArrayEquals(expected, actual, 1e-6f)
    }

    @Test
    fun blur_belowThresholdSigma_returnsCopyNotSameArray() {
        val src = floatArrayOf(0f, 1f, 0.5f, 0.25f)
        val out = LabelMaterialShading.blur(src, 2, 2, 0.3)
        assertArrayEquals(src, out, 0f)
        assertTrue(out !== src)
    }

    private val sceneW = 24
    private val sceneH = 14
    private val sceneMaskAlpha = intArrayOf(0, 0, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 200, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 128, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)

    private fun sceneMask(): FloatArray = FloatArray(sceneMaskAlpha.size) { sceneMaskAlpha[it] / 255f }

    private fun decode(hex: String): IntArray =
        IntArray(hex.length / 8) { java.lang.Long.parseLong(hex.substring(it * 8, it * 8 + 8), 16).toInt() }

    private class Case(val name: String, val px: Double, val textArgb: Int, val input: String, val expected: String)

    private val cases = listOf(
        Case(
            "darkTape_px40", 40.0, 0xF3F1EA or (0xFF shl 24),
            "0028282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c28298c282828",
            "0028282aff302f30ffb8b6b2ff312e30ff322e2fff2e2e2eff2e2d2fff302e2fff322f2fff353133ff323233ff333232" +
            "ff333133ff343132ff332f2fff2e2e30ff2e2d2eff2e2c2cff2e2b2dff2e2a2bff292929ff29282aff292728ff2a2727" +
            "ff302c2eff2b2b2cff2d2c2cffb5b3afff322f30ff353131ff323234ff333233ff333131ff343133ff353132ff303030" +
            "ff313032ff312f30ff312e2eff302d2eff2b2b2cff2b2a2aff2b292bff2c292aff2d2929ff28282aff282728ff292727" +
            "ff2e2b2dff2f2b2cff2c2c2cff2f2e30ffc1c0bcff3d3a3aff3e3b3cff363637ff333232ff313031ff312e2fff312d2d" +
            "ff2c2c2eff2c2b2cff2c2a2aff2c292bff2d292aff282828ff29282aff2a2829ff2c2828ff2c282aff272728ff292828" +
            "ff2b292bff2c292aff2e2a2aff2c2c2eff343334ffd4d2ceffa9a7a5ffa3a19fff9c9b98ff999896ff989693ff979592" +
            "ff989593ff949390ff8d8c88ff878583ff858380ff827f7cff262628ff282728ff2a2828ff2b282aff2b2728ff282828" +
            "ff29282aff2a2829ff2d2a2aff312d2fff313132ff393838ffa5a4a2ffeeede9ffeeede8fff5f4eefff5f4eefff4f2ec" +
            "fff1f0e9fff0efe8fff2f0eafff3f1eaffe0ded8ff7d7b78ff282526ff262627ff282727ff2a282aff2a2728ff2b2727" +
            "ff272729ff292829ff2d2b2bff312e30ff332f30ff313131ff9b9a98ffe9e8e3ffeae9e5fff5f4effff6f5effff3f1ec" +
            "ffe6e5dfffe7e5dffff2f0eaffe7e5dfffd4d3ccff777572ff252325ff282425ff272727ff282729ff292728ff2a2727" +
            "ff2b2729ff282829ff2d2c2cff302e30ff312e2fff312d2dff959492ffeeede7ffebe9e5ffeae8e4ffe7e5dfffdbd9d4" +
            "ffcecdc8ffceccc6ffd3d1cbffcdcbc5ffbdbcb6ff6d6c69ff232123ff252324ff292525ff262628ff282728ff292727" +
            "ff2c292bff2d292aff2c2c2cff302f31ff2f2d2eff2e2b2bff918e8cfff5f3ecfff4f2ecffdfddd7ffcccac4ffbfbcb7" +
            "ffb3b1adffb0aea9ffb1afaaffadaba6ffa6a5a0ff656461ff212022ff232222ff272424ff2a2628ff272728ff292828" +
            "ff2b282bff2c292aff2f2b2bff2f2f31ff2e2d2eff2c2a2aff8e8c89fff3f1eaffe8e6e0ffcfcdc7ffbbb9b4ffb3b1ac" +
            "ffadaba7ffa8a7a2ffa4a29eff9e9d99ff9c9b96ff64625fff202021ff222222ff262424ff292628ff2b2728ff282828" +
            "ff29282aff2b292aff2e2b2bff312d2fff2b2b2cff2a2929ff8d8b88ffe4e2dbffd3d2ccffbebdb7ffadaba6ffafaea9" +
            "ffb4b2adffb0aea9ff9f9d99ff94938fff9a9994ff686664ff242122ff222223ff252424ff292729ff2b2829ff2c2828" +
            "ff28282aff292829ff2c2a2aff2e2b2dff2e2a2bff282828ff878583ff858481ff7e7c78ff706d6bff666563ff6b6a67" +
            "ff72716eff6f6d6bff63615fff5b5a59ff62615fff6d6c69ff252224ff272324ff252525ff282729ff2b292aff2c2929" +
            "ff2d292bff282829ff2a2929ff2b292bff2b2829ff2b2727ff262627ff252425ff242222ff242123ff242021ff202020" +
            "ff212021ff212020ff221f1fff232021ff202021ff232222ff262426ff282526ff2a2626ff28282aff2a292aff2b2929" +
            "ff2c292bff2c2829ff282828ff29282aff2a2829ff292727ff292628ff252526ff242323ff252325ff252323ff252222" +
            "ff222223ff222222ff242222ff252324ff272324ff242424ff272628ff292728ff2b2828ff2d292bff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff282829ff282728ff292727ff292628ff292627ff252525ff262527ff272526ff272424" +
            "ff282426ff242425ff252525ff272527ff282626ff2a2626ff272729ff292829ff2b2929ff2c292bff2c28298c282828"
        ),
        Case(
            "darkTape_px90", 90.0, 0xF3F1EA or (0xFF shl 24),
            "0028282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828" +
            "ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828" +
            "ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828" +
            "ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828ff2c282aff282829ff292828" +
            "ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c2829ff282828ff29282aff2a2829ff2b2828" +
            "ff2c282aff282829ff292828ff2a282aff2b2829ff2c2828ff28282aff292829ff2a2828ff2b282aff2c28298c282828",
            "0028282aff474647ff5d5b5aff605e5eff4e4a4bff343434ff313032ff302e2fff2f2c2cff302c2eff2c2c2dff2d2c2c" +
            "ff2e2c2eff2e2b2cff2f2b2bff2a2a2cff2b2a2bff2c2a2aff2d2a2cff2e2a2bff2a2a2aff2b2a2cff2c2a2bff2c2929" +
            "ff373335ff424142ff565554ff6c6a6aff615e5eff524f4fff3d3d3fff3d3c3dff3b3a3aff393638ff373334ff303030" +
            "ff2e2d2fff2d2b2cff2d2a2aff2d292bff282829ff292828ff2a282aff2b2829ff2c2828ff28282bff2a292aff2a2828" +
            "ff383537ff383435ff474747ff5d5c5dff737271ff716f6eff6d6a6aff636362ff61605fff5f5d5dff5c5959ff585554" +
            "ff515151ff4e4d4dff4c4a49ff4a4748ff484444ff3a3a39ff313032ff292728ff2a2727ff2c282aff282829ff282727" +
            "ff373537ff383536ff3c3838ff4d4d4eff636262ff7c7b79ff8d8b8aff9c9a98ffa4a4a1ffa4a2a0ffa19f9dff9d9b98" +
            "ff999694ff91908dff8c8b88ff878583ff787673ff595654ff39393aff272627ff282626ff2a2729ff2b2728ff262626" +
            "ff353436ff363435ff3a3737ff3d3a3bff4d4d4eff72706fffa6a4a2ffc7c5c2ffdad8d4ffdbdad7ffdbdad6ffdad8d3" +
            "ffd6d4cfffd0cec9ffcac9c3ffc1bfbaffa6a4a0ff74716fff454142ff252526ff262525ff282628ff292627ff292626" +
            "ff323234ff333233ff353333ff383537ff3a3637ff585857ff979694ffcfcdcaffeae9e4ffedece7ffeeede8ffedebe6" +
            "ffebe9e3ffe8e6e0ffdddbd5ffd4d2ccffb2b0acff797774ff424040ff282425ff252525ff262527ff282627ff282525" +
            "ff353133ff303031ff323131ff333133ff343132ff555150ff8f8e8cffc8c7c3ffe5e3deffe8e6e1ffe7e5e0ffe3e2dc" +
            "ffe1dfd9ffd9d7d1ffd1cfc9ffc9c8c2ffaaa9a4ff747370ff403e3eff262324ff282424ff252527ff272627ff272525" +
            "ff322f31ff322e2fff2e2e2eff2f2e30ff302e2fff4f4c4bff8a8785ffc2c1bdffe1dfdaffe3e1dcffe3e1dbffdddbd5" +
            "ffd4d2ccffcccac4ffc4c2bdffbebcb7ffa2a09cff6f6e6cff3d3c3dff242323ff262424ff282526ff252526ff252525" +
            "ff302e30ff2f2c2dff302c2cff2c2c2eff2c2b2cff4b4948ff868482ffc1bebaffe0ded8ffe1e0d9ffdddbd5ffd6d4ce" +
            "ffcccac5ffc2c1bbffbab9b3ffb4b2adff9a9995ff6d6a68ff3b3b3bff232223ff252323ff272426ff292526ff242424" +
            "ff2d2c2eff2c2a2bff2d2a2aff2e2a2cff2a2a2bff484746ff7a7876ffaaa7a3ffbcbab5ffbab8b3ffb6b5b0ffb1afaa" +
            "ffaaa8a3ffa2a09cff9a9995ff959490ff858380ff615f5dff3c393aff222223ff242323ff262426ff282526ff282525" +
            "ff2b2b2dff2a292aff2b2929ff2c292bff2d292aff3c3c3bff595857ff757371ff7d7b78ff7c7a78ff787775ff767471" +
            "ff72706eff6e6c6aff6a6865ff666563ff5e5d5bff484745ff333132ff252223ff232323ff252426ff272526ff282525" +
            "ff2e2a2cff282829ff292828ff2b292bff2c292aff363232ff3b3a3cff444343ff434140ff434041ff423f3eff3e3e3d" +
            "ff3d3c3dff3c3a3aff3b3938ff3b3838ff383837ff313030ff2b292bff252223ff272323ff252526ff272627ff272525" +
            "ff2c292bff2c2829ff282828ff29282aff2b292aff2b2828ff2b2729ff262627ff262525ff252425ff252323ff252222" +
            "ff212123ff222122ff222121ff232122ff242122ff222222ff232224ff252324ff272424ff292527ff262627ff272626" +
            "ff292729ff292728ff2a2626ff262628ff262526ff262424ff262325ff252122ff202020ff1f1f20ff1f1e1eff1f1d1d" +
            "ff201d1eff1d1d1dff1d1d1dff1f1d1fff201e1fff221f1fff202022ff222122ff252323ff272426ff2926278c262626"
        ),
        Case(
            "lightTape_px40", 40.0, 0x2B2825 or (0xFF shl 24),
            "00ebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83a" +
            "ffecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83a" +
            "ffeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83a" +
            "ffebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83a" +
            "ffecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83a" +
            "ffeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83a" +
            "ffebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83a" +
            "ffecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83a" +
            "ffeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83a" +
            "ffebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83a" +
            "ffecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83a" +
            "ffeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83a" +
            "ffebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83a" +
            "ffecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83a" +
            "ffeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83affedc83cffeec83bffefc83a" +
            "ffebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83affefc83cffebc83bffecc83a" +
            "ffedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83bffebc83affecc83cffedc83bffeec83a" +
            "ffefc83cffebc83bffecc83affedc83cffeec83bffefc83affebc83cffecc83bffedc83affeec83cffefc83b8cebc83a",
            "00ebc83cfff1cd42ff675e41ffe9c643ffedc842ffebca41ffeac843ffebc843ffedc943fff5d048fff5d348fff5d246" +
            "fff5d148fff4cf46fff2cc44ffecca44ffeecb42fff2cd40fff4ce40fff6ce3efff0cc3cffedc93cffe8c43affe9c439" +
            "fff5ce41ffecca3fffebc83fff645b3dffeeca43ffeeca44ffeccb48ffecca47ffedcb46fff2ce49fff4cf48ffefcd46" +
            "ffeecc48fff0cc46fff0cb44fff0ca44ffedcb42fff0cd3ffff1cb3ffff3cc3dfff5cd3cffebc83cffe7c43affe7c339" +
            "fff2cc40fff3cc3fffedca3effeecb43ff70674bfff5d24dfff3cf50ffedcd4dffedcc49ffefcc49fff1cd47ffefca45" +
            "ffe6c645ffe8c644ffe9c642ffe9c542ffedc740ffedca3effeac63effecc73dfff1cb3cfff0c93dffe6c43affeac639" +
            "ffefca3efff1cb3efff1ca3dffeecb42fff1ce48ff867f67ffad9e6bffa99964ffa19259ff9f8f54ff9e8d50ff9c8a4d" +
            "ff9a884cff98874aff978647ff958343ff927f3dff8d7a39ffe1c03dffe7c43cffecc73bffeec83cffebc43affe8c639" +
            "ffe9c53cffeec93cfff2cc3efff4ce43ffeecd47ffedcd4cffaa9c68ff848281ff797775ff696765ff5f5c5aff5a5755" +
            "ff575552ff52504eff4c4947ff423f3cff3d3b38ff867537ffdbb83bffdebe3bffe7c43bffebc73cffeac53affebc439" +
            "ffe5c33bffecc83cfff5d03ffff6d045fff0cb45ffebcb47ffa19159ff7a7876ff848381ff787674ff64615fff595755" +
            "ff54514fff4b4946ff413e3bff3c3936ff393734ff7e6e35ffd0b039ffd9b639ffe3c13affe8c53cffe8c43affe9c439" +
            "ffecc53bffebc83cfff3ce3ffff3cf45fff0cc45fff0cb45ff9c8c4fff615f5dff6b6967ff696765ff54514fff464341" +
            "ff403d3aff353230ff33302eff34312fff34312fff756631ffc5a737ffcfaf37ffddba38ffe2c13bffe5c33affe9c439" +
            "fff1cb3dfff1ca3cfff3cf3ffff3cf45ffeecb44ffefcb43ff9a8849ff4e4c49ff454340ff383532ff302e2bff2f2c29" +
            "ff2e2b28ff2d2b28ff2d2b29ff2e2c2aff2f2d2bff6d602fffbda135ffc7a935ffd7b537ffe4bf3affe7c53affeac639" +
            "fff0ca3dfff2cc3dfff3cc3efff2cf45ffeecc43ffedc941ff978544ff423f3dff3c3937ff363331ff32302eff312f2c" +
            "ff312e2cff2f2d2bff2d2b29ff2c2a28ff2c2b29ff6c5e2dffba9f34ffc6a935ffd5b436ffe5c03bffebc53affebc83a" +
            "ffedc93cffefca3cfff2cc3efff4cd43ffeecc42ffedca40ff93803dff3d3a38ff393734ff353331ff32302eff312f2d" +
            "ff312f2dff302e2cff2e2c2aff2c2a29ff2c2a28ff6d5f2dffc4a435ffcaad36ffd7b636ffe7c33bfff0ca3cfff1ca3b" +
            "ffedc93cffedc93cfff0cb3dfff0cb40fff1cb40ffedca3fff8b7a39ff847337ff7d6d34ff766733ff716331ff706230" +
            "ff6f6130ff6e602fff6b5d2dff685c2dff6b5e2dff71622dffcbab36ffd4b237ffd9b937ffe7c43bfff3cd3dfff3cc3b" +
            "fff2cb3dffecc93cffebc73bffedc83effeec93dffebc53cffddbd3cffd5b539ffccad37ffc6a737ffc2a335ffbda234" +
            "ffbca135ffbca034ffbc9f32ffbd9f34ffbfa334ffcaab35ffd5b439ffdebb39ffe5c039ffeac73cffefcb3cfff1cc3b" +
            "fff1cb3dffefc83bffe7c53affe9c53cffeac63bffe5c13affe1bd3bffd8b839ffd1b237ffcfaf38ffceae37ffccab35" +
            "ffc6a936ffc7a936ffcbac35ffcfae38ffd3b137ffd6b737ffe0be3bffe8c43bfff0ca3bfff2cb3dffebc83bffeeca3b" +
            "ffeec93cffedc73bffedc63affe8c63cffe7c43affe5c139ffe3bf3bffe1bd3affdaba38ffdab93affdcba39ffd9b738" +
            "ffd7b438ffd4b538ffd8b738ffdcba3affdfbc39ffe5c039ffe7c53cffebc83bfff2cc3cfff1cb3dffefc83b8cebc83a"
        ),
        Case(
            "redTape_px60", 60.0, 0xF3F1EA or (0xFF shl 24),
            "00b0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342a" +
            "ffb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342a" +
            "ffb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342a" +
            "ffb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342a" +
            "ffb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342a" +
            "ffb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342a" +
            "ffb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342a" +
            "ffb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342a" +
            "ffb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342a" +
            "ffb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342a" +
            "ffb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342a" +
            "ffb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342a" +
            "ffb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342a" +
            "ffb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342a" +
            "ffb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342affb2342cffb3342bffb4342a" +
            "ffb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342affb4342cffb0342bffb1342a" +
            "ffb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342bffb0342affb1342cffb2342bffb3342a" +
            "ffb4342cffb0342bffb1342affb2342cffb3342bffb4342affb0342cffb1342bffb2342affb3342cffb4342b8cb0342a",
            "00b0342cffb83b32ffe1b9b2ffb33e37ffb44038ffb24137ffb44038ffb53e35ffb63c32ffb53a32ffb03930ffb1382e" +
            "ffb23830ffb6382fffbb392fffb83931ffb9392fffb9382effb9372fffb9372dffb3352bffb2342cffb2342bffb3342a" +
            "ffbb3931ffb53930ffb33b31ffe1bdb7ffb54139ffb8453cffb6463fffb6443cffb64138ffb63e37ffb63c33ffb13a30" +
            "ffb23931ffb5382fffb8382effb9372fffb4362dffb4352bffb5352dffb5342bffb4342affaf342cffb0342bffb1342a" +
            "ffb93a32ffb83a31ffb43d33ffb6423affe6c7c1ffbb4b42ffbd4b44ffb84840ffb7433affb63f37ffb53b33ffb5392f" +
            "ffb13730ffb3372effb5372dffb6362effb6352cffaf342affad332bffad322affae3329ffb0332bffad332affae3329" +
            "ffb73931ffb83a31ffba3e34ffb6423bffb94840ffead0caffe0aea9ffe2b1abffdfaea7ffdba7a0ffd8a098ffd69b93" +
            "ffd59790ffd3948dffd29188ffd28e86ffcd8a82ffc7867effa43029ffa43028ffa73127ffa9312affac3229ffaa3228" +
            "ffb53830ffb63a31ffb83d33ffba4038ffb7443cffba483fffdfaca7fff9f8f4fff9f8f4fff7f6f1fff5f2edfff3eee8" +
            "fff2ece6fff1e9e3fff0e7e0ffe8ded7ffdfd7d0ffbe827affa12f27ff9e2f27ffa22f26ffa63029ffaa3129ffae3229" +
            "ffb2372fffb43930ffb73b32ffb83e36ffba4037ffb74238ffdba59ffff8f6f2fff8f7f2fff6f2eefff3ebe6ffefe4de" +
            "ffeee1daffeee2dbffe8ded7ffdcd6cfffd3cec8ffb57c75ff9b2d26ff9d2d25ff9e2f26ffa43029ffaa3229ffaf3329" +
            "ffb3362effb1382fffb53a30ffb83c34ffba3c33ffba3c32ffd79c95fff5f4eefff4f1ebfff2e9e3ffeeddd8ffe8d2cb" +
            "ffe7cfc8ffe1d1caffd8d0caffcfccc6ffc7c5bfffab7770ff942b25ff972c24ff9e2e25ffa23029ffaa3229ffaf3329" +
            "ffaf352dffb3372effb4392fffb83a32ffb93a30ffb8382effd5958efff3f1eafff1ede6ffede1daffe7d1caffdec1ba" +
            "ffd3bbb4ffccbfb8ffc6c3bdffbebdb7ffb9b7b2ffa3726bff8f2a24ff942b24ff9d2e25ffa73029ffab332affb0342a" +
            "ffae352dffb2362effb8392fffb73931ffb8382fffb6372dffd3918afff2efe9ffeeeae3ffe2d9d2ffd5c7c0ffcab9b2" +
            "ffc1b2acffbbb3aeffb6b5b0ffb1b0abffafaea9ffa06e68ff8c2923ff922b23ff9d2e25ffa73129ffb0332affaf342a" +
            "ffaf352dffb2362dffb6372dffba382fffb5372dffb4352bffcf8b83ffe5ddd6ffdcd5cfffd2ccc6ffc8c2bcffbeb8b2" +
            "ffb6b1acffb0ada8ffacaba6ffaba9a4ffaba9a4ff9e6b64ff912a24ff932c24ff9c2e25ffa63129ffaf332affb4342a" +
            "ffb1362effb2362dffb5372dffb8372effb9362dffb2352affc6817affbf7d76ffb97a72ffb37973ffab7972ffa67670" +
            "ffa1726dff9e6e68ff9c6c65ff9b6b65ff9c6a64ffa06962ff962b25ff9c2d25ffa02f26ffa73129ffad332affb1342a" +
            "ffb8362effb2362dffb4362cffb8362effb8352cffb4342affa8322affa33028ff9f2e25ff9a2d26ff972b24ff902b22" +
            "ff8e2a23ff8e2922ff8f2a22ff902a23ff8f2a23ff952c23ff9c2d26ffa32f27ffa93127ffa9322affab322affaf3329" +
            "ffb5352dffb7352cffb3362bffb4352dffb5352cffb2342affac322affa23028ff9e2e25ff9c2d26ff992c25ff962b23" +
            "ff922b24ff922b23ff932b23ff952b25ff992c24ff9b2e25ffa12f28ffa63128ffaa3128ffae322bffad332affaf332a" +
            "ffb3352dffb5352cffb6352affaf342cffaf332affab3228ffa53029ff9f2e26ff962c24ff942b25ff912a23ff8f2921" +
            "ff8f2923ff8c2a22ff8e2a22ff912a24ff962b24ff9d2d25ff9f2f28ffa43028ffa83128ffac322affb0332a8cad3329"
        )
    )

    private fun shadeCase(c: Case): IntArray {
        val px = decode(c.input)
        LabelMaterialShading.shade(px, sceneMask(), sceneW, sceneH, c.px, c.textArgb)
        return px
    }

    private fun channels(v: Int) = intArrayOf(v ushr 24, (v ushr 16) and 0xFF, (v ushr 8) and 0xFF, v and 0xFF)

    @Test
    fun shade_matchesMockupDrawPhysicalText_forDarkLightAndChromaticTapes() {
        for (c in cases) {
            val actual = shadeCase(c)
            val expected = decode(c.expected)
            var maxDiff = 0
            for (i in actual.indices) {
                val a = channels(actual[i])
                val e = channels(expected[i])
                assertEquals("${c.name} 알파 #$i", e[0], a[0])
                for (k in 1..3) maxDiff = maxOf(maxDiff, kotlin.math.abs(a[k] - e[k]))
            }
            // Float32 저장·반올림 규칙까지 같게 옮겨 채널 차이는 0이어야 정상. 부동소수점 순서 차이 대비 1까지 허용.
            assertTrue("${c.name} 목업과 최대 채널 차이 $maxDiff", maxDiff <= 1)
        }
    }

    @Test
    fun shade_isDeterministic() {
        val c = cases[0]
        assertArrayEquals(shadeCase(c), shadeCase(c))
    }

    @Test
    fun shade_skipsFullyTransparentPixels() {
        for (c in cases) {
            val input = decode(c.input)
            assertEquals(input[0], shadeCase(c)[0])
        }
    }

    private fun lum(v: Int): Double {
        val ch = channels(v)
        return (0.299 * ch[1] + 0.587 * ch[2] + 0.114 * ch[3]) / 255.0
    }

    @Test
    fun lightTape_keepsDarkLetters() {
        val c = cases.first { it.name.startsWith("lightTape") }
        val out = shadeCase(c)
        val center = out[6 * sceneW + 11]
        val tapeLum = lum(decode(c.input)[6 * sceneW + 11])
        assertTrue("밝은 테이프 글자 중심이 어두워야 함: ${lum(center)} vs 테이프 $tapeLum", lum(center) < 0.3 && tapeLum > 0.6)
    }

    @Test
    fun darkTape_lettersWhiten_butFarOutsideDoesNot() {
        val c = cases.first { it.name == "darkTape_px40" }
        val out = shadeCase(c)
        assertTrue("글자 안은 하얗게 변함", lum(out[6 * sceneW + 11]) > 0.6)
        // 글자에서 멀리 떨어진 평평한 면: 백화·경사 명암 없이 요철(±5%)만 남는다
        val far = 1 * sceneW + 22
        val inCh = channels(decode(c.input)[far])
        val outCh = channels(out[far])
        for (k in 1..3) assertTrue("바깥 백화 없음 ch$k ${inCh[k]}→${outCh[k]}", outCh[k] <= inCh[k] * 1.06 + 1)
    }

    @Test
    fun noise_isFixedToEmCoordinates_acrossResolutions() {
        // 같은 em 지점이면 해상도(px/em)가 달라도 같은 요철·백화 값
        for ((x40, x90) in listOf(20 to 45, 8 to 18, 36 to 81)) {
            assertEquals(LabelMaterialShading.grain(x40 / 40.0, 12 / 40.0), LabelMaterialShading.grain(x90 / 90.0, 27 / 90.0), 1e-12)
            assertEquals(
                LabelMaterialShading.whitenVariation(x40 / 40.0, 12 / 40.0),
                LabelMaterialShading.whitenVariation(x90 / 90.0, 27 / 90.0),
                1e-12
            )
        }
    }

    @Test
    fun shade_rejectsMismatchedOrInvalidInput() {
        val bad = listOf<() -> Unit>(
            { LabelMaterialShading.shade(IntArray(4), FloatArray(3), 2, 2, 40.0, 0) },
            { LabelMaterialShading.shade(IntArray(0), FloatArray(0), 0, 0, 40.0, 0) },
            { LabelMaterialShading.shade(IntArray(4), FloatArray(4), 2, 2, 0.0, 0) },
            { LabelMaterialShading.shade(IntArray(4), FloatArray(4), 2, 2, Double.NaN, 0) },
            { LabelMaterialShading.blur(FloatArray(3), 2, 2, 2.0) }
        )
        for (b in bad) {
            try { b(); fail("잘못된 입력이 통과함") } catch (_: IllegalArgumentException) { }
        }
    }

    @Test
    fun shade_singlePixelAndEdgeRows_doNotReadOutOfBounds() {
        val one = intArrayOf(0xFF404040.toInt())
        LabelMaterialShading.shade(one, floatArrayOf(1f), 1, 1, 15.0, 0xFFF3F1EA.toInt())
        val row = IntArray(5) { 0xFF404040.toInt() }
        LabelMaterialShading.shade(row, FloatArray(5) { 1f }, 5, 1, 120.0, 0xFF2B2825.toInt())
    }

    @Test
    fun checkpoint_cancellation_stopsComputationMidway() {
        var calls = 0
        val c = cases[1]
        try {
            LabelMaterialShading.shade(decode(c.input), sceneMask(), sceneW, sceneH, c.px, c.textArgb) {
                calls++
                if (calls == 3) throw CancellationException("취소")
            }
            fail("취소가 전달되지 않음")
        } catch (_: CancellationException) {
        }
        assertEquals(3, calls)
    }

    @Test
    fun toByteClamped_followsCanvasUint8ClampedRules() {
        assertEquals(2, LabelMaterialShading.toByteClamped(2.5))
        assertEquals(4, LabelMaterialShading.toByteClamped(3.5))
        assertEquals(0, LabelMaterialShading.toByteClamped(-3.0))
        assertEquals(255, LabelMaterialShading.toByteClamped(300.2))
        assertEquals(0, LabelMaterialShading.toByteClamped(Double.NaN))
    }
}
