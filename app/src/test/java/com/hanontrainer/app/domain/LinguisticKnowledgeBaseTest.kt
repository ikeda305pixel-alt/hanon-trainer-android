package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.diagnostics.DiagramSpec
import com.hanontrainer.app.domain.diagnostics.LinguisticKnowledgeBase
import com.hanontrainer.app.domain.model.LinguisticTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinguisticKnowledgeBaseTest {

    @Test
    fun coversAll16LinguisticTagsWithValidDiagramSpecs() {
        val all = LinguisticKnowledgeBase.allExplanations()
        assertEquals(LinguisticTag.entries.size, all.size)

        for (tag in LinguisticTag.entries) {
            val exp = LinguisticKnowledgeBase.explanationFor(tag)
            assertEquals(tag, exp.tag)
            assertTrue("whyYouStumble blank for $tag", exp.whyYouStumble.isNotBlank())
            assertTrue("breakthroughTip blank for $tag", exp.breakthroughTip.isNotBlank())
            assertTrue("theoreticalMechanism blank for $tag", exp.theoreticalMechanism.isNotBlank())
            assertTrue("attentionChecklist empty for $tag", exp.attentionChecklist.isNotEmpty())
            assertTrue("attentionChecklist item blank for $tag", exp.attentionChecklist.all { it.isNotBlank() })

            when (val d = exp.diagram) {
                is DiagramSpec.MovementDiagramSpec -> {
                    assertTrue(d.beforeSlots.isNotEmpty())
                    assertTrue(d.afterSlots.isNotEmpty())
                    assertTrue(d.moveFromIndex in d.beforeSlots.indices)
                    assertTrue(d.moveToIndex in d.afterSlots.indices)
                }
                is DiagramSpec.TimelineDiagramSpec -> {
                    assertTrue(d.spanStart in 0f..1f)
                    assertTrue(d.spanEnd in 0f..1f)
                    assertTrue(d.spanStart <= d.spanEnd)
                    d.focusPoint?.let { assertTrue(it in 0f..1f) }
                }
                is DiagramSpec.CognitiveImageDiagramSpec -> {
                    assertTrue(d.leftTitle.isNotBlank())
                    assertTrue(d.rightTitle.isNotBlank())
                    assertTrue(d.bridgeNote.isNotBlank())
                }
                is DiagramSpec.SlotStructureDiagramSpec -> {
                    assertTrue(d.slots.isNotEmpty())
                    for ((from, to) in d.linkArcs) {
                        assertTrue("from out of range for $tag", from in d.slots.indices)
                        assertTrue("to out of range for $tag", to in d.slots.indices)
                    }
                }
            }
        }
    }
}
