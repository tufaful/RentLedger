# Contributing to RentLedger

Thank you for contributing to RentLedger!

## Principles
1. **Financial Integrity First**: All financial calculations must pass through the Domain accounting engine using integer minor units (`Long` poisha). Never introduce floating-point math for money.
2. **Offline-First**: Do not add cloud dependencies, analytics, or network permissions.
3. **Architecture Boundaries**: Keep `domain` free of Android UI and Room dependencies.
4. **Testing**: Add JUnit/Robolectric tests for any accounting, migration, or backup logic changes.

## Workflow
1. Fork the repository and create a feature branch.
2. Ensure `./gradlew :app:testDebugUnitTest` and `./gradlew :app:lintDebug` pass.
3. Submit a clear pull request describing the change and test evidence.
