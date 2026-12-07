package com.glassos26.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridStateStoreTest {

    @Test
    fun serializeAndDeserializeItems_roundTripsShortcutsFoldersAndWidgets() {
        val shortcut = GridItem.AppShortcut(
            id = "s1",
            packageName = "com.example.app",
            activityName = "com.example.app.MainActivity",
            label = "Example",
            page = 0,
            cellX = 1,
            cellY = 2
        )
        val folder = GridItem.FolderItem(
            id = "f1",
            title = "Work",
            items = listOf(
                GridItem.AppShortcut(
                    id = "s2",
                    packageName = "com.example.docs",
                    activityName = "DocsActivity",
                    label = "Docs",
                    page = 0,
                    cellX = 0,
                    cellY = 0
                )
            ),
            page = 1,
            cellX = 2,
            cellY = 3
        )
        val widget = GridItem.WidgetItem(
            id = "w1",
            isBuiltIn = true,
            builtInType = BuiltInWidgetType.FOCUS_TIMER,
            appWidgetId = -1,
            spanX = 4,
            spanY = 2,
            page = 0,
            cellX = 0,
            cellY = 0
        )

        val json = GridStateStore.serializeItems(listOf(shortcut, folder, widget))
        val restored = GridStateStore.deserializeItems(json)

        assertEquals(3, restored.size)
        assertEquals(shortcut, restored[0])
        assertEquals(folder, restored[1])
        assertEquals(widget, restored[2])
    }

    @Test
    fun serializeAndDeserializeDock_preservesNullSlots() {
        val dock = listOf(
            GridItem.AppShortcut("d0", "com.phone", "Dialer", "Phone", -1, 0, 0),
            null,
            GridItem.AppShortcut("d2", "com.browser", "Browser", "Browser", -1, 2, 0),
            null
        )

        val json = GridStateStore.serializeDock(dock)
        val restored = GridStateStore.deserializeDock(json)

        assertEquals(GridStateStore.DOCK_SLOTS, restored.size)
        assertEquals("com.phone", restored[0]?.packageName)
        assertNull(restored[1])
        assertEquals("com.browser", restored[2]?.packageName)
        assertNull(restored[3])
    }

    @Test
    fun deserializeItems_handlesMalformedOrEmptyJsonGracefully() {
        assertTrue(GridStateStore.deserializeItems("").isEmpty())
        assertTrue(GridStateStore.deserializeItems("not-valid-json").isEmpty())
    }
}
