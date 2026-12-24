package app.katari.translation.api.engine

/**
 * The engines only some devices have, named here so that one chosen elsewhere keeps its name where it is missing, such
 * as on a computer that restored a phone's backup.
 */
enum class PlatformTranslationEngine(val id: TranslationEngineId, val engineName: String) {
    AndroidSystem(TranslationEngineId("android-system"), "Android System Translation"),
    OfflineTranslator(TranslationEngineId("offline-translator"), "Offline Translator"),
}

/** The name of [engine], also where this device doesn't have it; its id where Katari doesn't know it at all. */
fun translationEngineName(engine: TranslationEngineId, known: List<KnownTranslationEngine>): String =
    known.firstOrNull { it.id == engine }?.engineName
        ?: PlatformTranslationEngine.entries.firstOrNull { it.id == engine }?.engineName
        ?: engine.value
