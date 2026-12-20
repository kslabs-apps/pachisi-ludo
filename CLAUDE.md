<!-- ks-suite:managed:start -->
<!-- Auto-synced from KS-Suite. Read ../AGENTS.md + .claude/targets.json for universal rules and target workers for ks-ludo. -->
<!-- Wrap builds with ../scripts/quiet-build.sh (16 GB RAM build lock) and keep tests XML/ARIA-first. -->
<!-- ks-suite:managed:end -->

# ks-ludo

Pachisi Ludo: offline Ludo for Android, Kotlin and Compose. Package `com.ks.ludo`, DEV `com.ks.ludo.dev`.

- **Specs:** start at `specs/index.md` (OKF v0.2; one topic per file, front matter, a line in `specs/log.md` for every change). Issue prefix `LD`, ledger `specs/issues.md`.
- **Modules:** `:shared` (rules, pure Kotlin, no Android and no `java.*`) and `:mobile:android` (the app). The other platform folders stay empty on purpose.
- **Constraints (`specs/constraints.md`):** the game never uses the network; the GitHub build has the updater's two permissions (`src/github`), the Google Play build none; no ads, no tracking, no accounts, artwork only in code. A new dependency needs a decision first.
- **Rules of the game** change only together with `specs/rules.md` and a test in `LudoTest`. The save format changes only with a new version line; the version 1 sample stays in the tests.
- **Text:** `mobile/android/src/main/lang/en.json` and `hi.json` together, following `ks-utility/specs/hindi-style.md`. A token is गोटी, the die पासा, a six छक्का, home होम.
- **Never edit `ks-utility/` here.** It is a pinned submodule.
- **Commands** (always through `../scripts/quiet-build.sh`): `specs/testing.md`.
