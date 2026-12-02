# Entry SDK ABI baselines

These encoded JARs are immutable verification inputs for already-built Katari extensions. Each is the `classes.jar` of
an SDK artifact, which is what extensions compile against, built from the change that releases that SDK version. A new
SDK release adds baselines; an existing one is never replaced. A release that Katari stops loading the previous SDK's
extensions in removes that SDK's baselines.

| Baseline | Artifact | SHA-256 after Base64 decoding |
| --- | --- | --- |
| `entry-source-api-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:entry-source-api-android:sdk-5.0.0` | `1259efdaf6e1d15a244940ea9163f5df64048ffde19f6edaf0742c04e2a73261` |
| `book-api-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:book-api-android:sdk-5.0.0` | `8cfdde46b26d4527991ec0154658dc8c72495e0b683d46f189b9cdec914b9437` |
| `core-common-sdk-5.0.0.jar.b64` | `com.github.pa2x2.katari:core-common:sdk-5.0.0` | `1b92614a78560b28ceefb9efd841fc8f2dcd04f5316ed25e99dff62dea436c32` |

`./gradlew verifyEntrySdkAbi` compares each baseline with Katari's three SDK modules together. From `core-common` it
compares only `eu.kanade.tachiyomi.network`, `eu.kanade.tachiyomi.util` and `tachiyomi.core.common.util.lang`; the rest
of that module is app code the SDK publishes only because `entry-source-api` depends on it.
