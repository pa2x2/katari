package app.katari.sync.client.firstsync

import app.katari.sync.client.kind.profile.ProfileKind

/** A profile the account already has, from its record. */
data class AccountProfile(val uuid: String, val name: String)

/**
 * One of this device's profiles, and the account profile proposed as the same person's; null to add it as new.
 * [sameProfile] when it already is that account profile (it carries its identity, as the default profile and every
 * profile shared before the server started over do), so it pairs whatever the person picks. [librarySize] is how many
 * titles its library holds on this device, which tells profiles of one name apart. [off] when it was switched off, or
 * kept only on this device, before, which it stays unless the person says otherwise.
 */
data class ProfilePairing(
    val profileId: Long,
    val uuid: String,
    val name: String,
    val pairedWith: AccountProfile?,
    val sameProfile: Boolean,
    val librarySize: Long,
    val off: Boolean,
) {
    /** Whether it may be kept on this device without syncing it, as every profile but the default one may. */
    val canStayHere: Boolean get() = uuid != ProfileKind.DEFAULT_UUID

    /** Whether it may join as a new profile: every device's default profile is one, and one the account has is that. */
    val canBeNew: Boolean get() = canStayHere && !sameProfile

    /** The answer where the person isn't asked. */
    fun asProposed() = ProfileChoice(profileId, pairedWith?.uuid.takeUnless { off }, onlyHere = off)
}

/** Whose person-level settings a paired profile keeps where both have a value. */
enum class SettingsWinner { ACCOUNT, DEVICE }

/**
 * The person's answer for one of this device's profiles: the account profile it is ([accountUuid]), or null to add
 * it to the account as a new one or, when [onlyHere], to keep it on this device without syncing it; and, for a
 * paired profile, whose settings win.
 */
data class ProfileChoice(
    val profileId: Long,
    val accountUuid: String?,
    val settings: SettingsWinner = SettingsWinner.ACCOUNT,
    val onlyHere: Boolean = false,
) {
    init {
        require(!onlyHere || accountUuid == null) { "A profile paired with the account's syncs" }
    }
}

/**
 * Pairs [local] profiles with [account] ones, each account profile with one device profile at most. A profile that
 * already carries an account profile's identity is that profile; the rest pair by name, ignoring case and surrounding
 * spaces, among the account profiles no device profile is yet, so two profiles of one name pair with two of the
 * account's. The default profile only ever pairs with the account's default, whatever either is called.
 */
internal fun proposePairings(
    local: List<LocalProfile>,
    account: List<AccountProfile>,
    librarySizes: Map<Long, Long>,
    off: Set<String>,
): List<ProfilePairing> {
    val byIdentity = account.associateBy { it.uuid }
    val localIdentities = local.mapTo(HashSet()) { it.uuid }
    val unpaired = account
        .filterNot { it.uuid in localIdentities || it.uuid == ProfileKind.DEFAULT_UUID }
        .toMutableList()
    return local.map { profile ->
        val same = byIdentity[profile.uuid]
        val pairedWith = when {
            same != null -> same
            profile.uuid == ProfileKind.DEFAULT_UUID -> null
            else -> unpaired.firstOrNull { it.name.trim().equals(profile.name.trim(), ignoreCase = true) }
                ?.also { unpaired -= it }
        }
        ProfilePairing(
            profileId = profile.id,
            uuid = profile.uuid,
            name = profile.name,
            pairedWith = pairedWith,
            sameProfile = same != null,
            librarySize = librarySizes[profile.id] ?: 0,
            off = profile.uuid in off,
        )
    }
}

internal class LocalProfile(val id: Long, val uuid: String, val name: String)
