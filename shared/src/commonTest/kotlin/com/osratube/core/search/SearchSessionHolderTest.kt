package com.osratube.core.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SearchSessionHolderTest {
    @Test
    fun clear_on_profile_switch_only_removes_that_profile() {
        val holder = SearchSessionHolder<String, List<Int>>()
        holder.put("profile-a", listOf(1, 2))
        holder.put("profile-b", listOf(3, 4))

        holder.clear("profile-a")

        assertNull(holder.get("profile-a"))
        assertEquals(listOf(3, 4), holder.get("profile-b"))
        assertEquals(1, holder.size())
    }

    @Test
    fun clear_all_removes_every_profile_session() {
        val holder = SearchSessionHolder<String, List<Int>>()
        holder.put("profile-a", listOf(1))
        holder.put("parent", listOf(2))
        holder.put("profile-b", listOf(3))

        holder.clearAll()

        assertEquals(0, holder.size())
        assertNull(holder.get("profile-a"))
        assertNull(holder.get("parent"))
        assertNull(holder.get("profile-b"))
    }

    @Test
    fun trim_caps_results_on_create_put_and_update() {
        val holder = SearchSessionHolder<String, List<Int>>(trim = { it.take(3) })

        val created = holder.getOrPut("profile-a") { (1..5).toList() }
        assertEquals(listOf(1, 2, 3), created)

        holder.put("profile-a", (1..10).toList())
        assertEquals(listOf(1, 2, 3), holder.get("profile-a"))

        val updated = holder.update("profile-a") { it + listOf(4, 5) }
        assertNotNull(updated)
        assertEquals(listOf(1, 2, 3), updated)
        assertEquals(3, holder.get("profile-a")?.size)
    }
}
