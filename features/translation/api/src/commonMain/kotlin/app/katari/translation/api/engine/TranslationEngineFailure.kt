package app.katari.translation.api.engine

/** An engine that can't be used now or didn't translate, with what the UI needs to say so and offer a way on. */
data class TranslationEngineFailure(
    val engine: TranslationEngineId,
    val engineName: String,
    val problem: TranslationEngineProblem,
)

fun KnownTranslationEngine.failure(problem: TranslationEngineProblem) =
    TranslationEngineFailure(id, engineName, problem)

/**
 * Why an engine can't be used now or didn't translate. The names are stored with chapters that failed.
 *
 * @property mayPass whether asking the engine again later may work without anyone changing anything.
 */
enum class TranslationEngineProblem(val mayPass: Boolean) {
    /** The app the engine translates through isn't on the device. */
    NotInstalled(mayPass = false),

    /** The device is on no network, so its server can't be reached. */
    NoNetwork(mayPass = true),

    /** Nothing answered at the server's address. */
    Unreachable(mayPass = true),

    /** The system doesn't let Katari connect to devices on the local network, where the server is. */
    LocalNetworkDenied(mayPass = false),

    TimedOut(mayPass = true),

    ApiKeyRefused(mayPass = false),

    /** The server wants an API key, and none is saved. */
    ApiKeyMissing(mayPass = false),

    QuotaUsedUp(mayPass = false),

    /** Something answers at the server's address, but not as the engine's kind of server does. */
    WrongServer(mayPass = false),

    /** The engine failed without a reason the person can do something about. */
    Failed(mayPass = true),
}
