package io.github.micaui.dsl

import io.github.micaui.core.Binding
import io.github.micaui.core.ResourceAmount
import io.github.micaui.core.Theme
import io.github.micaui.headless.Preview
import io.github.micaui.core.UI
import io.github.micaui.core.UiSession
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class UiDslTest {
    @Test fun sameTreeAndLayoutAsJavaBuilder() {
        val kotlin = panel("root") {
            padding = 8
            gap = 4
            label("title", "Ore Washer")
            row("row") { gap = 6; itemSlot("input", 0); progressArrow("progress"); itemSlot("output", 1) }
        }.build()
        val java = UI.panel("root").padding(8).gap(4).children(UI.label("title", "Ore Washer"),
            UI.row("row").gap(6).children(UI.slot("input", 0), UI.progressArrow("progress"), UI.slot("output", 1))).build()
        assertEquals(java, kotlin)
        val ui = UiSession(listOf(UiSession.Window("main", "", kotlin, 0, 0, false))) { it.length * 6 }
        ui.resize(300, 200)
        assertNotNull(ui.frame().slotAt(ui.frame().view("input").bounds().x().toDouble(), ui.frame().view("input").bounds().y().toDouble()))
    }
    @Test fun kotlinDefinitionSupportsComponentsResourcesAndDynamicPreview() {
        val water = Binding.constant(ResourceAmount(4, 8, "mB", 0xff24a0ff.toInt()))
        val initial = panel("body") {
            component { UI.label("initial", "Initial") }
        }.build()
        val result = Preview.render(100, 100, 1, { width ->
            UiSession(listOf(UiSession.Window("main", "", initial, 0, 0, false)), width)
        }, { session ->
            session.replaceRoot("main", panel("body") {
                fluidTank("tank", water) { minHeight = 50; tickMarks = 4 }
            }.build())
        }, Theme.VANILLA)
        assertNull(result.frame().view("initial"))
        assertEquals(50, result.frame().view("tank").bounds().height())
        assertTrue(result.layoutJson().contains("\"id\":\"tank\""))
    }
}
