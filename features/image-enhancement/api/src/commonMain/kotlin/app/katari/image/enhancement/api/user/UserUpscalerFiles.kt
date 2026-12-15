package app.katari.image.enhancement.api.user

import java.io.File

/**
 * The models the user added as files, one per model under its key, which hold all a model needs, so each arrives and
 * goes whole. Every change to them, whoever makes it, is reported to [watch]'s listeners, which is how sync hears of
 * them. A key must be a plain file name.
 */
interface UserUpscalerFiles {
    /** The model's file, or null while there is none. */
    fun file(model: String): File?

    /** Replaces the model's file with a copy of [source] in one step, so nothing ever reads half a model. */
    fun put(model: String, source: File)

    fun remove(model: String)

    /** The keys of the models kept here. */
    fun all(): List<String>

    /** Calls [onChange] after each change to a model's file, on the thread that made it, until closed. */
    fun watch(onChange: (model: String) -> Unit): AutoCloseable
}
