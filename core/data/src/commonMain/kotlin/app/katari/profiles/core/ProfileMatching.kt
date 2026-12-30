package app.katari.profiles.core

/** What tells whether two copies of a profile, such as a device's and a backup's, are the same person's. */
data class ProfileIdentity(val uuid: String, val name: String)

/**
 * Which of [others] each of [profiles] is, both by uuid; those that are none of them are left out. A profile that
 * carries the identity of another is that one. The rest go by name, ignoring case and surrounding spaces, among those
 * no profile is yet, so two profiles of one name match two of the others: pairing a device's profile with an account's
 * gives it that one's identity, which a backup made before doesn't know. The default profile is only ever the default
 * profile, whatever either is called.
 */
fun matchProfiles(profiles: List<ProfileIdentity>, others: List<ProfileIdentity>): Map<String, String> {
    val identities = profiles.mapTo(HashSet()) { it.uuid }
    val known = others.mapTo(HashSet()) { it.uuid }
    val unmatched = others
        .filterNot { it.uuid in identities || it.uuid == ProfileConstants.DEFAULT_PROFILE_UUID }
        .toMutableList()
    return buildMap {
        profiles.forEach { profile ->
            if (profile.uuid in known) {
                put(profile.uuid, profile.uuid)
            } else if (profile.uuid != ProfileConstants.DEFAULT_PROFILE_UUID) {
                val named = unmatched.firstOrNull { it.name.trim().equals(profile.name.trim(), ignoreCase = true) }
                    ?: return@forEach
                unmatched -= named
                put(profile.uuid, named.uuid)
            }
        }
    }
}
