package com.riffle.core.domain.launcher.summon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SummonReachPlanTest {
    private val action = SummonRingNode.Action("Compose")
    private val maps = SummonRingNode.App(testIdentity("maps"), "Maps", listOf(action, SummonRingNode.Action("Home")))
    private val manyApps = (0 until 13).map { SummonRingNode.App(testIdentity("a$it"), "App $it") }
    private val tools = SummonRingNode.Category("Tools", manyApps, SummonCollectionId("tools"))
    private val plan = SummonReachPlan(listOf(maps, null, tools, null, null, null, null, SummonRingNode.Action("Go")))

    @Test
    fun theTopLevelHasEightPositions() {
        assertFailsWith<IllegalArgumentException> { SummonReachPlan(listOf(maps)) }
        assertEquals(8, plan.tree.top.size)
        assertNull(plan.tree.top[1])
    }

    @Test
    fun rolesAndOrderFollowTheNodes() {
        assertEquals(SummonReachRole.APP, plan.roleOf(maps))
        assertEquals(SummonReachRole.ACTION, plan.roleOf(action))
        assertEquals(SummonReachRole.CATEGORY, plan.roleOf(tools))
        assertTrue(plan.ordered(tools))
        assertEquals(SummonReachItem(SummonReachRole.APP, 2, ordered = false), plan.tree.top[0])
        assertEquals(SummonReachItem(SummonReachRole.CATEGORY, 13, ordered = true), plan.tree.top[2])
    }

    @Test
    fun childrenOfAPathAreTheNodesInsideIt() {
        assertEquals(2, plan.tree.children(listOf(0)).size)
        assertEquals(13, plan.tree.children(listOf(2)).size)
        assertTrue(plan.tree.children(listOf(7)).isEmpty())
    }

    @Test
    fun nodeAtResolvesPaths() {
        assertSame(maps, plan.nodeAt(listOf(0)))
        assertSame(action, plan.nodeAt(listOf(0, 0)))
        assertEquals("App 9", plan.nodeAt(listOf(2, 9))?.label)
        assertNull(plan.nodeAt(emptyList()))
        assertNull(plan.nodeAt(listOf(1)))
        assertNull(plan.nodeAt(listOf(0, 5)))
    }

    @Test
    fun aMoreStepIsSkippedAndHasNoNodeOfItsOwn() {
        val more = SummonReachLevels.MORE_STEP
        assertEquals("App 9", plan.nodeAt(listOf(2, more, 9))?.label)
        assertNull(plan.nodeAt(listOf(2, more)))
        assertSame(tools, plan.ownerOf(listOf(2, more)))
        assertNull(plan.ownerOf(emptyList()))
    }

    @Test
    fun theLevelsPutMoreWhereThePlanSaysItIs() {
        val more = SummonReachLevels.MORE_STEP
        val levels = plan.levels
        // Entered the category through position 2: Back is at 6, items run clockwise from 7, More ends at 5.
        val slots = levels.slots(listOf(2), listOf(2))
        assertEquals(SummonReachSlot.Back, slots[6])
        val last = slots[5] as SummonReachSlot.Item
        assertEquals(more, last.step)
        assertEquals(SummonReachRole.MORE, last.item.role)
    }

    @Test
    fun chipsComeFromTheItemsChildren() {
        val slot = plan.levels.slots(emptyList(), emptyList())[0] as SummonReachSlot.Item
        val chips = plan.chipsOf(emptyList(), slot)
        assertEquals(SummonOuterChip.Edit, chips[SummonOuterRing.EDIT_OFFSET])
        assertEquals(SummonOuterChip.Child(0), chips[1])
        assertEquals(SummonOuterChip.Child(1), chips[2])
    }

    @Test
    fun allAppsBecomeCategoriesAndAppsWithTheirActions() {
        val apps = SummonAppNode.App(testIdentity("mail"), "Mail")
        val group = SummonAppNode.Group("Work", listOf(apps), SummonCollectionId("work"))
        val nodes = listOf(group).toRingNodes { listOf(SummonRingNode.Action("Compose for ${it.packageName.value}")) }
        val category = nodes.single() as SummonRingNode.Category
        assertEquals("Work", category.label)
        assertEquals(SummonCollectionId("work"), category.collection)
        val app = category.children.single() as SummonRingNode.App
        assertEquals("Mail", app.label)
        assertEquals("Compose for pkg.mail", app.children.single().label)
    }
}
