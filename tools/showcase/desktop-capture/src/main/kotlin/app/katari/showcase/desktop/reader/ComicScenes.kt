package app.katari.showcase.desktop.reader

import app.katari.showcase.desktop.DesktopScene
import app.katari.showcase.desktop.SceneContext
import app.katari.showcase.desktop.chooseProfile
import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import tachiyomi.i18n.*

/** The right-click menu over the first page of Pepper&Carrot's English episode 6, as the phone's comic shots read it. */
internal class ComicScenes : DesktopScene {
    override fun run(scene: SceneContext) {
        chooseProfile("Personal")
        openComicEpisode()
        // The page's actions are for a page that has loaded.
        scene.awaitStill()
        // Over the sky, clear of the speech bubbles.
        Desktop.rightClickAt(Desktop.mainWindow(), 0.62f, 0.2f)
        Desktop.find(Selector.text(MR.strings.set_as_cover))
        scene.capture("desktop-comic-menu")
    }
}
