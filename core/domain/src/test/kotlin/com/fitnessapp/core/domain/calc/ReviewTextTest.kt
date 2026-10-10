package com.fitnessapp.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReviewTextTest {

    @Test
    fun readsTheRequestedFormat() {
        val text = ReviewText.parse(
            """
            總結：這週練了 3 次，臥推進步。
            建議：
            1. 補一次腿
            2. 早點睡
            """.trimIndent(),
        )
        assertEquals("這週練了 3 次，臥推進步。", text.summary)
        assertEquals(listOf("補一次腿", "早點睡"), text.suggestions)
    }

    @Test
    fun dropsPreambleAndMarkdown() {
        // The shape Gemini Nano actually replied with on the phone.
        val text = ReviewText.parse(
            """
            好的，身為您的重量訓練教練，我為您總結本週訓練並提供下週的建議。

            **本週總結：**
            本週訓練量略有減少，但臥推表現出色。

            **下週具體建議：**

            1. **優化恢復：** 優先改善睡眠品質。
            2. **肩部穩定性訓練：** 增加肩部穩定性訓練
            """.trimIndent(),
        )
        assertEquals("本週訓練量略有減少，但臥推表現出色。", text.summary)
        assertEquals(listOf("優化恢復： 優先改善睡眠品質。", "肩部穩定性訓練： 增加肩部穩定性訓練"), text.suggestions)
    }

    @Test
    fun replyWithoutLabelsIsAllSummary() {
        val text = ReviewText.parse("這週練得不錯。\n繼續保持。")
        assertEquals("這週練得不錯。\n繼續保持。", text.summary)
        assertEquals(emptyList<String>(), text.suggestions)
    }

    @Test
    fun weekStartsOnMonday() {
        assertEquals(LocalDate.of(2026, 10, 5), WeeklyStats.weekStartOf(LocalDate.of(2026, 10, 10)))
        assertEquals(LocalDate.of(2026, 10, 5), WeeklyStats.weekStartOf(LocalDate.of(2026, 10, 5)))
    }
}
