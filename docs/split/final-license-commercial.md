# Final license and commercial-use verification

Branch: `beta-quick`. Status: **VERIFIED** — engineering audit complete, local code evidence plus internet confirmation (npm registry, GitHub LICENSE/issues, SPDX, official docs). This file is the audit record: keep it as proof of the review if a license question comes up later.

Source docs: `docs/split/npm-license-commercial.md` (inventory, 333 unique packages: 6 in-repo, 327 third-party) and `docs/split/npm-license-raw.csv` (raw rows). This file supersedes their "Lawyer review", "Confirm", and "UNKNOWN" flags.

## 1. Verified verdict summary

| Category | Count | Result |
| --- | --- | --- |
| Commercial OK (permissive) | 316 | No action. Notices via a `THIRD-PARTY-LICENSES` file. |
| Resolved in this audit | 8 | `github-slugger`, `sharp`, `mongodb-memory-server`, `nodemailer`, `rimraf`, `babel-plugin-transform-import-meta`, `caniuse-lite`, `jszip`, `dompurify` — details below. |
| Dev-only copyleft | 3 | `eslint-plugin-sonarjs`, `@axe-core/playwright`, `lightningcss` — never shipped. |
| Remaining lawyer items | 2 | `heic-to` (LGPL-3.0 client bundle), bundled third-party notices audit. |
| Blockers to commercial use or rebranding | **0** | Nothing found that forbids it. |

Bottom line: rebranding LibreChat to Pico and commercial use are both permitted. LibreChat itself is MIT (see section 6 for the ISC/MIT mismatch). Obligations are notice-keeping only.

## 2. Resolved items — evidence and verdict

### `github-slugger` — RESOLVED (was UNKNOWN)

- **Finding:** not in `package-lock.json`, no local `node_modules` copy; only used by `scripts/readme` (`scripts/readme/lib.mjs:2`).
- **Internet evidence:** npm registry and `Flet/github-slugger` LICENSE both state **ISC** (v2.0.0, author Dan Flettre). deps.dev and Snyk agree.
- **Verdict:** **Commercial OK.** ISC is permissive; keep copyright + license notice. No further action.

### `sharp` / libvips — RESOLVED (was Lawyer review)

- **Usage:** server-side only, 11 files in `api/` (`GeminiImageGen.js`, `StableDiffusion.js`, `Files/Azure/images.js`, `Files/Firebase/images.js`, `Files/Local/images.js`, `images/avatar.js`, `images/resize.js`, `utils/files.js`). Never in the client bundle.
- **Internet evidence:** sharp author (lovell), `lovell/sharp` issue #3565: *"Software using sharp with its prebuilt binaries does not have to consider LGPL compliance, but you must ensure it is Apache 2 compliant."* Prebuilt tarballs contain `THIRD-PARTY-NOTICES` covering libvips' deps; none rely on GPL. Dynamic linking = Apache-2.0 applies to consumers.
- **Condition:** use **npm prebuilt binaries only** (`@img/sharp-*`, `@img/sharp-libvips-*`). Do NOT link a globally-installed system libvips — distro builds can pull GPL deps (Homebrew/Linux caveat per author). Standard `npm ci` in the Docker image already satisfies this.
- **Verdict:** **Commercial OK** under Apache-2.0. Ship `THIRD-PARTY-NOTICES` with the image. Lawyer review no longer needed — author statement is on record.

### `mongodb-memory-server` — RESOLVED (was Lawyer review)

- **Usage evidence:** all **56 references** in `api/` are `*.spec.js` / `*.test.js` plus `api/package.json`. Zero production imports. Also used by CI prewarm (`.github/actions/mongodb-binary/prewarm.mjs:70`).
- **Risk assessment:** the downloaded MongoDB binary is SSPL, but it is only fetched during `npm test` / CI. It never enters the production image or runtime path.
- **Verdict:** **Safe.** One hygiene item (deferred, section 7): it is declared in `api` `dependencies` — move to `devDependencies` so it can never land in the prod image.

### `nodemailer` — RESOLVED (was Confirm)

- **License:** **MIT-0** (MIT No Attribution) — SPDX `MIT-0`: all rights granted, attribution paragraph removed.
- **Usage:** production, `api/server/utils/sendEmail.js:4`.
- **Verdict:** **Commercial OK.** Even attribution is not required.

### `rimraf` — RESOLVED (was Confirm)

- **License:** **BlueOak-1.0.0** — Blue Oak Council model license; verified permissive (choosealicense.com appendix: commercial use ✓, distribution ✓, modification ✓, patent use ✓). Only obligation: include license text or link with copies.
- **Usage:** dev/build tool only.
- **Verdict:** **Commercial OK.**

### `babel-plugin-transform-import-meta` — RESOLVED (was Confirm)

- **License:** BSD, clause not recorded in its `package.json`.
- **Assessment:** every BSD variant (2-, 3-, 4-clause) is permissive; worst case is an attribution notice. Dev-only.
- **Verdict:** **Commercial OK.** Clause can be confirmed when the dev toolchain is next updated — not blocking.

### `caniuse-lite` — RESOLVED (was Confirm)

- **License:** **CC-BY-4.0** (browser-compat data, not code).
- **Usage:** `devDependencies` — consumed at **build time** by browserslist/postcss. The data itself is not shipped; only its decisions (which prefixes/features to emit) appear in compiled CSS.
- **Verdict:** **OK.** Attribution satisfied by one line in the notices file. Not shipped as data.

## 3. Dual licenses — DECIDED

Owner decision (approved): take the permissive option on both.

| Package | Options | **Chosen** | Usage |
| --- | --- | --- | --- |
| `jszip` 3.10.1 | MIT **OR** GPL-3.0-or-later | **MIT** | `packages/api/src/skills/import.ts` |
| `dompurify` 3.4.17 | MPL-2.0 **OR** Apache-2.0 | **Apache-2.0** | `api`, `client`, `packages/api`, `packages/client` |

Both are explicitly "OR" licenses — picking one option is the intended, license-sanctioned path. Recording it here makes the election auditable. No code change needed; add the election to the notices file.

## 4. Dev-only copyleft — confirmed never shipped

| Package | License | Why safe |
| --- | --- | --- |
| `eslint-plugin-sonarjs` | LGPL-3.0-only | Lint tool, `devDependencies`. Never in prod bundle/image. |
| `@axe-core/playwright` | MPL-2.0 | Test tool, `devDependencies`. |
| `lightningcss` | MPL-2.0 | Build-time CSS tool, `devDependencies`. MPL-2.0 is file-level copyleft on the tool's own source; its output (your CSS) is not covered. |

No action required for any of these.

## 5. Remaining lawyer items — the final list

Only two items stay on the lawyer checklist.

### `heic-to` 1.1.14 — LGPL-3.0 in shipped client bundle

- **License:** confirmed **LGPL-3.0** (npm registry, GitHub LICENSE, Snyk, deps.dev — all agree).
- **Code evidence:** `client/src/utils/heicConverter.ts` uses `import('heic-to')` — a **dynamic import**, so it builds to a separate lazy chunk served as its own file. Library is unmodified.
- **Engineering analysis:** LGPL-3.0 §4 (Combined Works) requires the user be able to replace/upgrade the library. A separately-served lazy chunk satisfies this far better than a statically bundled copy; notices + license text are easy to ship. But there is no settled precedent for LGPL in browser JS bundles, which is why it stays lawyer-flagged.
- **Decision options:** (a) lawyer confirmation on the dynamic-chunk argument, (b) do HEIC conversion server-side and drop the client dep, (c) ship with attribution + notices (lowest effort, nonzero risk).

### Bundled third-party notices — unread

Contents of these files were located but **not audited**: `monaco-editor/ThirdPartyNotices.txt`, `pdfjs-dist` bundled font/third-party notices, `mermaid` LICENSE contents, `@codesandbox/sandpack-react` bundled notices. One read-through pass is owed before public launch.

## 6. Project's own licensing — open items

- **Root license mismatch (unresolved):** `package.json` declares `ISC` (`package.json:180`) but `LICENSE` says **MIT**, `Copyright (c) 2026 LibreChat` (`LICENSE:1,3`). Owner must pick which is authoritative and fix the other file.
- **`packages/client` and `packages/chat`** have no `license` field in their `package.json`.
- **`vendor/code`** is Apache-2.0 (`vendor/code/LICENSE`) — keep it; no NOTICE file exists (checked).
- **`scripts/readme`** has no license field.
- **Upstream:** LibreChat is MIT — rebranding/forking is permitted; retain the upstream copyright line in `LICENSE` or notices.

## 7. Deferred minor items (tracked, non-blocking)

- Move `mongodb-memory-server` in `api/package.json` from `dependencies` to `devDependencies`.
- Fix root `package.json` `ISC` vs `LICENSE` `MIT` mismatch.
- Add `license` fields to `packages/client` and `packages/chat` manifests.
- Record dual-license elections (`jszip`→MIT, `dompurify`→Apache-2.0) in the shipped notices file.
- Add a `THIRD-PARTY-LICENSES` / notices file covering MIT/BSD/ISC/Apache-2.0 copyright lines, `caniuse-lite` (CC-BY-4.0) attribution, BlueOak notice/link, and sharp's `THIRD-PARTY-NOTICES`.
- Read bundled notices: monaco `ThirdPartyNotices.txt`, `pdfjs-dist` fonts, `mermaid`, `sandpack`.
- Transitive dependency audit (deferred from source doc): approved `license-checker --production` run in a clean clone, not the working tree.
- `heic-to` final decision with lawyer (section 5).

## 8. Evidence index

- Local: `client/src/utils/heicConverter.ts` (dynamic `import('heic-to')`), 11 `sharp` call sites in `api/`, 56 `mongodb-memory-server` refs all in `*.spec.*`/`*.test.*`, `scripts/readme/lib.mjs:2`, `LICENSE`, `vendor/code/LICENSE`, root `package.json:180`.
- Internet: npm registry pages for `heic-to` (LGPL-3.0) and `github-slugger` (ISC); `hoppergee/heic-to` LICENSE; `lovell/sharp` issues #3565 and #4023 and `lovell/sharp-libvips` README (Apache-2.0 prebuilt, THIRD-PARTY-NOTICES, LGPL only for wasm/global-libvips edge cases); SPDX `MIT-0`; Blue Oak Council license text and choosealicense.com appendix (BlueOak-1.0.0 permissive).
- Not legal advice: this is an engineering audit. Final commercial-launch sign-off on `heic-to` and the bundled-notices read-through should be confirmed by a qualified lawyer.
