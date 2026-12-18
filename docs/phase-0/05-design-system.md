# 05 — Design System

## Brand
Namaa (نماء) means *growth*. The mark is a rising sprout formed by two leaves above an upward stroke, set in an electric-blue rounded square. Wordmark "NAMAA | نماء".

## Colour
| Token | Light | Dark | Use |
|-------|-------|------|-----|
| primary | Electric Blue `#1E6BFF` | `#8AB4FF` | actions, selection, progress |
| onPrimary | `#FFFFFF` | `#00285F` | |
| secondary / brand navy | Navy `#0B1F3A` | `#C9D6EA` | headers, emphasis |
| background | `#F6F8FB` | `#0A1220` | |
| surface | `#FFFFFF` | `#111B2C` | cards |
| surfaceVariant | `#EBEFF5` | `#1B2638` | chips, inputs |
| outline | `#C3CAD6` | `#3A475C` | dividers |
| positive | Soft green `#2E9E6B` | `#5FD19A` | income, savings, on-track |
| negative / error | `#D64545` | `#FF8A80` | expense over budget, overdue, warnings only |
| warning | `#E0A100` | `#FFD166` | approaching threshold |

Colour is never the only signal: amounts carry a sign and labels; status chips carry text.

## Typography
Material 3 type scale on the platform font (Roboto for Latin, Noto Sans Arabic on Android for Arabic, both shipped by the OS). Display amounts use `titleLarge`/`headlineSmall` with tabular figures (`fontFeatureSettings = "tnum"`). Line height is increased 10% for Arabic body text through the theme.

## Spacing & shape
4-pt grid: 4, 8, 12, 16, 24, 32. Screen padding 16. Card radius 16, chip radius 8, button radius 12. Elevation: cards tonal (0–1 dp), FAB 3 dp.

## Components (`ui/components`)
`NamaaTopBar`, `SectionCard`, `StatTile`, `AmountText` (sign + colour + currency), `ProgressBarWithLabel`, `EmptyState`, `ConfirmDialog`, `DateField`, `TimeField`, `MoneyField`, `DropdownField`, `ChipRow`, `SearchField`, `ListItemCard`, `BarChart` / `DonutChart` (Canvas, accessible content description with the values), `PriorityChip`, `StatusChip`.

## RTL rules
Use `start`/`end` (never left/right) for padding and alignment; directional icons use `Icons.AutoMirrored`; charts keep chronological order start→end so they read naturally in both directions; amounts and dates are formatted by locale-aware formatters; currency codes stay Latin.

## Motion
Default Material transitions only; no decorative animation.
