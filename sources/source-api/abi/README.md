# Supported legacy extension ABI baselines

These encoded JARs are immutable verification inputs for already-built manga extensions. They cover the original upstream Mihon 1.6 `source-api` runtime ABI, the supported Keiyoushi 1.6 extension surface and tachiyomix 1.7 as it stands before its release. They do not cover earlier legacy source APIs published by this fork or the Entry SDK.

| Baseline | Revision | Meaning | SHA-256 after Base64 decoding |
| --- | --- | --- | --- |
| `upstream-mihon-source-api-1.6.jar.b64` | `8407439b8a15fd2efc68693605c5e9a639df2494` | Original-upstream `upstream-main` source API used as the 1.6 baseline | `2204a07ed2e89bcee8fac8808269808a00d629880bd8c5b720ad75c7c7901d90` |
| `keiyoushi-extensions-lib-1.6-6e0c96cea8.jar.b64` | `6e0c96cea8` | Keiyoushi extensions-lib 1.6 compile surface used by the first 1.6 repository extensions | `b77f2f2d01ca03a5362eb6477c272f0392ebf5725b62a17ac657b7e1ad9791a2` |
| `mihon-tachiyomix-1.7-3467baf88c.jar.b64` | `3467baf88cc0f42341a230875aafbd55463c8654` | Mihon's tachiyomix `main` on 2026-12-10, after `1.7.0-pr1`; replace it with the 1.7.0 release once there is one, and drop its mark in `app/extension-compatibility.json` | `f82b0f83040d3bae79e4c667ae5b8ac4c730c2b41c3c51ab473cbe49b50c2455` |

The original Mihon JAR was produced from a clean checkout of the stated commit with JDK 21 and:

```shell
./gradlew --quiet :sources:source-api:assemble
```

The stored file is the Base64 encoding of:

```text
sources/source-api/build/intermediates/aar_main_jar/androidMain/syncAndroidMainLibJars/classes.jar
```

The Keiyoushi JAR is `classes.jar` from the JitPack artifact
`com.github.keiyoushi:extensions-lib:6e0c96cea8` used by extensions-source for its 1.6 compile classpath.

The tachiyomix 1.7 JAR is `classes.jar` from the JitPack artifact
`com.github.mihonapp:tachiyomix:3467baf88c`.

Run all legacy ABI checks with:

```shell
./gradlew --quiet verifyLegacySourceAbi
```
