package app.katari.sync.server.web.page.localsource

import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.records.devicechoice.PublishedChoices
import app.katari.sync.server.SyncServices
import app.katari.sync.server.localtitle.StoredLocalTitle

/** A device that syncs with the account, as its local titles concern it. */
internal class LocalSourceDevice(val linked: LinkedDevice, private val choices: PublishedChoices?) {
    /** Whether it takes the account's local titles; what another said it has of them isn't its to lose. */
    val takesTitles: Boolean get() = choices?.syncsLocalSource == true

    /**
     * Whether [title], null for one that isn't saved yet, is in its library, or will be once it did what the page asked
     * of it.
     */
    fun hasInLibrary(title: StoredLocalTitle?): Boolean = title?.requests?.get(linked.id)?.inLibrary
        ?: (title?.holdings?.get(linked.id)?.inLibrary == true || takesByItself(title))

    /**
     * Whether [title] joins its library without being asked to, as the device keeps every title. One it told of before
     * did so already, and may have been taken out there since.
     */
    fun takesByItself(title: StoredLocalTitle?): Boolean =
        choices?.keepsLocalFiles == true && title?.holdings?.get(linked.id) == null
}

/** The account's devices that sync, in its order. */
internal fun SyncServices.localSourceDevices(accountId: Long): List<LocalSourceDevice> {
    val choices = localTitles.deviceChoices(accountId)
    return devices.list(accountId).devices.filterNot { it.backupsOnly }.map { LocalSourceDevice(it, choices[it.id]) }
}
