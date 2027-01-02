package app.katari.gradle.platformparity

/*
 * A4. The app runs on several operating systems of one platform, as the desktop's Linux and Windows. What it asks of
 * them is a contract of `DesktopSystem`, which each system answers in a module of its own, and the app finds the one
 * it was built with as it starts. So only such a module, and what it alone brings along, may name a system or what one
 * of them has: elsewhere, a check of the system's name or a path only Linux has is where another system would need a
 * branch. Nothing depends on such a module to compile either, or its code would be in reach of the whole app.
 */

internal fun operatingSystemFindings(codebase: PlatformCodebase): List<PlatformFinding> =
    codebase.files
        .filter { it.platform == null || it.platform == Platform.DESKTOP }
        .filter { it.sourceSet.module.path in codebase.appModules - codebase.operatingSystemModules }
        .flatMap(::operatingSystemNames) +
        codebase.modules.modules.values.flatMap { module ->
            (module.dependencies intersect codebase.operatingSystemRoots).map { system ->
                PlatformFinding(
                    "${module.path}/build.gradle.kts",
                    1,
                    "depends on $system, which answers for one operating system; depend on the contracts it implements",
                )
            }
        }

private fun operatingSystemNames(file: PlatformFile): List<PlatformFinding> =
    OPERATING_SYSTEM_NAMES.flatMap { it.findAll(file.codeWithStrings) }.map { use ->
        PlatformFinding(
            file.relativePath,
            file.lineNumberAt(use.range.first),
            "${use.value.trim('"', '(')} belongs to one operating system; ask for what it gives through DesktopSystem",
        )
    }

private val OPERATING_SYSTEM_NAMES = listOf(
    // Asking which system this is, of the JVM, JNA, Skiko or the Compose runtime
    Regex(""""os\.name"|\bis(?:Linux|Windows|Mac|MacOS)\(|\bhostOs\b|\bDesktopPlatform\.Current\b"""),
    // Linux's folders and the names of its services
    Regex(""""/(?:proc|etc|usr|dev|sys|run|var|opt|tmp)\b[^"]*"""),
    Regex("""\bXDG_[A-Z_]+|"xdg-[\w-]+|\borg\.(?:freedesktop|kde|gnome)\.\w+"""),
    // Windows' variables and registry
    Regex(""""(?:LOCALAPPDATA|APPDATA|PROGRAMFILES|SystemRoot)"|\bHKEY_\w+"""),
    // Native libraries by one system's file name, and the bindings JNA has for one system
    Regex("""\b[\w-]+\.(?:so|dll|dylib)\b(?=[.\d]*")"""),
    Regex("""\bcom\.sun\.jna\.platform\.\w+|\bsun\.awt\.(?:X11|windows)\b"""),
)
