# Pachisi Ludo

English · [हिंदी में पढ़ें](README.hi.md)

> Part of the [KS Labs](https://github.com/kslabs-apps).

**100% offline gameplay · optional update check**

Ludo for friends and family on one phone or tablet. Two to four players or two teams, and the computer can take any seat. No ads, no accounts, and the game never uses the internet.

## Playing

1. Choose the number of players, or two teams of two.
2. Tap a colour to switch it between a person and the computer.
3. If you like, type your own names, up to 8 letters each.
4. Choose how many tokens begin on the board and the house rules, then **Start game**.
5. Tap your corner to roll, then tap a ringed token to move it.

The game is saved after every roll and move, so you can close the app at any time and continue later. The full rules are in [specs/rules.md](specs/rules.md).

The game has sound: the die, each step, a snake's hiss when a token is cut, a chime and sparks when a token reaches home, and a fanfare with confetti for the winner. Turn it off in Settings or with the speaker button; on silent or vibrate the game stays quiet.

## Android

Android 8.0 or later, phone or tablet. English and Hindi.

## Updates

Looking for updates is off. In Settings, **Check for updates** asks once, and a switch lets the app ask by itself when you open it, at most every 3 days. It asks our public list of versions and sends nothing about you or your game. A new version is installed only when you press **Install**, after its signature was checked. A Google Play build has none of this and no internet permission at all.

## Building

```bash
git clone --recurse-submodules https://github.com/kslabs-apps/pachisi-ludo.git pachisi-ludo
cd pachisi-ludo
./gradlew :mobile:android:assembleDebug   # mobile/android/build/outputs/apk/debug/
./gradlew check                           # unit tests, lint, language files, permission check
```

Needs JDK 17, the Android SDK (compile SDK 37) and Node 23.6 or later (for the language tool). The design is in [specs/](specs/index.md); how it is tested is in [specs/testing.md](specs/testing.md).

## Privacy and licence

The app collects nothing: [PRIVACY.md](PRIVACY.md). MIT licence: [LICENSE](LICENSE).

## What it is made of

- **Artwork:** the board, tokens, die and icons are drawn in code or as vector shapes for this app. There are no bitmap, font or sound files, and nothing is taken from another game. The text uses the fonts of the phone.
- **Libraries:** AndroidX, Jetpack Compose and Material 3 (Apache License 2.0), and [ks-utility](https://github.com/kslabs-apps/ks-utility) (MIT, a pinned submodule). JUnit and AndroidX Test are used only for tests.
- Pachisi is a traditional game; this app contains its own implementation of the rules in [specs/rules.md](specs/rules.md).
