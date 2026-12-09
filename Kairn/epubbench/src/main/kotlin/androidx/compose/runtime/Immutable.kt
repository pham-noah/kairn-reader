package androidx.compose.runtime

/**
 * Compile-only stand-in for Compose's annotation, so `EpubMeta.kt` compiles verbatim off Android.
 * Nothing in the harness reads it; the shipped file is otherwise unchanged.
 */
@Retention(AnnotationRetention.SOURCE)
annotation class Immutable
