package eu.kanade.presentation.util

/** A large [count] in a few characters as the app's language shortens it, such as 1.2K, 128K or 3.4M. */
internal expect fun compactCount(count: Long): String
