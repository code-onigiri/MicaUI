package io.github.micaui.dsl

import io.github.micaui.core.Binding
import io.github.micaui.core.Component
import io.github.micaui.core.CustomLayout
import io.github.micaui.core.CustomWidget
import io.github.micaui.core.ResourceAmount
import io.github.micaui.core.UI

@DslMarker
annotation class MicaDsl

/** Adds the same Java builders to the shared immutable UI definition. */
@MicaDsl
class Scope internal constructor(private val builder: UI.Builder) {
    var padding: Int = 0
    var gap: Int = 0
    var width: Int = -1
    var height: Int = -1
    var minWidth: Int = 0
    var minHeight: Int = 0
    var maxWidth: Int = Int.MAX_VALUE
    var maxHeight: Int = Int.MAX_VALUE
    var tickMarks: Int = 0
    var grow: Int = 0
    var shrink: Int = 0
    private val children = mutableListOf<UI.Builder>()

    fun add(child: UI.Builder) { children += child }
    fun component(component: Component) = add(UI.component(component))
    fun label(id: String, text: String) = add(UI.label(id, text))
    fun button(id: String, text: String) = add(UI.button(id, text))
    fun itemSlot(id: String, slotId: Int) = add(UI.slot(id, slotId))
    fun progressArrow(id: String, progress: Binding<Double>? = null) = add(
        if (progress == null) UI.progressArrow(id) else UI.progressArrow(id, progress))
    fun progressBar(id: String, progress: Binding<Double>, init: Scope.() -> Unit = {}) =
        add(scope(UI.progressBar(id, progress), init))
    fun fuelIndicator(id: String, remaining: Binding<Double>) = add(UI.fuelIndicator(id, remaining))
    fun resourceLabel(id: String, value: Binding<ResourceAmount>) = add(UI.resourceLabel(id, value))
    fun playerInventory(firstSlot: Int) = add(UI.playerInventory(firstSlot))
    fun fluidTank(id: String, value: Binding<ResourceAmount>, init: Scope.() -> Unit = {}) = add(scope(UI.fluidTank(id, value), init))
    fun energyBar(id: String, value: Binding<ResourceAmount>, init: Scope.() -> Unit = {}) = add(scope(UI.energyBar(id, value), init))
    fun custom(id: String, widget: CustomWidget, init: Scope.() -> Unit = {}) = add(scope(UI.custom(id, widget), init))
    fun row(id: String, init: Scope.() -> Unit = {}) = add(scope(UI.row(id), init))
    fun column(id: String, init: Scope.() -> Unit = {}) = add(scope(UI.column(id), init))
    fun panel(id: String, init: Scope.() -> Unit = {}) = add(scope(UI.panel(id), init))
    fun grid(id: String, columns: Int, init: Scope.() -> Unit = {}) = add(scope(UI.grid(id, columns), init))
    fun customLayout(id: String, layout: CustomLayout, init: Scope.() -> Unit = {}) = add(scope(UI.customLayout(id, layout), init))

    internal fun finish(): UI.Builder {
        builder.padding(padding).gap(gap).grow(grow).shrink(shrink)
        builder.width(width).height(height).minWidth(minWidth).minHeight(minHeight)
            .maxWidth(maxWidth).maxHeight(maxHeight).tickMarks(tickMarks)
        builder.children(*children.toTypedArray())
        return builder
    }
}

private fun scope(builder: UI.Builder, init: Scope.() -> Unit): UI.Builder = Scope(builder).apply(init).finish()
fun panel(id: String, init: Scope.() -> Unit = {}): UI.Builder = scope(UI.panel(id), init)
fun row(id: String, init: Scope.() -> Unit = {}): UI.Builder = scope(UI.row(id), init)
fun column(id: String, init: Scope.() -> Unit = {}): UI.Builder = scope(UI.column(id), init)
fun grid(id: String, columns: Int, init: Scope.() -> Unit = {}): UI.Builder = scope(UI.grid(id, columns), init)
