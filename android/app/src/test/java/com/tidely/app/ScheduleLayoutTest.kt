package com.tidely.app

import com.tidely.app.ui.scheduleColumnCount
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleLayoutTest {
    @Test
    fun columnsStepDownBeforeTideRowsGetTooNarrow() {
        assertEquals(1, scheduleColumnCount(344))
        assertEquals(1, scheduleColumnCount(390))
        assertEquals(1, scheduleColumnCount(412))
        assertEquals(2, scheduleColumnCount(420))
        assertEquals(2, scheduleColumnCount(700))
        assertEquals(2, scheduleColumnCount(880))
        assertEquals(2, scheduleColumnCount(1024))
        assertEquals(2, scheduleColumnCount(1099))
        assertEquals(4, scheduleColumnCount(1100))
        assertEquals(4, scheduleColumnCount(1280))
        assertEquals(4, scheduleColumnCount(1920))
    }
}
