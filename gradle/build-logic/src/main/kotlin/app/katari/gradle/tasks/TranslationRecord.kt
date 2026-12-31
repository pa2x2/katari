package app.katari.gradle.tasks

import java.io.File
import java.security.MessageDigest

/**
 * The English each text's translations were written for or last compared with, as a line of its key and a digest.
 * A translation doesn't show that its English has changed since, so a release compares the English with this.
 */
internal class TranslationRecord(private val file: File) {
    private val digests: Map<String, String> = if (!file.isFile) {
        emptyMap()
    } else {
        file.readLines().filter { it.isNotBlank() }.associate { it.substringBefore(' ') to it.substringAfter(' ') }
    }

    fun fits(english: StringResource): Boolean = digests[english.key.toString()] == digestOf(english)

    /** Writes the record with [compared] added and without the texts [base] no longer has. */
    fun write(base: Map<StringResourceKey, StringResource>, compared: Collection<StringResource>) {
        val current = base.keys.mapTo(mutableSetOf()) { it.toString() }
        val updated = digests.filterKeys { it in current } + compared.associate { it.key.toString() to digestOf(it) }
        file.writeText(updated.toSortedMap().map { (key, digest) -> "$key $digest\n" }.joinToString(""))
    }

    private fun digestOf(english: StringResource): String {
        val text = english.forms.toSortedMap().map { (quantity, form) -> "$quantity=$form" }.joinToString("\n")
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(DIGEST_LENGTH)
    }

    private companion object {
        const val DIGEST_LENGTH = 12
    }
}
