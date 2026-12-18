package com.sfary.namaa.domain

import com.sfary.namaa.domain.text.Markdown
import com.sfary.namaa.domain.text.Markdown.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    @Test fun parsesBlocks() {
        val blocks = Markdown.parse("# Title\n## Sub\n- item\n- [ ] todo\n- [x] done\n1. first\n> quote\n\nplain")
        assertEquals(Markdown.Heading(1, listOf(Span("Title")), 0), blocks[0])
        assertEquals(2, (blocks[1] as Markdown.Heading).level)
        assertTrue(blocks[2] is Markdown.Bullet)
        assertEquals(false, (blocks[3] as Markdown.Check).checked)
        assertEquals(true, (blocks[4] as Markdown.Check).checked)
        assertEquals(1, (blocks[5] as Markdown.Numbered).number)
        assertTrue(blocks[6] is Markdown.Quote)
        assertTrue(blocks[7] is Markdown.Blank)
        assertTrue(blocks[8] is Markdown.Paragraph)
    }

    @Test fun parsesInlineEmphasis() {
        assertEquals(
            listOf(Span("a "), Span("bold", bold = true), Span(" and "), Span("it", italic = true), Span(" "), Span("x", code = true)),
            Markdown.inline("a **bold** and *it* `x`"),
        )
        assertEquals(listOf(Span("gone", strike = true)), Markdown.inline("~~gone~~"))
        assertEquals(listOf(Span("snake_case_word")), Markdown.inline("snake_case_word"))
        assertEquals(listOf(Span("2 * 3 = 6")), Markdown.inline("2 * 3 = 6"))
        assertEquals(listOf(Span("**unclosed")), Markdown.inline("**unclosed"))
    }

    @Test fun arabicTextIsPreserved() {
        val blocks = Markdown.parse("# ملاحظة\n- [ ] شراء **الحليب**")
        assertEquals("ملاحظة", (blocks[0] as Markdown.Heading).spans.single().text)
        assertEquals(listOf(Span("شراء "), Span("الحليب", bold = true)), (blocks[1] as Markdown.Check).spans)
    }

    @Test fun plainTextAndToggle() {
        assertEquals("Title\nbuy milk\nnote", Markdown.toPlain("# Title\n\n- [ ] buy **milk**\n\nnote"))
        val toggled = Markdown.toggleCheck("x\n- [ ] milk\ny", 1)
        assertEquals("x\n- [x] milk\ny", toggled)
        assertEquals("x\n- [ ] milk\ny", Markdown.toggleCheck(toggled, 1))
        assertEquals("plain", Markdown.toggleCheck("plain", 0))
    }
}
