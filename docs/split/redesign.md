# UI redesign audit — LibreChat → Pico

Status: **inventory complete, design decisions pending.** This file holds only measured facts (file counts, locations, effort tiers). The actual design choices — colors, fonts, logo, layout, per-screen look — are **not decided yet**; the owner will fill in section 5 when planning the design. Do not treat anything here as a design spec.

Companion: `docs/split/changetopico.md` (rebrand tiers — Tier A/B strings and assets are tracked there; this file covers the visual/structural side only).

## 1. Component inventory (measured)

| Area | `.tsx` files | Spec/test files | Real UI files |
| --- | --- | --- | --- |
| `client/src/components` | 1,109 | 401 | **~708** |
| `packages/chat/src/components` | 243 | ~100 | **~140** |
| `packages/client/src/components` | 116 | ~30 | **~85** (shared primitives) |
| `client/src/routes` | ~15 | 11 (`__tests__`) | ~15 route/page files |
| **Total real UI files** | | | **~930+** |

Largest feature areas inside `client/src/components` (item count):

- **Chat** — 396 (biggest surface: input, messages, menus, session)
- **SidePanel** — 274 (Agents, Builder, Schedules, Tools)
- **Nav** — 155 (settings tabs live here)
- **Prompts** — 63 · **Conversations** — 46 · **Skills** — 46 · **Messages** — 39
- **Agents** — 37 · **Auth** — 30 · **Endpoints** — 29 · **Artifacts** — 25 · **UnifiedSidebar** — 25
- **Sharing** — 22 · **ui/** — 19 · **Lia** — 17 · **Projects** — 16 · **Input** — 16
- **MCP** — 15 · **MCPUIResource** — 15 · **Channels** — 13 · **Share** — 11 · **Web** — 11
- Small: Insights 7, OAuth 6, Plugins 6, Responses 6, System 6, Bookmarks 6, Appearance 4, Audio 3, Balance 3, SharePoint 3, Banners 2, Code 2, Tools 2, Variables 2

Page-level routes are few (~15: `ChatRoute`, `Root`, `Search`, `ShareRoute`, `Marketplace`, `ChatSettings`, `ResponseReviewRoute`, `ChannelLinkRoute`, `Record`, `RouteErrorBoundary`, `ShareEntry`, `Layouts/*`, `index`) — the app is essentially one chat shell with deep component trees, not many pages.

## 2. Style and theme files (the design center)

The design system is **token-driven** — almost everything resolves through CSS variables, so a re-skin is centralized here rather than spread across components.

- `client/src/style.css` — main stylesheet (Tailwind 4 + overrides)
- `client/src/mobile.css` — mobile-specific rules
- `client/src/components/Chat/Messages/Content/Parts/BackgroundTaskCall.css` — one component-local CSS file
- `packages/client/src/theme/` — **the core design-token layer (7 files)**:
  - `tokens.css` — primitive color/token values
  - `defaults.css` — semantic defaults (light/dark)
  - `theme.css` — active theme wiring
  - `parts.css` — component-part tokens
  - `fonts.css` — font stacks
  - `preflight.css` — reset/base
  - `highContrast.css` — accessibility theme
- `packages/data-provider/src/themes/` — **theme data maps**: `registry.ts` (built-in theme registration), `highContrast.ts` (light+dark token maps), `clickhouse.ts` (ClickUI-derived theme)
- `packages/client/src/components/*.css` — 8 primitive-level CSS files (`Dropdown.css`, `Field.css`, `Tooltip.css`, `InputNumber.css`, `AnimatedTabs.css`, `AnimatePopover.css`, `ChoiceCards.css`, `Spinner.css`)

## 3. Design system facts

- Stack: **Tailwind CSS 4** + **Radix UI / Ariakit** primitives + **lucide** icons.
- Themes are data maps registered in `packages/data-provider/src/themes/registry.ts`; applied via `data-theme` attribute on `<html>` and CSS vars.
- Because primitives in `packages/client` consume the same tokens, changing the token layer reskins the whole app without touching ~930 component files.
- Hardcoded colors still exist inside individual components — a Level-2/3 pass would need a grep for hex/`rgb(`/`text-`-color classes that bypass tokens.

## 4. Redesign effort tiers (1 developer)

| Level | Scope | Effort | What it gets you |
| --- | --- | --- | --- |
| **1 — Re-skin** | New Pico colors/logo/fonts via `data-provider/themes` + `packages/client/src/theme/*` + assets in `client/public/assets` | **3–7 days** | App looks like Pico; ~930 components follow automatically through tokens |
| **2 — Primitive restyle** | New button/dialog/dropdown shapes, radii, shadows, spacing on ~85 shared primitives + `ui/` folder + token values (radius, spacing scales) | **1–2 weeks** | Distinct Pico "feel", still one design system |
| **3 — Full redesign** | New layouts/UX per screen — work through ~930 component files, feature area by feature area | **2–4 months** | A different product visually/structurally |

For rebranding, **Level 1 is sufficient**; Level 2 gives a distinct house style; Level 3 is a separate project after beta.

## 5. Design decisions — TBD (owner to fill in)

Nothing below is decided yet. Fill this section when the design is planned.

- [ ] Brand colors (primary, secondary, accent, danger, surface tones — light + dark)
- [ ] Logo assets (SVG/wordmark, favicon set, app icon) — target `client/public/assets`
- [ ] Typography (font families, weights, scale) — lands in `fonts.css` + `fonts.css` sources
- [ ] Which level to execute: 1 / 2 / 3
- [ ] New theme name + `data-theme` id (note: `data-theme="librechat"` is a wire identifier — see `changetopico.md` Tier C, needs compat shim)
- [ ] Component-part tokens to override (`parts.css` scope)
- [ ] Screens needing bespoke layout (if Level 3): list per feature area
- [ ] Dark/light variant of Pico palette; high-contrast theme alignment (current `high-contrast` theme must keep WCAG ratios — see `highContrast.ts` comments)
- [ ] Where upstream attribution/logo credit goes, if any (MIT requires copyright notice retention, not logo)

## 6. When executing — touch order (suggested)

1. Tokens: `packages/data-provider/src/themes/*` new Pico theme map → `packages/client/src/theme/tokens.css`, `defaults.css`, `fonts.css`
2. Primitives: `packages/client/src/components/*.css` + primitive `.tsx` files
3. Shell: `client/src/style.css`, `mobile.css`, index.html assets
4. Verify: run app, check light/dark/high-contrast, run `packages/client` theme specs + client component tests; screenshots per feature area
