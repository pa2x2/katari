package app.katari.gradle.linuxpackage

import app.katari.gradle.appimage.APPIMAGE_ARCHITECTURE
import app.katari.gradle.appimage.AssembleAppDirTask
import app.katari.gradle.appimage.PackAppImageTask
import app.katari.gradle.appimage.appImageTools
import app.katari.gradle.appimage.provisionAppImageTools
import app.katari.gradle.deb.PackDebTask
import app.katari.gradle.desktop.DesktopTarget
import app.katari.gradle.desktoppackage.DesktopPackaging
import app.katari.gradle.desktoppackage.PackagedApp
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

/**
 * x86_64 Linux: `packageAppImage` packs the app into `build/appimage/<name>-<version>-x86_64.AppImage`, and
 * `packageDeb` packs the same into `build/deb/<name>-<version>-amd64.deb`, both from the folder `assembleAppDir` lays
 * out.
 */
internal object LinuxPackaging : DesktopPackaging {
    override val target = DesktopTarget.LINUX_X64

    override val packageTasks = listOf("packageAppImage", "packageDeb")

    override fun register(project: Project, app: PackagedApp) = with(project) {
        val identity = app.identity
        val tools = appImageTools()
        val provisionTools = provisionAppImageTools(tools)
        val assembleAppDir = tasks.register<AssembleAppDirTask>("assembleAppDir") {
            description = "Lays out the desktop app with its runtime as the folder its Linux packages are packed from."
            dependsOn(app.check)
            jars.from(app.jars)
            jarNames.set(app.jarNames)
            unusedFiles.set(app.unusedFiles)
            runtimeHome.set(app.runtime)
            mainClass.set(app.mainClass)
            jvmArguments.set(app.jvmArguments)
            applicationId.set(identity.applicationId)
            displayName.set(identity.displayName)
            directoryName.set(identity.directoryName)
            linkSchemes.set(identity.linkSchemes)
            icon.set(app.icon)
            splash.set(app.splash)
            appDir.set(layout.buildDirectory.dir("appimage/${identity.fileName}.AppDir"))
        }
        tasks.register<PackAppImageTask>("packageAppImage") {
            group = "distribution"
            description = "Packs the desktop app into an AppImage; -Pdesktop-release packs the release."
            dependsOn(provisionTools)
            appDir.set(assembleAppDir.flatMap { it.appDir })
            toolPins.set(listOf(tools.appimagetool.sha256, tools.runtime.sha256))
            appimagetool.set(tools.appimagetool.file)
            runtime.set(tools.runtime.file)
            appImage.set(
                layout.buildDirectory.file(
                    "appimage/${identity.fileName}-${project.version}-$APPIMAGE_ARCHITECTURE.AppImage",
                ),
            )
        }
        tasks.register<PackDebTask>("packageDeb") {
            group = "distribution"
            description = "Packs the desktop app into a Debian package; -Pdesktop-release packs the release."
            appDir.set(assembleAppDir.flatMap { it.appDir })
            packageName.set(identity.directoryName)
            applicationId.set(identity.applicationId)
            version.set(project.version.toString())
            licence.set(layout.settingsDirectory.file("LICENSE"))
            deb.set(layout.buildDirectory.file("deb/${identity.fileName}-${project.version}-amd64.deb"))
        }
        Unit
    }
}
