package fr.isahab.shbtv.core

/** Compare des numéros du type « v1.2.0 ». */
object Version {
    fun estPlusRecente(candidate: String, installee: String): Boolean {
        val a = decouper(candidate) ?: return false
        val b = decouper(installee) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun decouper(v: String): List<Int>? =
        v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
}
