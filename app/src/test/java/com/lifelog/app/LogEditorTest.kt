package com.lifelog.app

import com.lifelog.app.data.Activity
import com.lifelog.app.ui.screens.prioritizedActivitiesForEditing
import org.junit.Assert.assertEquals
import org.junit.Test

class LogEditorTest {
    private fun activity(id: Long) = Activity(
        id = id,
        name = "活动$id",
        icon = "circle",
        color = 0,
        categoryId = null,
    )

    @Test
    fun editedActivity_isFirstWithoutChangingOtherOrder() {
        val activities = listOf(activity(1), activity(2), activity(3))
        assertEquals(
            listOf(3L, 1L, 2L),
            prioritizedActivitiesForEditing(activities, initialActivityId = 3).map { it.id },
        )
    }

    @Test
    fun missingOrNullInitialActivity_keepsOriginalOrder() {
        val activities = listOf(activity(1), activity(2), activity(3))
        assertEquals(
            listOf(1L, 2L, 3L),
            prioritizedActivitiesForEditing(activities, initialActivityId = null).map { it.id },
        )
        assertEquals(
            listOf(1L, 2L, 3L),
            prioritizedActivitiesForEditing(activities, initialActivityId = 99).map { it.id },
        )
    }
}
