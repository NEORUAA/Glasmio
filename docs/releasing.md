# Releases

All six artifacts share `GROUP` and `VERSION_NAME` in `gradle.properties`. A release tag is `v` followed by that version. The Android, Kotlin, Compose, and NDK versions are pinned in the checked-in Gradle configuration.

Every latest GitHub release must be published as a non-prerelease and include the signed Release APK named `Glasmio-demo.apk`; the README download link resolves this asset. Build the public APK with `:sample:assembleRelease`, `-Pglasmio.requireReleaseFonts=true`, and both `glasmio.symbolFont` and `glasmio.italicFont` set to the host font paths. Sign the APK with the release key before uploading it.

## Demo builds on push

The [Demo workflow](../.github/workflows/demo.yml) uploads an optimized APK on branch and tag pushes. The latest successful `main` build updates the [rolling Demo prerelease](https://github.com/NEORUAA/Glasmio/releases/tag/prerelease). It verifies the new APK digest before removing the previous APK from the prerelease. The workflow extracts the two fonts from a versioned public Demo APK pinned by URL and SHA-256 in the workflow.

Configure `DEMO_SIGNING_KEY` (the base64-encoded Glasmio Release PKCS#12 keystore, alias `glasmio-release`) and `DEMO_SIGNING_PASSWORD` in the `demo-release` environment. Restrict that environment to the `main` branch. Main builds use the stable Demo signing certificate. Other pushes use the runner's debug signature.

## Local staging

```sh
./gradlew testDebugUnitTest lintDebug :sample:assembleDebug \
  publishAllPublicationsToStagingRepository
python3 scripts/verify_consumer.py
python3 scripts/release_bundle.py --allow-unsigned
```

The staging repository is `build/maven`. It includes AARs, sources, Javadoc, POMs, and Gradle module metadata. The consumer check builds a separate application from the Maven coordinates without an included source build. The bundle check validates the six modules, required POM fields, metadata versions, and required artifacts before generating `build/glasmio-central.zip` with checksums.

`--allow-unsigned` is for local inspection. Uploads require signatures.

## Maven Central

Configure these GitHub repository or `maven-central` environment secrets:

| Secret | Value |
| --- | --- |
| `MAVEN_CENTRAL_USERNAME` | Central Publisher Portal user-token username |
| `MAVEN_CENTRAL_PASSWORD` | Central Publisher Portal user-token password |
| `MAVEN_SIGNING_KEY` | ASCII-armored private PGP signing key |
| `MAVEN_SIGNING_PASSWORD` | Signing key password, if configured |

The `io.github.neoruaa.glasmio` namespace must be verified in the publishing account. The signing public key must be available to Maven Central's signature verification. Refer to the [Central token documentation](https://central.sonatype.org/publish/generate-portal-token/) and [Publisher API](https://central.sonatype.org/publish/publish-portal-api/).

The Release workflow runs tests, lint, release assembly, staging, and a fresh consumer build before uploading an automatically published deployment. It checks the tag against `VERSION_NAME` and exits if credentials are absent. It reports success only after Central returns `PUBLISHED`.

For a local signed publication, provide the same names as environment variables, stage artifacts with Gradle, and run:

```sh
python3 scripts/release_bundle.py --upload
```

After publication, run `python3 scripts/verify_consumer.py --central` to build a clean consumer without the staging repository. Update the release status in README and CHANGELOG, and update MeiloX with the fixed version. CI should use published coordinates. Developers can explicitly opt into the local composite build for ongoing work.

## GitHub Packages

Run the [Mirror Maven to GitHub Packages workflow](../.github/workflows/github-packages.yml)
from `main` after the stable GitHub release and Maven Central publication are visible.
Enter the released version to mirror the signed bundle from the successful Release
run into the repository's Packages sidebar. The workflow verifies the registry copy
using its repository token. The installation instructions use Maven Central for
unauthenticated downloads.
