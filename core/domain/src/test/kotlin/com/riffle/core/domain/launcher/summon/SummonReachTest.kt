package com.riffle.core.domain.launcher.summon

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val centre = RingPoint(540f, 1100f)

private fun at(
    degrees: Float,
    distance: Float,
    from: RingPoint = centre,
): RingPoint {
    val a = Math.toRadians(degrees.toDouble())
    return RingPoint(from.x + (distance * cos(a)).toFloat(), from.y + (distance * sin(a)).toFloat())
}

private fun direction(position: Int): Float = -90f + 45f * position

class SummonReachTest {
    private val config =
        SummonReachConfig(
            armMillis = 300,
            bounds = RingBounds(-360f, 100f, 1440f, 2200f),
            radius = 300f,
            clearance = 90f,
            deadZone = 80f,
            pushThrough = 130f,
            touchSlop = 24f,
            outerRadius = 400f,
        )

    private val leaf = SummonReachItem(SummonReachRole.ACTION, 0)

    // Position 0: app with three actions, the third with two more. 1: app with five actions. 2: category of 13 apps.
    // 3: action. 5: app. 4, 6 and 7: empty.
    private val top =
        listOf(
            SummonReachItem(SummonReachRole.APP, 3),
            SummonReachItem(SummonReachRole.APP, 5),
            SummonReachItem(SummonReachRole.CATEGORY, 13, ordered = true),
            leaf,
            null,
            SummonReachItem(SummonReachRole.APP, 0),
            null,
            null,
        )

    private val tree =
        SummonReachTree(top) { path ->
            when (path) {
                listOf(0) -> listOf(leaf, leaf, SummonReachItem(SummonReachRole.ACTION, 2))
                listOf(0, 2) -> listOf(leaf, leaf)
                listOf(1) -> List(5) { leaf }
                listOf(2) -> List(13) { SummonReachItem(SummonReachRole.APP, 0) }
                else -> emptyList()
            }
        }

    private fun toward(
        position: Int,
        distance: Float,
        offset: Int = 0,
        from: RingPoint = centre,
    ): RingPoint = at(direction(position) + 20f * offset, distance, from)

    private class Run(
        val config: SummonReachConfig,
        val tree: SummonReachTree,
    ) {
        var phase: SummonReachPhase = SummonReachPhase.Idle
        var effects: List<SummonReachEffect> = emptyList()
        private var now = 0L

        fun send(event: SummonReachEvent): Run {
            val step = SummonReach.reduce(phase, event, config, tree)
            phase = step.phase
            effects = step.effects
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

        /** Aims at [position], goes out ([via] steps off straight on), then swings to [offset] steps at [distance]. */
        fun outer(
            position: Int,
            offset: Int,
            distance: Float = 420f,
            via: Int = 0,
        ): Run {
            move(at(direction(position), 200f))
            move(at(direction(position) + 20f * via, 400f))
            return move(at(direction(position) + 20f * offset, distance))
        }

        fun tick(after: Long): Run {
            now += after
            return send(SummonReachEvent.Tick(now))
        }

        val time get() = now

        fun up(): Run = send(SummonReachEvent.Up(now + 10))

        val ring get() = phase as SummonReachPhase.Open
    }

    private fun run() = Run(config, tree)

    private fun opened() = run().open(centre)

    // Arming.

    @Test
    fun `a press arms after the hold and not before`() {
        val r = run().send(SummonReachEvent.Down(centre, 1000))
        assertIs<SummonReachPhase.Pending>(r.phase)
        assertEquals(1300L, SummonReach.nextDeadline(r.phase, config))
        r.send(SummonReachEvent.Tick(1299))
        assertIs<SummonReachPhase.Pending>(r.phase)
        r.send(SummonReachEvent.Tick(1300))
        assertEquals(listOf(SummonReachEffect.Armed), r.effects)
        assertEquals(centre, r.ring.centre)
        assertEquals(centre, r.ring.finger)
        assertNull(r.ring.aim)
        assertEquals(emptyList(), r.ring.path)
    }

    @Test
    fun `moving before the ring arms passes the swipe through`() {
        val r = run().send(SummonReachEvent.Down(centre, 0))
        r.send(SummonReachEvent.Move(at(0f, 10f), 50))
        assertIs<SummonReachPhase.Pending>(r.phase)
        val to = at(0f, 30f)
        r.send(SummonReachEvent.Move(to, 60))
        assertEquals(SummonReachPhase.Idle, r.phase)
        assertEquals(listOf(SummonReachEffect.PassedThrough(centre, to)), r.effects)
    }

    @Test
    fun `releasing before the ring arms is a tap`() {
        val r = run().send(SummonReachEvent.Down(centre, 0)).send(SummonReachEvent.Up(100))
        assertEquals(SummonReachPhase.Idle, r.phase)
        assertEquals(listOf(SummonReachEffect.Tapped(centre)), r.effects)
    }

    @Test
    fun `the deadline exists only while pending`() {
        val r = opened()
        assertNull(SummonReach.nextDeadline(r.phase, config))
        assertNull(SummonReach.nextDeadline(SummonReachPhase.Idle, config))
    }

    @Test
    fun `a tick at the top level never changes anything`() {
        val r = opened().move(toward(1, 200f))
        val before = r.phase
        r.send(SummonReachEvent.Tick(10_000_000))
        assertEquals(before, r.phase)
        assertTrue(r.effects.isEmpty())
        val fresh = opened()
        val start = fresh.phase
        fresh.send(SummonReachEvent.Tick(99_999))
        assertEquals(start, fresh.phase)
    }

    // Aiming.

    @Test
    fun `aiming picks the nearest occupied position with a card at once`() {
        val r = opened().move(toward(1, 200f))
        assertEquals(1, r.ring.aim)
        assertEquals(listOf(SummonReachEffect.Aimed(emptyList(), 1)), r.effects)
        r.move(toward(1, 210f))
        assertTrue(r.effects.isEmpty())
    }

    @Test
    fun `nothing is aimed inside the dead zone`() {
        val r = opened().move(toward(0, 50f))
        assertNull(r.ring.aim)
        assertTrue(r.effects.isEmpty())
        r.move(toward(0, 100f))
        assertEquals(0, r.ring.aim)
        r.move(toward(0, 50f))
        assertNull(r.ring.aim)
    }

    @Test
    fun `empty top positions cannot be aimed`() {
        val r = opened()
        for (position in listOf(4, 6, 7)) {
            r.move(toward(position, 200f))
            assertNull(r.ring.aim)
        }
        assertTrue(r.effects.isEmpty())
    }

    @Test
    fun `a boundary does not flicker until the neighbour is clearly nearer`() {
        val r = opened().move(toward(0, 200f))
        r.move(at(-65.5f, 200f))
        assertEquals(0, r.ring.aim)
        assertTrue(r.effects.isEmpty())
        r.move(at(-60f, 200f))
        assertEquals(1, r.ring.aim)
        assertEquals(listOf(SummonReachEffect.Aimed(emptyList(), 1)), r.effects)
    }

    @Test
    fun `the layout is drawn around the centre`() {
        val r = opened()
        assertEquals(8, r.ring.layout.angles.size)
        assertEquals(centre, r.ring.layout.centre)
    }

    // Entering and going back.

    @Test
    fun `going in opens the level around the same centre`() {
        val r = opened()
        val finger = toward(2, 400f)
        val layout = r.ring.layout
        r.move(finger)
        assertEquals(
            listOf(
                SummonReachEffect.Aimed(emptyList(), 2),
                SummonReachEffect.AimedChip(emptyList(), 2, 0),
                SummonReachEffect.Entered(listOf(2)),
            ),
            r.effects,
        )
        assertEquals(listOf(2), r.ring.path)
        assertEquals(listOf(2), r.ring.entryPositions)
        assertEquals(centre, r.ring.centre)
        assertEquals(layout, r.ring.layout)
        assertEquals(finger, r.ring.finger)
    }

    @Test
    fun `the position the thumb came in through is not aimed at until the thumb has left it`() {
        val r = opened()
        r.move(toward(2, 400f))
        assertNull(r.ring.aim)
        r.move(toward(2, 300f))
        assertNull(r.ring.aim)
        r.move(toward(3, 300f))
        assertEquals(3, r.ring.aim)
        r.move(toward(2, 300f))
        assertEquals(2, r.ring.aim)
    }

    @Test
    fun `nothing is pushed through in a new level until the thumb has come back inside the ring`() {
        val r = opened()
        r.move(toward(2, 400f))
        assertEquals(false, r.ring.armed)
        // More sits at position 5: sweeping round and out onto it without coming in does not go in.
        r.move(toward(4, 300f))
        r.move(toward(5, 400f))
        assertEquals(5, r.ring.aim)
        assertEquals(0, r.ring.chip)
        assertEquals(listOf(2), r.ring.path)
        // Back inside the ring of items is enough: the thumb does not have to return to the centre.
        r.move(toward(5, 250f))
        assertNull(r.ring.restSince)
        assertEquals(true, r.ring.armed)
        r.move(toward(5, 400f))
        assertEquals(listOf(2, SummonReachLevels.MORE_STEP), r.ring.path)
    }

    @Test
    fun `resting in the centre of a level goes back up one`() {
        val r = opened()
        r.move(toward(2, 400f))
        assertNull(SummonReach.nextDeadline(r.phase, config))
        r.move(centre)
        val since = r.time
        assertEquals(since, r.ring.restSince)
        assertEquals(since + config.restMillis, SummonReach.nextDeadline(r.phase, config))
        r.tick(config.restMillis - 1L)
        assertEquals(listOf(2), r.ring.path)
        r.tick(1)
        assertEquals(emptyList(), r.ring.path)
        assertEquals(emptyList(), r.ring.entryPositions)
        assertEquals(centre, r.ring.centre)
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.WentBack(emptyList())), r.effects)
        assertEquals(true, r.ring.armed)
        // At the top there is nowhere further back to go.
        assertNull(r.ring.restSince)
        assertNull(SummonReach.nextDeadline(r.phase, config))
    }

    @Test
    fun `moving about inside the centre does not restart the rest and leaving it ends it`() {
        val r = opened()
        r.move(toward(2, 400f))
        r.move(centre)
        val since = r.time
        r.move(toward(0, 20f))
        assertEquals(since, r.ring.restSince)
        r.move(toward(7, 150f))
        assertNull(r.ring.restSince)
        r.tick(10_000)
        assertEquals(listOf(2), r.ring.path)
    }

    @Test
    fun `one rest goes up one level and going up again takes leaving the centre`() {
        val r = opened()
        r.move(toward(2, 400f))
        r.move(centre)
        r.move(toward(5, 400f))
        assertEquals(listOf(2, SummonReachLevels.MORE_STEP), r.ring.path)
        r.move(centre)
        r.tick(config.restMillis.toLong())
        assertEquals(listOf(2), r.ring.path)
        assertEquals(listOf(2), r.ring.entryPositions)
        // Staying put, however long and however the thumb shifts in the centre, goes no further.
        assertNull(r.ring.restSince)
        r.move(toward(0, 20f))
        r.tick(10_000)
        assertEquals(listOf(2), r.ring.path)
        r.move(toward(7, 150f))
        r.move(centre)
        r.tick(config.restMillis.toLong())
        assertEquals(emptyList(), r.ring.path)
    }

    @Test
    fun `at a screen edge the ring opens whole just inside it and aim is measured from where it is drawn`() {
        val r = run().open(RingPoint(540f, 150f))
        val drawn = RingPoint(540f, 400f)
        assertEquals(drawn, r.ring.centre)
        assertEquals(drawn, r.ring.layout.centre)
        assertEquals(true, r.ring.layout.isFullCircle)
        assertEquals(300f, r.ring.layout.radius)
        // The thumb is already over the top position: it is not aimed at until the thumb has left it.
        r.move(RingPoint(545f, 150f))
        assertNull(r.ring.aim)
        r.move(at(0f, 200f, drawn))
        assertEquals(2, r.ring.aim)
        r.move(RingPoint(540f, 150f))
        assertEquals(0, r.ring.aim)
    }

    @Test
    fun `the top level has no back`() {
        val r = opened()
        r.move(toward(4, 300f))
        assertNull(r.ring.aim)
        val slots = SummonReachLevels(tree).slots(emptyList(), emptyList())
        assertEquals(listOf(0, 1, 2, 3, null, 5, null, null), slots.map { (it as? SummonReachSlot.Item)?.step })
    }

    @Test
    fun `pushing through an app goes in with its first item aimed at once`() {
        val r = opened()
        r.move(toward(1, 400f))
        assertEquals(listOf(1), r.ring.path)
        assertEquals(listOf(1), r.ring.entryPositions)
        // A fan: its first item sits on the position the thumb came in through, so it is under the thumb already.
        assertEquals(1, r.ring.aim)
        assertNull(r.ring.mute)
        assertEquals(SummonReachEffect.Entered(listOf(1)), r.effects[r.effects.size - 2])
        assertEquals(SummonReachEffect.Aimed(listOf(1), 1), r.effects.last())
        r.up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(1, 0))), r.effects)
    }

    @Test
    fun `an item with steps of its own is entered from inside its app`() {
        val r = opened()
        r.move(toward(0, 400f))
        assertEquals(listOf(0), r.ring.path)
        // Entered through position 0: its three items fan out at 0, 1 and 7.
        r.move(centre)
        r.move(toward(7, 200f))
        assertEquals(7, r.ring.aim)
        r.move(toward(7, 400f))
        assertEquals(listOf(0, 2), r.ring.path)
        assertEquals(listOf(0, 7), r.ring.entryPositions)
    }

    @Test
    fun `a category goes in on any forward offset`() {
        val r = opened()
        r.move(toward(2, 400f, offset = 1))
        assertEquals(listOf(2), r.ring.path)
    }

    @Test
    fun `pushing through a plain action does nothing`() {
        val r = opened().move(toward(3, 300f))
        assertEquals(3, r.ring.aim)
        assertEquals(emptyList(), r.ring.path)
        assertFalse(r.ring.outer)
    }

    // The outer ring.

    @Test
    fun `out on an app the aim locks and the chip follows the angle`() {
        val r = opened().move(toward(5, 200f))
        r.outer(5, -1, 400f)
        assertTrue(r.ring.outer)
        assertEquals(5, r.ring.aim)
        assertEquals(-1, r.ring.chip)
        assertEquals(listOf(SummonReachEffect.AimedChip(emptyList(), 5, -1)), r.effects)
        // The finger swings round to where another item sits: the aim stays on the locked item.
        r.move(toward(1, 400f))
        assertEquals(5, r.ring.aim)
        assertTrue(r.ring.outer)
    }

    @Test
    fun `sliding back in frees the aim`() {
        val r = opened().move(toward(5, 200f))
        r.move(toward(5, 400f))
        assertTrue(r.ring.outer)
        r.move(toward(1, 300f))
        assertFalse(r.ring.outer)
        assertNull(r.ring.chip)
        assertEquals(1, r.ring.aim)
    }

    @Test
    fun `the outer ring does not flicker between its entry and exit distances`() {
        val r = opened().move(toward(5, 200f))
        r.move(toward(5, 395f))
        assertTrue(r.ring.outer)
        r.move(toward(5, 380f))
        assertTrue(r.ring.outer)
        r.move(toward(5, 360f))
        assertFalse(r.ring.outer)
        r.move(toward(5, 380f))
        assertFalse(r.ring.outer)
    }

    @Test
    fun `overshooting an app on the outer ring still launches it`() {
        val r = opened().move(toward(5, 200f)).move(toward(5, 420f))
        assertNull(r.ring.chip)
        r.up()
        assertEquals(SummonReachPhase.Idle, r.phase)
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(5))), r.effects)
    }

    @Test
    fun `releasing on edit asks to edit the item`() {
        val r = opened().outer(5, -1).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.EditRequested(listOf(5), 5)), r.effects)
    }

    @Test
    fun `releasing on a category's edit asks to edit it`() {
        val r = opened().outer(2, -1, 400f, via = -1)
        assertEquals(-1, r.ring.chip)
        assertEquals(emptyList(), r.ring.path)
        r.up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.EditRequested(listOf(2), 2)), r.effects)
    }

    // Deeper levels and More.

    @Test
    fun `going into more shows the rest and releasing runs the real item`() {
        val r = opened().move(toward(2, 400f))
        val inside = r.ring.centre
        // Ordered from entry 2: the seventh shown item (More) sits at position (2 + 5 + 6) % 8 = 5. The thumb comes
        // back in before it pushes again.
        r.move(inside)
        r.move(at(direction(5), 100f, inside))
        assertEquals(5, r.ring.aim)
        r.move(at(direction(5), 400f, inside))
        assertEquals(listOf(2, SummonReachLevels.MORE_STEP), r.ring.path)
        assertEquals(listOf(2, 5), r.ring.entryPositions)
        val next = r.ring.centre
        // Ordered from entry 5: the first remaining item is at 5 + 5 = 10 % 8 = 2.
        r.move(at(direction(2), 100f, next)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(2, 6))), r.effects)
    }

    @Test
    fun `releasing on an app inside a level launches it by its path`() {
        val r = opened().move(toward(2, 400f))
        val inside = r.ring.centre
        // Ordered from entry 2: the first item is at position 7.
        r.move(at(direction(7), 100f, inside)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(2, 0))), r.effects)
    }

    // Release.

    @Test
    fun `releasing on a plain action launches it`() {
        val r = opened().move(toward(3, 200f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(3))), r.effects)
    }

    @Test
    fun `releasing on an app launches it`() {
        val r = opened().move(toward(0, 200f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Launch(listOf(0))), r.effects)
    }

    @Test
    fun `releasing on a category cancels`() {
        val r = opened().move(toward(2, 200f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
    }

    @Test
    fun `releasing on a category's outer ring with no chip cancels`() {
        val r = opened().outer(2, -2, 400f, via = -1)
        assertTrue(r.ring.outer)
        assertNull(r.ring.chip)
        r.up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
    }

    @Test
    fun `releasing on back cancels`() {
        val r = opened().move(toward(2, 400f))
        val inside = r.ring.centre
        r.move(at(180f, 100f, inside)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
    }

    @Test
    fun `releasing in the centre without ever leaving it asks for the menu`() {
        val r = opened().move(toward(0, 50f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.MenuRequested), r.effects)
        val still = opened().up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.MenuRequested), still.effects)
    }

    @Test
    fun `releasing on nothing after having left the centre cancels`() {
        val r = opened().move(toward(0, 200f)).move(toward(0, 40f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
        val gap = opened().move(toward(4, 200f)).up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), gap.effects)
    }

    @Test
    fun `releasing on nothing inside a level cancels rather than asking for the menu`() {
        val r = opened().move(toward(2, 400f))
        r.up()
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
    }

    @Test
    fun `cancel ends the gesture with one effect and idle ignores it`() {
        val r = opened().move(toward(0, 200f)).send(SummonReachEvent.Cancel)
        assertEquals(SummonReachPhase.Idle, r.phase)
        assertEquals(listOf<SummonReachEffect>(SummonReachEffect.Cancelled), r.effects)
        r.send(SummonReachEvent.Cancel)
        assertTrue(r.effects.isEmpty())
        val pending = run().send(SummonReachEvent.Down(centre, 0)).send(SummonReachEvent.Cancel)
        assertEquals(SummonReachPhase.Idle, pending.phase)
    }
}
