package com.nsp.dashboard.reporting.domain

import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.*

class DashboardGoalsTest {
    private val at = Instant.parse("2026-12-01T12:00:00Z")
    private fun goal(indicator: DashboardGoalIndicator, value: Int, from: String?) = DashboardGoal(indicator, value, from, null, "Pessoa Fictícia", at)
    private val wrist = DashboardGoalIndicator.COMPLETE_WRISTBAND

    @Test fun `a meta em vigor num mes e a de maior inicio ate ele e a sem inicio vale desde sempre`() {
        val goals = DashboardGoals(listOf(goal(wrist, 90, null), goal(wrist, 95, "2027-01"), goal(wrist, 85, "2027-06")))
        assertEquals(90, goals.inForce(wrist, "2000-01")?.value)
        assertEquals(90, goals.inForce(wrist, "2026-12")?.value)
        assertEquals(95, goals.inForce(wrist, "2027-01")?.value)
        assertEquals(95, goals.inForce(wrist, "2027-05")?.value)
        assertEquals(85, goals.inForce(wrist, "2027-06")?.value)
        assertEquals("2027-06", goals.nextStart(wrist, "2027-01"))
        assertNull(goals.nextStart(wrist, "2027-06"))
    }
    @Test fun `mudar uma meta nao mexe nas outras nem no passado`() {
        val others = DashboardGoalIndicator.entries.filter { it != wrist }.map { goal(it, 80, null) }
        val goals = DashboardGoals(others + goal(wrist, 90, null) + goal(wrist, 99, "2027-01"))
        assertEquals(8, goals.at("2026-12").size)
        assertEquals(90, goals.at("2026-12").getValue(wrist).value)
        assertEquals(99, goals.at("2027-01").getValue(wrist).value)
        assertTrue(others.all { goals.at("2027-01").getValue(it.indicator).value == 80 })
    }
    @Test fun `faixa de cor segue a regra do relatorio perto e ate 10 pontos abaixo`() {
        assertEquals(GoalBand.ON_GOAL, GoalBand.of(90.0, 90)); assertEquals(GoalBand.NEAR, GoalBand.of(89.9, 90))
        assertEquals(GoalBand.NEAR, GoalBand.of(80.0, 90)); assertEquals(GoalBand.BELOW, GoalBand.of(79.9, 90))
    }
    @Test fun `chaves e competencias`() {
        assertEquals(DashboardGoalIndicator.HAND_HYGIENE, DashboardGoalIndicator.of("handHygieneAdherence"))
        assertFailsWith<DashboardGoalInvalid> { DashboardGoalIndicator.of("nada") }
        assertEquals(8, DashboardGoalIndicator.entries.size)
        for (bad in listOf("2026-13", "2026-1", "26-01", "")) assertFailsWith<DashboardGoalInvalid> { GoalCompetence.parse(bad) }
    }
}
