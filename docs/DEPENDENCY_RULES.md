# RentLedger — Dependency Rules

1. `feature/*` -> depends on `domain/*`, `core/designsystem`, `core/common`. Never accesses DAOs or Room entities directly.
2. `domain/*` -> pure Kotlin + `kotlinx.coroutines` + `core/common` pure utilities only. Never imports `androidx.room`, `android.content`, or `androidx.compose`.
3. `data/*` -> implements `domain/repository` interfaces using `core/database` DAOs and `domain/accounting` engine.
4. `core/*` -> never depends on `feature/*`.
5. No circular dependencies between packages.
6. All database writes for financial operations run inside Room `withTransaction`.
