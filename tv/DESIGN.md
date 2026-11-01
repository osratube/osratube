# OsraTube TV Design System

## Color
- Background: `#101820`
- Surface: `#1A2B3D`
- Surface border: `#2E4660`, 1dp
- Primary: `#1FA3A3`
- Focus ring: `#FF6F61`
- Primary text: `#F7FAFC`
- Secondary text: `#A9B8C7`
- Error: `#FF6F61`

## Shape
- Small/medium radius: `16dp`
- Large radius: `24dp`

## Typography
- Arabic: Noto Naskh Arabic (Regular/Bold), copied from `shared-ui`.
- English: system/default font.
- Scale: Display 40, Headline 32, Label 22, Body 20.

## Focus
- Focus ring: coral `#FF6F61`, 3dp.
- Motion: 150ms.
- General controls: 1.1 scale.
- Content cards: subtle 1.04 scale.
- Selected navigation may use coral fill; focused selected navigation uses a dark surface, coral ring, and an active marker.

## Layout
- Worst-case viewport: 960x540dp.
- Safe area: 48dp total horizontal overscan (24dp per side), 28dp vertical per side.
- Content cards in horizontal rows: `198dp` wide (16:9) with 16dp gaps.
  - While rail is open (220dp taken, 740dp remaining): with 48dp overscan and 16dp row padding, 676dp usable. 3 cards + 3 gaps = 642dp, leaving 34dp -> roughly ~3.1 visible cards per row.
  - While rail is closed (full 960dp): 896dp usable. 4 cards + 4 gaps = 856dp, leaving 40dp -> roughly ~4.2 visible cards per row.
- Title: 2 lines max. Metadata: channel + views.

## Navigation rail
- Push navigation rail: Row layout (rail + content, content takes the remaining width). Content is displaced, not covered.
- Attached to the screen start edge, full height; no outer border and no rounded edge-side corners.
- Width animates 0dp <-> 220dp (150ms). Rail visibility depends ONLY on focus being inside the rail; navigating between screens does not change it.
- Background: solid `#1A2B3D` with a 1dp `#2E4660` divider on the content side. No gradient, no outer border, no rounded corners on the screen-edge side.
- Item layout: 16dp edge padding, 24dp icon, 22sp label, 56dp height, 8dp spacing.
- Focused item: 28dp pill, Primary `#1FA3A3` at 25% opacity, 2dp coral outline inside the rail bounds, white icon/text, no scale.
- Unfocused item: `#B6C2CF`.
- Current destination (not focused): small Primary dot. The dot is hidden while the item is focused so it cannot overlap the coral outline.
- Opens from content via the start-direction key; exit direction or Back closes it and returns focus to content.
- Back behavior: first Back closes the rail, next Back at the root goes to the profile picker.
- RTL support: rail on the right edge in Arabic.
- Animation: 150ms.
