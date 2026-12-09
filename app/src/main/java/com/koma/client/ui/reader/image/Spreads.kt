package com.koma.client.ui.reader.image

/**
 * Groups pages into what one pager page shows.
 *
 * Single mode: one page each. Double mode: the cover (page 0) stands alone — matching how
 * printed volumes open — then pages pair up (1+2, 3+4, …). Pages in [widePages] (already
 * double-width scans) always stand alone and restart the pairing after them.
 */
fun buildSpreads(pageCount: Int, double: Boolean, widePages: Set<Int> = emptySet()): List<List<Int>> {
    if (pageCount <= 0) return emptyList()
    if (!double) return (0 until pageCount).map { listOf(it) }
    val out = mutableListOf<List<Int>>()
    out += listOf(0)
    var i = 1
    while (i < pageCount) {
        if (i in widePages || i + 1 >= pageCount || (i + 1) in widePages) {
            out += listOf(i)
            i += 1
        } else {
            out += listOf(i, i + 1)
            i += 2
        }
    }
    return out
}

/** Index of the spread that contains [page] (0 if not found). */
fun spreadIndexOf(spreads: List<List<Int>>, page: Int): Int =
    spreads.indexOfFirst { page in it }.coerceAtLeast(0)
