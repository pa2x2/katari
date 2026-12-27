package app.katari.localtitle.file

/**
 * The names in [path], a file's place in its title's folder with `/` between folders.
 *
 * @throws IllegalArgumentException for a path that could lead out of the folder.
 */
fun namesInPath(path: String): List<String> {
    val names = path.split('/')
    require(names.none { it.isBlank() || it == "." || it == ".." }) { "Not a path in the title's folder: $path" }
    return names
}
