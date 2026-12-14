package app.katari.text.recognition.provider.openmodels.paddle

import app.katari.language.api.tag.LanguageTag
import app.katari.text.recognition.provider.openmodels.catalog.PinnedFile

/**
 * Recognition models, one per script group, as PaddlePaddle publishes them: PP-OCRv5 where PaddleOCR has one (the
 * Chinese model is the server variant, the others mobile), and PP-OCRv3 mobile for Arabic, Devanagari, Tamil, and
 * Telugu. Sizes and digests are those of the pinned commit.
 *
 * @property key names the script in the provider's IDs.
 * @property model the repository under `PaddlePaddle` on Hugging Face.
 * @property spaced whether words are separated by spaces, so lines of one region are joined with a space.
 * @property vertical whether the script is also printed in vertical columns, which are read turned on their side.
 * @property rightToLeft whether the script is written from right to left, which the recognizer, reading every line
 * from left to right, returns in the order it is displayed.
 */
internal enum class PaddleOcrScript(
    val key: String,
    val displayName: String,
    languageCodes: List<String>,
    val model: String,
    val commit: String,
    val program: PinnedFile,
    val parameters: PinnedFile,
    val settings: PinnedFile,
    val spaced: Boolean = true,
    val vertical: Boolean = false,
    val rightToLeft: Boolean = false,
) {
    English(
        key = "english",
        displayName = "English",
        languageCodes = listOf("en"),
        model = "en_PP-OCRv5_mobile_rec",
        commit = "267c36e24c331595590fe7bd72bde2436fd286f2",
        program = PinnedFile(217_712, "fd1b6ec722ea841a72d3ba43e527df1d1066d5d7808e0503ee3eec7265188753"),
        parameters = PinnedFile(7_772_315, "3ec8a97ed6cefe8568d3e2ee90bb193299b566a7661aa4fd52d224b96b59f66b"),
        settings = PinnedFile(3_964, "27e91d0582f40168aa218303c76e184bc78fa7a5d105aad0cfbad8458b441067"),
    ),
    Latin(
        key = "latin",
        displayName = "Latin script",
        languageCodes = listOf(
            "fr", "de", "af", "it", "es", "bs", "pt", "cs", "cy", "da", "et", "ga", "hr", "uz", "hu", "id", "oc", "is",
            "lt", "mi", "ms", "nl", "no", "pl", "sk", "sl", "sq", "sv", "sw", "tl", "tr", "la",
        ),
        model = "latin_PP-OCRv5_mobile_rec",
        commit = "ab2cd5cc5fa6309be2e5acdfe66eca2c2c127d57",
        program = PinnedFile(217_712, "820b2ee8e5072de5156c3d55124c2b03c82ef278d59f453f857c0789bacb4da1"),
        parameters = PinnedFile(7_965_915, "53cdc8b481a7394bb108f96d0fb3432b0a8f392e22c7d18f06dbb2d42b8b25f9"),
        settings = PinnedFile(6_817, "0bbe984570f597af3638e50bdf2e8276f3ab26a61966096538b3b0d1849f5c84"),
    ),
    Cyrillic(
        key = "eslav",
        displayName = "Cyrillic",
        languageCodes = listOf("ru", "uk", "be", "bg"),
        model = "eslav_PP-OCRv5_mobile_rec",
        commit = "7553801264d3379d8d2e854971989e5e26c22e03",
        program = PinnedFile(217_712, "3fb6e2e658f5139ff16e35260de8f0577f106a9505c902e1dfc1f4f1d03cc9cb"),
        parameters = PinnedFile(7_811_519, "f11057b05d8517868bca505271278973d706600d9dcc184cbcf5c4512091c32b"),
        settings = PinnedFile(4_538, "025039bac23eb4a308efcefa4d58eab3af440767815c6ba6938468bf6353ee5a"),
    ),
    Korean(
        key = "korean",
        displayName = "Korean",
        languageCodes = listOf("ko"),
        model = "korean_PP-OCRv5_mobile_rec",
        commit = "c02ecaf1f22bfd1c618cce154fd19185b47e663a",
        program = PinnedFile(217_724, "562404e3c590c50c93778d5f0a94df21b47b5ab8f3ea6d47c7f8a7930c3bc844"),
        parameters = PinnedFile(13_342_671, "cac3e5f12cf04aaa77f6a5bc704e4e736ef2908476551891d84b41b4e9090462"),
        settings = PinnedFile(96_039, "f757fa1c40e99edcf27e9cce879b93eb2a51fa46f5ef39095689b8c37dd75998"),
    ),

    /**
     * The model is also trained on Japanese, but reads manga lettering far worse than Manga OCR: it misses outlined
     * text on screentone and reads furigana as columns of their own.
     */
    Chinese(
        key = "chinese",
        displayName = "Chinese",
        languageCodes = listOf("zh"),
        model = "PP-OCRv5_server_rec",
        commit = "b26c3587fda8da3c8ec0ce357214b4d661ff1558",
        program = PinnedFile(325_204, "8e6e12e5d42531840310977fffb58165bf889fc5061408c5a8afdb6985f47fcb"),
        parameters = PinnedFile(84_390_117, "63853f062a5f4089befc16f565a68277618e0da5cb45468b49d11079de0ada77"),
        settings = PinnedFile(148_345, "2c719dba044c4e2228aef8ff92f5f575394d75d24c16de096a33b7cfd902f66d"),
        spaced = false,
        vertical = true,
    ),
    Arabic(
        key = "arabic",
        displayName = "Arabic script",
        languageCodes = listOf("ar", "fa", "ur"),
        model = "arabic_PP-OCRv3_mobile_rec",
        commit = "2feba5ee71822bb7ee0bbecf134e62f8ec9f368a",
        program = PinnedFile(168_414, "adab27210eae2b26c76e90abb8240d33cdf962b50f693e4a0bb3e4836db71f90"),
        parameters = PinnedFile(8_933_978, "ab7a01be7e76cac4b25f52a81a9079856f1b9aa7e4b48370b7efeb77dff63ee7"),
        settings = PinnedFile(1_806, "fd801db0002ff29e8f5908c72a2635eb88d5e744c1aebe0e8d857695a74ae159"),
        rightToLeft = true,
    ),
    Devanagari(
        key = "hindi",
        displayName = "Devanagari",
        languageCodes = listOf("hi", "mr", "ne", "sa"),
        model = "devanagari_PP-OCRv3_mobile_rec",
        commit = "491e1a74ea1ac85937f0bc3c3f8e17a1e1e5508d",
        program = PinnedFile(168_414, "b5c6feb444aff973fbd8d66c4db49acf67a5b4fc732c02dd8abc4741c917d13f"),
        parameters = PinnedFile(8_935_538, "123fb672ec1b8525124f702cc036f74e02cf49a8a7883bb53300e0833c948ead"),
        settings = PinnedFile(1_939, "6fe0006bea90299294cfc7cac5e004b765b33440592975d261d584992bb42a5b"),
    ),
    Thai(
        key = "thai",
        displayName = "Thai",
        languageCodes = listOf("th"),
        model = "th_PP-OCRv5_mobile_rec",
        commit = "9e25080455925d3943f5db885fddc79db6a07ca3",
        program = PinnedFile(217_712, "b92a9442af5ac6da3c6ba30ce1672d00a2d7a0fbd8068ed543ac6dcb9d5c7764"),
        parameters = PinnedFile(7_814_907, "45ec91f2322b58b8d30ba27d18fcfdbb8bf388b918dd978162d2af91e0c66d4b"),
        settings = PinnedFile(4_667, "f6ba7fefc38ca1ff398ddafa75d67d16e0b3757c4e6c833adffee98a981766c9"),
        spaced = false,
    ),
    Greek(
        key = "greek",
        displayName = "Greek",
        languageCodes = listOf("el"),
        model = "el_PP-OCRv5_mobile_rec",
        commit = "b15bcf2467a03a0c079baa4b0347da51e89aaaba",
        program = PinnedFile(217_712, "7fb97d32c52562deb0a0654e0839acbb54cacc0441a857cc1d66e12892337e41"),
        parameters = PinnedFile(7_732_627, "4d69bbb8ed9f84373631d121ab459f8583cd978df813b5fb9b139b7783b05fbd"),
        settings = PinnedFile(3_317, "17d85b2fe2d2f24cd4ab07bcbc33e0c126859b956ced36e281dc65e2d0c1f0bf"),
    ),
    Tamil(
        key = "tamil",
        displayName = "Tamil",
        languageCodes = listOf("ta"),
        model = "ta_PP-OCRv3_mobile_rec",
        commit = "ce23b57838495dd791dcf913f793c5a44f18efdd",
        program = PinnedFile(168_414, "51c647b0a9cfbf43bdf4b7b599c1c039fa9e9ea336edf6dcfac2692d96d87ee4"),
        parameters = PinnedFile(8_925_398, "9bd673fa4cd1b38b7296857ce71a7921f26dfbea3c6600ce999f5d57526b7e26"),
        settings = PinnedFile(1_619, "84e40032f93a1e61c220b8e9007ce73080eaa9680681148df45812eaaee8ea50"),
    ),
    Telugu(
        key = "telugu",
        displayName = "Telugu",
        languageCodes = listOf("te"),
        model = "te_PP-OCRv3_mobile_rec",
        commit = "f5b62d6aac99e90e16484d7da23ca5b506ab58d5",
        program = PinnedFile(168_414, "b96e978ee7f083da1413873088302ed9b7189eb8c529081c4b80565924b0d175"),
        parameters = PinnedFile(8_931_378, "d44718384934f27c492ced68710200a22c7e3d10be1201e3ab606b02026f948e"),
        settings = PinnedFile(1_798, "c7206e28aea512d2f512e14cc77df095bcfab1ea3cbe0482e972d9e590ffe4d4"),
    ),
    ;

    val languages: Set<LanguageTag> = languageCodes.map(LanguageTag::require).toSet()

    companion object {
        fun forLanguage(language: LanguageTag): PaddleOcrScript? {
            val primary = language.value.substringBefore('-')
            return entries.firstOrNull { script -> script.languages.any { it.value.substringBefore('-') == primary } }
        }
    }
}
