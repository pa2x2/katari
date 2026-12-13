package app.katari.model.builder.formats.paddle

import com.charleskorn.kaml.AnchorsAndAliases
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/** A recogniser's output characters, as its `inference.yml` lists them for CTC decoding. */
internal fun readPaddleCharacters(file: File): List<String> =
    yaml.decodeFromString(InferenceConfig.serializer(), file.readText()).postProcess.characters

private val yaml = Yaml(
    configuration = YamlConfiguration(
        strictMode = false,
        anchorsAndAliases = AnchorsAndAliases.Permitted(),
        codePointLimit = Int.MAX_VALUE,
    ),
)

@Serializable
private class InferenceConfig(@SerialName("PostProcess") val postProcess: PostProcess)

@Serializable
private class PostProcess(@SerialName("character_dict") val characters: List<String>)
