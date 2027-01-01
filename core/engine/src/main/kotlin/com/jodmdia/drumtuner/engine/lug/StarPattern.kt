package com.jodmdia.drumtuner.engine.lug

/**
 * Order in which to visit the lugs, 0-based and clockwise from the top. Even counts go straight
 * across and then move on, so opposite sides stay balanced. Odd counts skip one lug each time.
 */
fun starPattern(lugCount: Int): List<Int> {
    require(lugCount in 3..16)
    if (lugCount % 2 == 1) {
        val step = lugCount / 2
        return List(lugCount) { it * step % lugCount }
    }
    val half = lugCount / 2
    val stride = maxOf(1, half / 2)
    val pairs = ArrayList<Int>(half)
    var start = 0
    while (pairs.size < half) {
        var pair = start
        while (pair !in pairs) {
            pairs += pair
            pair = (pair + stride) % half
        }
        start++
    }
    return pairs.flatMap { listOf(it, it + half) }
}
