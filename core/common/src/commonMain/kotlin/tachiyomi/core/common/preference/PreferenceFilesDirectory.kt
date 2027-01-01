package tachiyomi.core.common.preference

import app.katari.core.common.platform.PlatformFacility
import okio.Path

/**
 * The folder for the preferences of a platform that keeps them in files ([FilePreferenceStore]), rather than in a
 * store of the system's own.
 */
@PlatformFacility
class PreferenceFilesDirectory(val path: Path)
