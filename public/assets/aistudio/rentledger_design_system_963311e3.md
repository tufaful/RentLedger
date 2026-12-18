---
name: "RentLedger — Editorial Ledger"
description: "An authoritative, warm-ivory and burgundy Material 3 financial design system for offline-first residential rental management and double-entry accounting in BDT (৳)."
---

## Overview

RentLedger is designed for independent Bangladeshi landlords managing multi-property residential portfolios and double-entry accounts on Android. The visual language pairs **warm editorial clarity** with **financial-grade precision**: warm ivory surfaces reduce glare during long ledger reviews, rich oxblood burgundy anchors primary actions and brand identity, and deep sage green signals verified collections and balanced books.

The design style is **Compact Ledger Minimalism** — crisp 1px structural hairlines, generous breathing room around monetary figures, and strict typographic hierarchy where every BDT (`৳`) figure is immediately scannable.

## Colors

The palette derives from a rich oxblood burgundy primary (`#881337`), paired with a deep sage tertiary (`#15803D`) reserved strictly for positive collections, occupied status, and balanced accounting states, on a warm ivory ground (`#FAF9F7`).

- **Primary (`#640023` / `#881337` container):** Anchors brand identity, active navigation states, and primary financial actions such as collecting rent or posting journal entries.
- **Tertiary (`#003815` / `#15803D`):** Communicates settled payments, occupied units, positive Net Operating Income, and balanced Debit/Credit totals.
- **Error (`#BA1A1A`):** Signals overdue rent receivables, maintenance holds, and debit/expense outflows.
- **Warm Neutral Surfaces:** Layered ivory tiers (`#FFFFFF` lowest card surface over `#FAF9F7` page ground) create clear separation without heavy drop shadows.

```yaml
colors:
  success: "#15803D"
  warning: "#B45309"
  light:
    primary: "#640023"
    on-primary: "#FFFFFF"
    primary-container: "#881337"
    on-primary-container: "#FFECEE"
    secondary: "#8A4C57"
    on-secondary: "#FFFFFF"
    secondary-container: "#FFECEE"
    on-secondary-container: "#531F2A"
    tertiary: "#003815"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#E6F4EA"
    on-tertiary-container: "#003815"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FAF9F7"
    on-background: "#1A1C1B"
    surface: "#FAF9F7"
    surface-dim: "#DADAD8"
    surface-bright: "#FAF9F7"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F4F3F1"
    surface-container: "#EFEEEC"
    surface-container-high: "#E9E8E6"
    surface-container-highest: "#E3E2E0"
    on-surface: "#1A1C1B"
    surface-variant: "#F4ECEE"
    on-surface-variant: "#574144"
    outline: "#8A7174"
    outline-variant: "#E5D9DB"
    inverse-surface: "#2F3130"
    inverse-on-surface: "#F1F1EF"
    inverse-primary: "#FFB2BD"
  dark:
    primary: "#FFB2BD"
    on-primary: "#670024"
    primary-container: "#881337"
    on-primary-container: "#FFECEE"
    secondary: "#FFB2BD"
    on-secondary: "#531F2A"
    secondary-container: "#6E3540"
    on-secondary-container: "#FFD9DD"
    tertiary: "#79DB8D"
    on-tertiary: "#003916"
    tertiary-container: "#005122"
    on-tertiary-container: "#C5FFCA"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#121413"
    on-background: "#E3E2E0"
    surface: "#121413"
    surface-dim: "#121413"
    surface-bright: "#383938"
    surface-container-lowest: "#0D0E0E"
    surface-container-low: "#1A1C1B"
    surface-container: "#1E201F"
    surface-container-high: "#292A29"
    surface-container-highest: "#343534"
    on-surface: "#E3E2E0"
    surface-variant: "#3F2B2E"
    on-surface-variant: "#DEBFC2"
    outline: "#A58A8D"
    outline-variant: "#574144"
    inverse-surface: "#E3E2E0"
    inverse-on-surface: "#2F3130"
    inverse-primary: "#AA304F"
```

## Typography

**Libre Franklin** anchors headlines and section titles with editorial authority, **Outfit** handles UI labels and body copy with clean geometric legibility on mobile viewports, and **JetBrains Mono** renders all BDT (`৳`) currency figures, meter readings, and journal reference IDs with strict tabular alignment (`tabular-nums`).

```yaml
typography:
  display-sm:
    fontFamily: "Libre Franklin"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 42px
    letterSpacing: -0.5px
  display-sm-mobile:
    fontFamily: "Libre Franklin"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.4px
  headline-lg:
    fontFamily: "Libre Franklin"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Libre Franklin"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Outfit"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Outfit"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Outfit"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  body-lg:
    fontFamily: "Outfit"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Outfit"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  body-sm:
    fontFamily: "Outfit"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.2px
  label-lg:
    fontFamily: "Outfit"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Outfit"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.3px
  label-sm:
    fontFamily: "Outfit"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.4px
  mono-lg:
    fontFamily: "JetBrains Mono"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.2px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "JetBrains Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Mobile-first single-column **Fluid Grid** (`390px` base viewport) built on a strict 4px/8px spatial rhythm. **Airy Executive** density applies `20px` horizontal page margins and `16px` vertical gaps between major cards so financial figures never feel cramped. Persistent Material 3 bottom navigation (`Home`, `Properties`, `Tenants`, `Ledger`, `More`) sits at the bottom of destination screens with matching bottom scroll clearance.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 20px
  section: 24px
  page-margin: 20px
```

## Elevation & Depth

**Compact Ledger** elevation relies on **tonal surface layering** paired with **crisp 1px `outline-variant` hairline borders** rather than heavy drop shadows. Elevated white cards (`surface-container-lowest`) sit cleanly on the warm ivory ground (`surface`). Only the primary hero KPI card uses a rich `primary-container` fill to anchor the top of the dashboard.

## Shapes

Structured, architectural corners that reflect accounting precision: `12px` (`md`) for primary cards and containers, `8px` (`DEFAULT`) for nested tiles, inputs, and buttons, `4px` (`sm`) for inline status tags, and `9999px` (`full`) for filter pills and avatar badges.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 20px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, tactile, and restrained. State changes on filter chips and payment method selectors respond in `100ms`, while bottom sheets and task-flow screens enter smoothly in `220ms` with standard Material 3 deceleration. Nothing loops decoratively.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone:** Direct, trustworthy, and matter-of-fact — like a seasoned property accountant. No marketing fluff or celebratory emojis.
- **Capitalisation:** Sentence case for labels, helper text, and transaction descriptions; concise Title Case for screen titles and tab labels.
- **Currency & Numbers:** Always format BDT with the `৳` symbol and comma grouping (`৳ 1,45,000` or `৳ 48,500`), rendered with `tabular-nums`. Never use floating-point decimals for whole-taka summaries unless poisha precision is required.
- **Action Labels:** Verb-object phrases (`Collect Payment`, `Post Journal Entry`, `Generate Rent`, `Export PDF`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **List** → `@components/list.html` — `list-single`, `list-two-line`, `list-leading-icon`, `list-trailing-action`, `list-interactive`, `list-interactive-2`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
