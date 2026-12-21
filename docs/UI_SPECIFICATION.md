# RentLedger — UI Specification ("Editorial Ledger")

## 1. Design System Tokens
- **Theme**: Material 3 (`dynamicColor = false` to preserve RentLedger's Editorial Ledger brand palette, supporting Light, Dark, and System modes).
- **Light Palette**: Primary `#640023`, PrimaryContainer `#881337`, Tertiary `#003815` / Success `#15803D`, Error `#BA1A1A`, Surface `#FAF9F7`, SurfaceContainerLowest `#FFFFFF`, OutlineVariant `#E5D9DB`.
- **Dark Palette**: Primary `#FFB2BD`, PrimaryContainer `#881337`, Tertiary `#79DB8D`, Error `#FFB4AB`, Surface `#121413`, SurfaceContainerLowest `#0D0E0E`, OutlineVariant `#574144`.
- **Typography**:
  - Display & Headlines: `Libre Franklin` (`R.font.libre_franklin`)
  - Titles, Body, Labels: `Outfit` (`R.font.outfit`)
  - Currency (`৳`), Meter Readings, Reference IDs: `JetBrains Mono` (`R.font.jetbrains_mono`, `MonoTextStyles.Large = 17.sp`) with `fontFeatureSettings = "tnum"`.

## 2. Layout, Compact Density & Accessibility Rules
- `enableEdgeToEdge()` with proper `WindowInsets` on TopAppBar, Bottom NavigationBar, and scrollable content.
- **Compact `AppSpacing` tokens**: `12.dp` horizontal screen margins, `10.dp` vertical/section gaps, `12.dp` (`10.dp` compact) card padding, `6.dp`–`8.dp` row/chip spacing.
- **Dashboard Layout**: Merged `< Month >` + `Monthly/Annual` filter row, slim Hero NOI card with direct Income/Expense shortcuts, 2x2 compact KPI grid, interactive 6-month collection vs. due bar chart (`64.dp` bars + tap tooltip), 5 compact recent transactions, and a circular `+` Speed-Dial FAB (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`) with scrim overlay and `BackHandler` support.
- All interactive controls reserve at least `48.dp x 48.dp` touch targets.
- Interactive elements provide `Modifier.testTag(...)` in `snake_case` and non-null `contentDescription` on meaningful icons/images.
- Responsive width constraint (`widthIn(max = 600.dp)` centered where applicable) and `NavigationRail` on `Expanded` screens (`>= 600.dp`).
