# Entry SDK ABI baselines

These encoded JARs are immutable verification inputs for already-built Katari extensions. Each is the `classes.jar` of
an SDK artifact, which is what extensions compile against, built from the change that releases that SDK version. An
existing baseline is never replaced. A release that Katari stops loading the previous SDK's extensions in removes that
SDK's baselines.

| Baseline | Artifact | SHA-256 after Base64 decoding |
| --- | --- | --- |
| `entry-source-api-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.0.0` | `1259efdaf6e1d15a244940ea9163f5df64048ffde19f6edaf0742c04e2a73261` |
| `entry-source-api-sdk-5.1.0.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.1.0` | `83b4129a61a169aaac31a3f5bd8b380c908e5ecbce7b74545f47dc582299f613` |
| `entry-source-api-sdk-5.2.0.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.2.0` | `c3d02c001021b967060c9362e4b6cb4c20195bd82a5de5cc9d6fbcdfcdaed13d` |
| `entry-source-api-sdk-5.3.0.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.3.0` | `e47886298f01e7de9be6fb419e51c1ca55a9a970be1af9a2300a5165f7b8ca79` |
| `entry-source-api-sdk-5.3.1.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.3.1` | `7ae28e32729a542d48c7f32eb147388f094ad91695ed3e21c56f726b72579f3a` |
| `book-api-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:book-api-android:sdk-5.0.0` | `8cfdde46b26d4527991ec0154658dc8c72495e0b683d46f189b9cdec914b9437` |
| `book-api-sdk-5.1.0.jar.b64` | `com.github.pa2x2.katari:book-api-android:sdk-5.1.0` | `664db56e31e0b7029d3f0ef3860f20e1765e285ab5ebcf85fb35b16b5c69144e` |
| `core-common-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:core-common:sdk-5.0.0` | `1b92614a78560b28ceefb9efd841fc8f2dcd04f5316ed25e99dff62dea436c32` |
| `core-common-sdk-5.1.0.jar.b64` | `com.github.pa2x2.katari:core-common:sdk-5.1.0` | `0a2eb2241b8356e4a015d6cf7d277760ac0622a09f12a51a61be511ba5ee6082` |
| `core-common-sdk-5.2.0.jar.b64` | `com.github.pa2x2.katari:core-common:sdk-5.2.0` | `11b1df1755eca30914e3c33bdfa9d3c3230cb34f91637e576e22182fd7f5147c` |

`./gradlew verifyEntrySdkAbi` compares each baseline with Katari's three SDK modules together. From `core-common` it
compares only `eu.kanade.tachiyomi.network`, `eu.kanade.tachiyomi.util` and `tachiyomi.core.common.util.lang`; the rest
of that module is app code the SDK publishes only because `entry-source-api` depends on it.

## For a new release

Every SDK release adds a baseline for each module that changed in those packages since its newest baseline. A module that
didn't is still covered by that one.

1. Build the JARs from the commit that gets the tag:

   ```shell
   ./gradlew :sources:entry-source-api:syncAndroidMainLibJars :sources:book-api:syncAndroidMainLibJars :core:common:syncAndroidMainLibJars
   ```

2. Encode each one, for example:

   ```shell
   jar=build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar
   base64 sources/entry-source-api/$jar > sources/entry-source-api/abi/entry-source-api-sdk-<version>.jar.b64
   sha256sum sources/entry-source-api/$jar
   ```

3. Add the version and its SHA-256 to `entrySdkAbiModules` in the root `build.gradle.kts` and to the table above, and run
   `./gradlew verifyEntrySdkAbi`.
