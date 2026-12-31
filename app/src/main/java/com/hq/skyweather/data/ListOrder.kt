package com.hq.skyweather.data

/**
 * 返回把 [fromIndex] 位置的元素移动到 [toIndex] 后的新列表。
 * 越界或原位时原样返回；不修改原列表。
 */
fun <T> List<T>.moved(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in indices || toIndex !in indices) return this
    return toMutableList().also { list ->
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
    }
}
