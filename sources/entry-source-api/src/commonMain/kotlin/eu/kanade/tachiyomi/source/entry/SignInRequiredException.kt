package eu.kanade.tachiyomi.source.entry

import java.io.IOException

/**
 * What a call asked for needs the user signed in to the service. Any source call may throw it. Katari tells the user to
 * sign in to the source, opens [url] in its web view for them to do so, and repeats what failed once they come back.
 *
 * It is an [IOException] so that an OkHttp interceptor can throw it for every request that lands on a sign-in page.
 */
class SignInRequiredException(val url: String, message: String? = null) : IOException(message)
