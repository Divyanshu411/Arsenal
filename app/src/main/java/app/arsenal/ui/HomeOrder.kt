package app.arsenal.ui

/** The [saved] order of the home tiles, over the tiles there are now; new ones go last. */
fun arranged(saved: List<String>, all: List<String>): List<String> {
    val kept = saved.filter { it in all }.distinct()
    return kept + all.filterNot { it in kept }
}

/** [order] with [from] put where [to] is now. */
fun moved(order: List<String>, from: String, to: String): List<String> {
    val target = order.indexOf(to)
    if (target < 0 || from !in order) return order
    return order.toMutableList().apply {
        remove(from)
        add(target, from)
    }
}
