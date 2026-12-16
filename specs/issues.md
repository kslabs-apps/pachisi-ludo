# Issues (ks-ludo)

| ID | Found | Platform | Issue | Status | Fixed in | Test |
|---|---|---|---|---|---|---|
| LD-001 | 2026-12-16 22:10 | Android (self-test) | The self-test reported every short text as cut off in Hindi: it read `TextLayoutResult.hasVisualOverflow` through semantics, which is true for any text narrower than its room, so `u1.language` could never pass. It now measures a cut-off text itself (`TextCutOff.kt`). | fixed | (this commit) | [TextCutOffTest](../mobile/android/src/androidTest/kotlin/com/ks/ludo/TextCutOffTest.kt) |
| LD-002 | 2026-12-16 22:30 | Android | In Settings at large text (font scale 1.5) the floating labels of the Language and Theme fields reached 3 px out of their field. The label now stands above the field. | fixed | (this commit) | [KsSelfTestSuite](../mobile/android/src/androidTest/kotlin/com/ks/ludo/KsSelfTestSuite.kt) step `u3.sizes` |
