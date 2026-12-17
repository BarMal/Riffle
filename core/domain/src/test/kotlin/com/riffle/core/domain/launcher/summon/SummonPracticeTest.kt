package com.riffle.core.domain.launcher.summon

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SummonPracticeTest {
    private val centre = RingPoint(500f, 500f)
    private val config =
        SummonReachConfig(
            armMillis = 200,
            bounds = RingBounds(0f, 0f, 1000f, 1000f),
            radius = 200f,
            clearance = 60f,
            deadZone = 50f,
            pushThrough = 120f,
            touchSlop = 20f,
            outerRadius = 300f,
        )

    private fun toward(
        position: Int,
        distance: Float,
        from: RingPoint = centre,
    ): RingPoint {
        val a = Math.toRadians((-90f + 45f * position).toDouble())
        return RingPoint(from.x + (distance * cos(a)).toFloat(), from.y + (distance * sin(a)).toFloat())
    }

    private class Run(
        val config: SummonReachConfig,
    ) {
        var phase: SummonReachPhase = SummonReachPhase.Idle
        var result: SummonPracticeResult? = null
        private var now = 0L

        fun send(event: SummonReachEvent): Run {
            val step = SummonReach.reduce(phase, event, config, SummonPractice.plan.tree)
            phase = step.phase
            SummonPractice.resultOf(step.effects)?.let { result = it }
            return this
        }

        fun open(at: RingPoint): Run {
            send(SummonReachEvent.Down(at, 0))
            return send(SummonReachEvent.Tick(config.armMillis.toLong()))
        }

        fun move(to: RingPoint): Run {
            now += 10
            return send(SummonReachEvent.Move(to, now))
        }

        fun up(): Run = send(SummonReachEvent.Up(now + 10))
    }

    @Test
    fun theDummyRingHasEightPositionsAndTwoCategoriesWithChildren() {
        val top = (0 until 8).map { SummonPractice.plan.nodeAt(listOf(it)) }
        assertEquals(8, top.size)
        val categories = top.filterIsInstance<SummonRingNode.Category>()
        assertEquals(2, categories.size)
        assertEquals(true, categories.all { it.children.size >= 3 })
        assertEquals(8, top.map { it?.label }.toSet().size)
    }

    @Test
    fun holdingArmsTheRing() {
        assertEquals(SummonPracticeResult.Ready, Run(config).open(centre).result)
    }

    @Test
    fun aimingAtAnAppAndLettingGoOpensIt() {
        val r = Run(config).open(centre)
        r.move(toward(0, 150f)).up()
        assertEquals(SummonPracticeResult.Opened("Maps"), r.result)
    }

    @Test
    fun pushingThroughACategoryGoesIntoItAndBackComesOut() {
        val r = Run(config).open(centre)
        val finger = toward(2, 400f)
        r.move(finger)
        assertEquals(SummonPracticeResult.WentInto("Tools"), r.result)
        // The practice area is small, so the level opens whole just inside its edge, 100 short of the finger. Back is
        // opposite the entry position, to the left of that centre, and takes as much travel as the way in.
        r.move(RingPoint(finger.x - 100f, finger.y))
        r.move(RingPoint(finger.x - 200f, finger.y))
        r.move(RingPoint(finger.x - 420f, finger.y))
        assertEquals(SummonPracticeResult.WentBack, r.result)
    }

    @Test
    fun lettingGoInTheCentreIsTheMenu() {
        assertEquals(SummonPracticeResult.Menu, Run(config).open(centre).up().result)
    }

    @Test
    fun aTapBeforeTheRingAppearsIsTheMenuToo() {
        val r = Run(config)
        r.send(SummonReachEvent.Down(centre, 0)).send(SummonReachEvent.Up(50))
        assertEquals(SummonPracticeResult.Menu, r.result)
    }

    @Test
    fun lettingGoAfterLeavingTheCentreWithNothingAimedCancels() {
        val r = Run(config).open(centre)
        r.move(toward(0, 100f)).move(toward(0, 30f)).up()
        assertEquals(SummonPracticeResult.Cancelled, r.result)
    }

    @Test
    fun cancellingTheGestureSaysCancelled() {
        assertEquals(SummonPracticeResult.Cancelled, Run(config).open(centre).send(SummonReachEvent.Cancel).result)
    }

    @Test
    fun effectsThatSayNothingGiveNoResult() {
        assertNull(SummonPractice.resultOf(listOf(SummonReachEffect.Aimed(emptyList(), 1))))
        assertNull(SummonPractice.resultOf(emptyList()))
    }

    @Test
    fun theLastMeaningfulEffectWins() {
        val effects = listOf(SummonReachEffect.Entered(listOf(2)), SummonReachEffect.Recentred(centre))
        assertEquals(SummonPracticeResult.WentInto("Tools"), SummonPractice.resultOf(effects))
    }
}
