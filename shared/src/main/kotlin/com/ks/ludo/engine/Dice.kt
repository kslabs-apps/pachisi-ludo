package com.ks.ludo.engine

/** Gives 1 to 6. The app rolls with the system's secure random numbers; tests give fixed rolls. */
fun interface Dice {
    fun roll(): Int
}
