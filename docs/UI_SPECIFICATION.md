# RentLedger — UI Specification

## 1. Design System Tokens
- **Themes**: Material 3 (`dynamicColor = false` to preserve RentLedger's brand palettes) with **3 selectable color themes** persisted in DataStore, each supporting **Light**, **Dark**, and **System** modes (`ThemeMode`):
  1. **Editorial Burgundy** (`AppTheme.BURGUNDY`, default):
     - Light: Primary `#640023`, PrimaryContainer `#881337`, Tertiary `#003815` / Success `#15803D`, Error `#BA1A1A`, Surface `#FAF9F7`, SurfaceContainerLowest `#FFFFFF`, OutlineVariant `#E5D9DB`.
     - Dark: Primary `#FFB2BD`, PrimaryContainer `#881337`, Tertiary `#79DB8D`, Error `#FFB4AB`, Surface `#121413`, SurfaceContainerLowest `#0D0E0E`, OutlineVariant `#574144`.
  2. **Emerald Ledger** (`AppTheme.EMERALD`):
     - Light: Primary `#065F46`, PrimaryContainer `#D1FAE5`, Secondary `#0F766E`, Tertiary `#9A3412`, Surface `#F6F8F7`, OutlineVariant `#C9D5CF`.
     - Dark: Primary `#6EE7B7`, PrimaryContainer `#04523C`, Secondary `#5EEAD4`, Tertiary `#FDBA74`, Surface `#0E1412`, OutlineVariant `#3E4E47`.
  3. **Classic iOS** (`AppTheme.CLASSIC_IOS` — skeuomorphic iOS 6 aesthetic via `LedgerThemeStyle` & `ClassicIosShapes`):
     - Light: Primary `#2E66B3`, Surface `#CFD6DC` (pinstriped backdrop `#C5CFD9` / `#DEE5EC`), beveled porcelain cards (`#FFFFFF` → `#F0F4F8`), wet-glass blue top bar, steel-blue hero card, glossy aqua-blue buttons/FAB, dark carbon-glass bottom bar/rail with ice-blue active glow (`#58B9FF`).
     - Dark: Primary `#6EA8FE`, Surface `#141920` (dark pinstripe `#10151C` / `#1C2430`), smoked glass cards (`#2C3645` → `#1A212B`), dark gloss top bar, deep steel-blue hero card, glossy blue buttons/FAB, deep carbon-glass bottom bar/rail (`#66C0FF` active glow).
- **Typography**:
  - Display & Headlines: `Libre Franklin` (`R.font.libre_franklin`)
  - Titles, Body, Labels: `Outfit` (`R.font.outfit`)
  - Currency (`৳`), Meter Readings, Reference IDs: `JetBrains Mono` (`R.font.jetbrains_mono`, `MonoTextStyles.Large = 17.sp`) with `fontFeatureSettings = "tnum"`.

## 2. Layout, Compact Density & Accessibility Rules
- `enableEdgeToEdge()` with proper `WindowInsets` on TopAppBar, Bottom NavigationBar, and scrollable content.
- **Compact `AppSpacing` tokens**: `12.dp` horizontal screen margins, `10.dp` vertical/section gaps, `12.dp` (`10.dp` compact) card padding, `6.dp`–`8.dp` row/chip spacing.
- **Dashboard Layout**: Merged `< Month >` / `< Year >` + `Monthly/Annual` filter row, optional **Welcome Quick-Start Card** when portfolio is brand-new, slim Hero NOI card with direct Income/Expense shortcuts, 2x2 compact KPI grid, interactive 6-month collection vs. due bar chart (`64.dp` bars + tap tooltip), 5 compact recent transactions, and a circular `+` Speed-Dial FAB (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`) with scrim overlay and `BackHandler` support.
- **Dialogs, Feedback & Lock Screen**: `AppLockScreen` and all form `AlertDialog`s support `verticalScroll` for small screens, landscape mode, and large font scales; `Snackbar` banners float via `Scaffold` `snackbarHost` or bottom `Box` overlays without shifting screen content.
- All interactive controls reserve at least `48.dp x 48.dp` touch targets.
- Interactive elements provide `Modifier.testTag(...)` in `snake_case` and non-null `contentDescription` on meaningful icons/images.
- Responsive width constraint (`widthIn(max = 600.dp)` centered where applicable) and `NavigationRail` on `Expanded` screens (`>= 600.dp`).
