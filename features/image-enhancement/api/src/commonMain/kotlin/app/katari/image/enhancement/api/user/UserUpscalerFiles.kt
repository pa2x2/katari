package app.katari.image.enhancement.api.user

import java.io.File

/**
 * The files of the models the user added, each kept under its model's key by file name; a model shows once all of its
 * files are in place, so they may arrive one at a time. Every change to them, whoever makes it, is reported to
 * [watch]'s listeners, which is how sync hears of them. Names other than a model's own files are refused.
 */
interface UserUpscalerFiles {
    /** The file, or null while the model has none of that name. */
    fun file(model: String, name: String): File?

    /** Replaces the file with a copy of [source] in one step, so nothing ever reads half a file. */
    fun put(model: String, name: String, source: File)

    fun remove(model: String, name: String)

    /** Every file of every model kept here, as model key to file names, those of models still arriving included. */
    fun all(): Map<String, List<String>>

    /** Calls [onChange] after each change to a model's file, on the thread that made it, until closed. */
    fun watch(onChange: (model: String, name: String) -> Unit): AutoCloseable
}
