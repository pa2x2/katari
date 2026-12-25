package app.katari.extension.runtime.jvm.conversion

import com.android.dx.cf.direct.DirectClassFile
import com.android.dx.cf.direct.StdAttributeFactory
import com.android.dx.command.dexer.DxContext
import com.android.dx.dex.DexOptions
import com.android.dx.dex.cf.CfOptions
import com.android.dx.dex.cf.CfTranslator
import com.android.dx.dex.file.DexFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes [apk] with nothing but the dex code of [classes], each a class's internal name and its class file. */
internal fun writeDexedApk(apk: Path, classes: List<Pair<String, ByteArray>>) {
    val options = DexOptions().apply { minSdkVersion = MIN_SDK }
    val dex = DexFile(options)
    val context = DxContext()
    for ((name, bytes) in classes) {
        val classFile = DirectClassFile(bytes, "$name.class", true)
        classFile.setAttributeFactory(StdAttributeFactory.THE_ONE)
        dex.add(CfTranslator.translate(context, classFile, bytes, CfOptions(), options, dex))
    }
    ZipOutputStream(Files.newOutputStream(apk)).use { out ->
        out.putNextEntry(ZipEntry("classes.dex"))
        out.write(dex.toDex(null, false))
        out.closeEntry()
    }
}

private const val MIN_SDK = 26
