package com.elakse.cube.feel

/**
 * What the hand should notice, said by whoever makes it happen and at the instant it is seen: from the frame of the
 * animation or the touch that causes it, never from a timer of its own. How each one feels is in `Voices.kt`.
 */
sealed interface Cue {
    /** Which switch in Settings silences it; [Result] and [Timer] only follow the main one. */
    enum class Kind { Touch, Cube, Timer, Result }
    val kind: Kind get() = Kind.Touch

    // ---- Controls ----
    /** Something tapped: an icon, a row. */
    data object Tap : Cue
    /** A key going down and coming up: the main action of a screen. */
    data object Press : Cue
    data object Release : Cue
    /** A choice falls into place. */
    data object Select : Cue
    data class Toggle(val on: Boolean) : Cue
    /** A tooth of a slider's wheel, one of its stops, and its end. */
    data object Tooth : Cue
    data object Stop : Cue
    data object Limit : Cue
    data object Open : Cue
    data object Close : Cue
    /** Something heavy arrives. */
    data class Settle(val weight: Float = .5f) : Cue
    /** A point of no return is crossed while dragging. */
    data class Edge(val past: Boolean) : Cue
    /** A case is caught by holding it, or let go. */
    data class Latch(val on: Boolean) : Cue
    /** One of several things that land one after another. */
    data class Reveal(val index: Int) : Cue
    /** Something leaves the screen, or comes back. */
    data object Away : Cue
    data object Back : Cue

    // ---- The cube ----
    sealed interface Cubic : Cue {
        override val kind get() = Kind.Cube
        /** Felt while the layer is still under the finger, not because a turn was completed. */
        val underway get() = false
    }
    /** The finger takes a layer. */
    data object Grab : Cubic { override val underway get() = true }
    /** The mechanism running under the finger. */
    data object Grain : Cubic { override val underway get() = true }
    /** A layer falls into place. */
    data class Notch(val double: Boolean = false) : Cubic
    /** A layer goes back to where it was. */
    data object Spring : Cubic { override val underway get() = true }
    /** A turn the cube makes by itself. */
    data object Turn : Cubic

    // ---- The timer ----
    sealed interface Timing : Cue { override val kind get() = Kind.Timer }
    /** The finger lands on the timer. */
    data object Land : Timing
    /** The light has covered the screen: letting go starts it. */
    data object Ready : Timing
    data object Go : Timing
    data object Finish : Timing
    /** The seconds called during inspection. */
    data object Call : Timing

    // ---- Results ----
    sealed interface Outcome : Cue { override val kind get() = Kind.Result }
    data object Solved : Outcome
    data object Success : Outcome
    data object Mistake : Outcome
}
