package io.github.andrianleah.xtratv.core.twitch

/**
 * When a tab's list loads: the first time the tab shows ([show]), and again each time the choices it is asked in change
 * ([ask]). A tab that shows before the choices are known loads as soon as they are; choices that change before the tab has
 * shown ask nothing. [C] holds that list's choices alone, so another list's never start it over.
 */
class LoadOnShow<C : Any>(private val pager: Pager<*>) {
    private var shown = false

    /** What the list was last to be asked in; null until it is known. */
    private var choices: C? = null

    fun show() {
        if (shown) return
        shown = true
        if (choices != null) pager.load()
    }

    /** Call it once [choices] are where the pager's requests read them. */
    fun ask(choices: C) {
        if (choices == this.choices) return
        this.choices = choices
        if (shown) pager.load()
    }
}
