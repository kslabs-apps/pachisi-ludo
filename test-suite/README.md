# Pachisi Ludo `test-suite/`

Shared KS Core Spec 19 test suite for Pachisi Ludo (`android` and `google-tv`).

- Validate suite schema: `node ks-utility/typescript/tools/test-round.mjs --repo . --validate-only`
- Run unit tests: `./gradlew --max-workers=2 :shared:test :mobile:android:testDebugUnitTest`
- Run full Gradle check: `./gradlew --max-workers=2 check`
- Results are written outside the repo to `~/aiDevTest/results/pachisi-ludo/<version>/` (never committed).
- Device self-test (`KsSelfTestSuite`) runs on the Pixel / emulator / Google TV under the suite device lock.
