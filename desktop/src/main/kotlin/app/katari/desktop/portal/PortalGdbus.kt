package app.katari.desktop.portal

import app.katari.core.common.platform.LinuxApi
import app.katari.desktop.dbus.Gdbus

/** Linux: the XDG desktop portal, through [Gdbus]. */
@LinuxApi
internal object PortalGdbus : Gdbus(
    bus = Bus.Session,
    destination = DesktopPortal.SERVICE,
    objectPath = DesktopPortal.PATH,
)
