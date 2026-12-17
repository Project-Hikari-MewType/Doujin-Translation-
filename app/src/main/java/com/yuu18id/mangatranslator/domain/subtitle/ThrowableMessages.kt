package com.yuu18id.mangatranslator.domain.subtitle

/**
 * Human readable message for a caught [Throwable].
 *
 * Wrapper errors such as [ExceptionInInitializerError] carry no useful message
 * (Android may even put the failing class name in it), which used to surface as
 * "Gagal membuka subtitle: ExceptionInInitializerError" or the parser class
 * name. This skips wrapper exceptions and reports the deepest cause that has
 * something to say.
 */
fun Throwable.describeForUser(): String {
    val all = generateSequence(this) { it.cause }.toList()

    // Wrapper exceptions (and reflective wrappers inserted by Kotlin object
    // initializers) only hide the real problem. Pick the deepest non-wrapper
    // cause that carries a useful message.
    fun isNoise(t: Throwable): Boolean = t is ExceptionInInitializerError ||
        t is java.lang.reflect.InvocationTargetException ||
        t.message.isNullOrBlank()

    val root = all.lastOrNull { !isNoise(it) }
        ?: all.lastOrNull()
        ?: this

    val label = root.javaClass.simpleName.ifBlank { root.javaClass.name }
    val message = root.message?.takeIf { it.isNotBlank() }
    return if (message != null) "$message ($label)" else label
}
