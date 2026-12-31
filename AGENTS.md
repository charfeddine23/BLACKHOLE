# Project Coding Rules

## Strict Maximum File Length Rule (800 Lines)
- **No Kotlin source file (`.kt`) under `app/src/` may exceed 800 lines.**
- Before adding substantial code to any file approaching 750 lines, split cohesive helpers, composables, or extension functions into sibling files in the same package.
- This rule is automatically enforced in two places:
  1. Gradle task `:app:checkMaxFileLines` (attached to `preBuild` in `app/build.gradle.kts`).
  2. Unit test `FileLineCountRuleTest` in `app/src/test/java/com/example/FileLineCountRuleTest.kt`.
- Any build or test run will fail if a file violates this limit.
