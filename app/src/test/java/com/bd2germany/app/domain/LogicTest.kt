package com.bd2germany.app.domain


import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun bavarian() {
        val r = GradeConverter.convert(3.5, 4.0, 2.0) as GradeConverter.Result.Ok
        assertEquals(1.75, r.exact, 1e-9); assertEquals(1.7, r.truncated, 1e-9)
        val r2 = GradeConverter.convert(3.0, 4.0, 2.0) as GradeConverter.Result.Ok
        assertEquals(2.5, r2.truncated, 1e-9)
        val r3 = GradeConverter.convert(4.0, 4.0, 2.0) as GradeConverter.Result.Ok
        assertEquals(1.0, r3.truncated, 1e-9)
        val r4 = GradeConverter.convert(2.0, 4.0, 2.0) as GradeConverter.Result.Ok
        assertEquals(4.0, r4.truncated, 1e-9)
        assertTrue(GradeConverter.convert(4.5, 4.0, 2.0) is GradeConverter.Result.Invalid)
        val p = GradeConverter.convert(70.0, 100.0, 40.0) as GradeConverter.Result.Ok
        assertEquals(2.5, p.truncated, 1e-9)
    }
    @Test fun ects() {
        val f = EctsCalculator.factor(160.0)!!
        assertEquals(1.125, f, 1e-9)
        assertEquals(180.0, 160.0 * f, 1e-9) // 4-year, 160-credit bachelor's = 180 ECTS
        assertEquals(180.0, 148.0 * EctsCalculator.factor(148.0)!!, 1e-9)
        val cats = listOf(EctsCalculator.Category(1, "Math", 30.0), EctsCalculator.Category(2, "Prog", 30.0))
        val courses = listOf(EctsCalculator.Course(3, "Calc", 12.0, 1), EctsCalculator.Course(4, "Java", 30.0, 2))
        val m = EctsCalculator.match(cats, courses, f)
        assertEquals(13.5, m[0].matchedEcts, 1e-9); assertTrue(m[1].isMet)
        assertEquals(72, EctsCalculator.overallPercent(m))
    }
    @Test fun chances() {
        val p = ChanceEstimator.Profile(2.0, 7.0, 90, 1, false, false)
        val e = ChanceEstimator.estimate(p, 2.5, 6.5)
        assertTrue(e.level >= ChanceEstimator.Level.GoodMatch)
        assertEquals(ChanceEstimator.Level.NotEligible, ChanceEstimator.estimate(p.copy(ielts = 6.0), 2.5, 6.5).level)
        val weak = ChanceEstimator.estimate(p.copy(germanGrade = 3.2, ectsMatchPercent = 60), 2.3, 6.5)
        assertTrue(weak.level <= ChanceEstimator.Level.Ambitious)
    }
    @Test fun guides() {
        // Unit tests run from the app module folder, so the bundled asset can be read directly.
        val json = java.io.File("src/main/assets/guides.json").readText()
        assertTrue(com.bd2germany.app.data.guides.GuideContent.parse(json).size >= 9)
    }

    @Test fun versions() {
        assertTrue(com.bd2germany.app.update.Versions.isNewer("v0.4.0", "0.3.0"))
        assertTrue(com.bd2germany.app.update.Versions.isNewer("0.10.0", "0.9.9"))
        assertTrue(!com.bd2germany.app.update.Versions.isNewer("v0.3.0", "0.3.0"))
        assertTrue(!com.bd2germany.app.update.Versions.isNewer("0.2.9", "0.3.0"))
    }
    @Test fun distance() {
        // Berlin Hbf to München Hbf is about 504 km in a straight line
        val d = Geo.distanceKm(52.5251, 13.3694, 48.1402, 11.5586)
        assertTrue(d in 495.0..512.0)
        assertEquals(0.0, Geo.distanceKm(50.0, 8.0, 50.0, 8.0), 1e-9)
        assertEquals("2.5 km", Geo.formatKm(2.5))
        assertEquals("1,234 km", Geo.formatKm(1234.4))
    }
}
