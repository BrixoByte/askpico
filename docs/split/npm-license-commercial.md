# npm packages: necessity and commercial-use inventory

Branch: `beta-quick` (the `split/backend-standalone` branch no longer exists; this file is created on `beta-quick`). Uncommitted. Generated from local files only: no install, no network, no `.env`, no `admin-panel`, no lockfile or package.json change.

Scope: direct dependencies declared in the 11 top-level `package.json` files (634 declarations, 333 unique names). Transitive packages (dependencies of dependencies) are not inventoried. They need the approved `license-checker` run in section 10.

## 1. Summary

- **Unique packages:** 333 (in-repo: 6, third-party: 327).
- **By necessity (third-party):** NECESSARY 120, OPTIONAL (OFF in beta) 59, DEV ONLY 102, DECIDE 46. Unused candidates (no production use found): 0.
- **By commercial category (third-party):** Commercial OK 316, Commercial OK (BSD, clause not recorded) 1, MPL-2.0 file-level 2, Dual (OR) 2, Lawyer review (LGPL) 2, Confirm (not in standard list) 3, UNKNOWN 1.
- **UNKNOWN count:** 1 (`github-slugger`, scripts/readme, not in lockfile).
- **EXPECTED, NOT VERIFIED count:** 0. Every license marked above was read from a local `node_modules` package.json or a manifest, not from memory. The one UNKNOWN is listed separately.
- **Necessity labels are a first pass:** NECESSARY and OPTIONAL labels are based on the feature names in `features.md`. `admin-only-features.md` was not read in this pass, so DECIDE rows and module labels need checking against it.

## 2. Project and workspace licenses

| Location | Name | Version | License | Source |
| --- | --- | --- | --- | --- |
| package.json | LibreChat | v0.8.9 | ISC | package.json:180 |
| api\package.json | @librechat/backend | v0.8.9 | ISC | api\package.json:19 |
| client\package.json | @librechat/frontend | v0.8.9 | ISC | client\package.json:26 |
| packages\api\package.json | @librechat/api | 1.7.56 | ISC | packages\api\package.json:67 |
| packages\data-provider\package.json | librechat-data-provider | 0.8.531 | ISC | packages\data-provider\package.json:40 |
| packages\data-schemas\package.json | @librechat/data-schemas | 0.0.78 | MIT | packages\data-schemas\package.json:58 |
| packages\client\package.json | @librechat/client | 0.4.86 | — | packages\client\package.json (field missing) |
| packages\chat\package.json | @librechat/chat | 0.1.0 | — | packages\chat\package.json (field missing) |
| packages\channel-gateway\package.json | @librechat/channel-gateway | 0.1.0 | MIT | packages\channel-gateway\package.json:41 |
| vendor\code\package.json | @librechat/code | 0.1.0-librechat.a3207a75 | Apache-2.0 | vendor\code\package.json:6 |
| scripts\readme\package.json | readme-translate | (none) | — | scripts\readme\package.json (field missing) |

- **Mismatch (open item, not resolved):** root `package.json` says `ISC` (`package.json:180`), but root `LICENSE` says `MIT License`, `Copyright (c) 2026 LibreChat` (`LICENSE:1`, `LICENSE:3`). Both are read from the files.
- **`packages/client` and `packages/chat`** have no `license` field. Recorded as `—`.
- **`vendor/code`:** `LICENSE` is Apache-2.0 (`vendor/code/LICENSE:2`). No `NOTICE` file exists in `vendor/code` (checked at depth 1).
- **`scripts/readme`** (not in the requested list) has no license field.

## 3. Necessary packages (beta)

Columns are condensed. "Source" is the local `node_modules/<name>/package.json`. Usage is production code only (tests, specs, and e2e excluded). Full rows with file:line are in `docs/split/npm-license-raw.csv`.

| Package | Version | Declared in | Used by | Usage (prod) | License | Category | Conditions | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| @ariakit/react | 0.4.29 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 73 prod uses, e.g. client\src\components\Agents\ResetApprovals.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @ariakit/react-components | 0.1.2 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\client\src\components\ControlCombobox.tsx:13 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @headlessui/react | 2.2.4 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. client\src\components\Bookmarks\BookmarkItem.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-accordion | 1.2.20 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\data-provider\src\artifacts.ts:16 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-alert-dialog | 1.1.23 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\AlertDialog.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-checkbox | 1.3.11 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Checkbox.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-collapsible | 1.1.20 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Collapsible.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-dialog | 1.1.23 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 5 prod uses, e.g. client\src\components\Prompts\dialogs\VariableDialog.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-direction | 1.1.4 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. client\src\components\Chat\Input\ChatForm.tsx:7 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-dropdown-menu | 2.1.24 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\data-provider\src\artifacts.ts:1225 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-hover-card | 1.1.23 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\HoverCard.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-icons | 1.3.0 | dependencies, peerDependencies | client, p/client | 6 prod uses, e.g. client\src\components\Bookmarks\BookmarkItem.tsx:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-label | 2.1.7 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Label.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-popover | 1.1.23 | dependencies, peerDependencies | client, p/client | 6 prod uses, e.g. client\src\components\Chat\Menus\Presets\PresetItems.tsx:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-progress | 1.1.2 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Progress.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-radio-group | 1.3.7 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\data-provider\src\artifacts.ts:2048 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-select | 2.3.7 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\data-provider\src\artifacts.ts:2092 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-separator | 1.1.7 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Separator.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-slider | 1.3.5 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Slider.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-slot | 1.0.2 | peerDependencies | p/client | 3 prod uses, e.g. packages\client\src\components\Button.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-switch | 1.2.5 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\Switch.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-tabs | 1.1.21 | dependencies, peerDependencies | client, p/client | 7 prod uses, e.g. client\src\components\Artifacts\Artifacts.tsx:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @radix-ui/react-toast | 1.2.23 | dependencies, peerDependencies | client, p/client | 4 prod uses, e.g. client\src\components\Artifacts\UndockedArtifacts.tsx:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @rc-component/mini-decimal | 1.1.0 | peerDependencies | p/client | 1 prod uses, e.g. packages\client\src\components\InputNumber.tsx:7 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @react-spring/web | 9.7.5, 10.0.1 | dependencies, peerDependencies | client, p/client | 2 prod uses, e.g. client\src\components\Chat\Landing.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @tanstack/react-query | 4.36.1 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client, p/data-provider | 221 prod uses, e.g. client\src\common\types.ts:11 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @tanstack/react-table | 8.11.7, 8.21.3 | dependencies, devDependencies, peerDependencies | client, p/client | 19 prod uses, e.g. client\src\components\Chat\Input\Files\Table\Columns.tsx:13 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @tanstack/react-virtual | 3.13.23 | dependencies, devDependencies, peerDependencies | client, p/client | 5 prod uses, e.g. client\src\components\Agents\VirtualizedAgentGrid.tsx:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| axios | 1.21.0 | dependencies, peerDependencies | api, p/api, p/data-provider | 62 prod uses, e.g. api\app\clients\prompts\createContextHandlers.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| bcryptjs | 2.4.3 | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. config\reset-password.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| class-variance-authority | 0.7.1 | dependencies, peerDependencies | client, p/client | 26 prod uses, e.g. packages\client\src\components\Alert.tsx:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| clsx | 2.1.1 | dependencies, peerDependencies | client, p/client | 4 prod uses, e.g. client\src\utils\cn.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| compression | 1.8.2 | dependencies | api | 2 prod uses, e.g. api\server\experimental.js:20 | MIT | Commercial OK | Keep copyright and license notice. |  |
| cookie | 0.7.2 | dependencies | api | 9 prod uses, e.g. api\server\controllers\auth\LogoutController.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| cookie-parser | 1.4.7 | dependencies | api | 2 prod uses, e.g. api\server\experimental.js:21 | MIT | Commercial OK | Keep copyright and license notice. |  |
| copy-to-clipboard | 3.3.3 | dependencies | client, p/chat | 15 prod uses, e.g. client\src\components\Artifacts\Artifacts.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| cors | 2.8.5 | dependencies | api | 2 prod uses, e.g. api\server\experimental.js:15 | MIT | Commercial OK | Keep copyright and license notice. |  |
| croner | 10.0.1 | dependencies | p/api, p/data-provider | 2 prod uses, e.g. packages\api\src\schedules\cadence.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| date-fns | 3.3.1 | dependencies | client | 8 prod uses, e.g. client\src\components\Chat\Messages\Content\Parts\LogContent.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| dayjs | 1.11.23 | dependencies | p/data-provider | 3 prod uses, e.g. packages\data-provider\src\parsers.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| dedent | 1.7.0 | dependencies, devDependencies, peerDependencies | api, p/api | 3 prod uses, e.g. client\src\utils\artifacts.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| dompurify | 3.4.17 | dependencies, peerDependencies | api, client, p/api, p/client | 7 prod uses, e.g. client\src\utils\configHtml.ts:1 | (MPL-2.0 OR Apache-2.0) | Dual (OR) | Owner picks one option (section 9). | Dual MPL-2.0 OR Apache-2.0. Owner picks option. |
| dotenv | 16.4.7 | dependencies | api | 11 prod uses, e.g. api\config\credentials.js:1 | BSD-2-Clause | Commercial OK | Keep copyright and license notice. |  |
| express | 5.2.1 | dependencies, peerDependencies | api, p/api | 290 prod uses, e.g. api\server\controllers\agents\callbacks.js:1583 | MIT | Commercial OK | Keep copyright and license notice. |  |
| express-mongo-sanitize | 2.2.0 | dependencies | api | 2 prod uses, e.g. api\server\experimental.js:25 | MIT | Commercial OK | Keep copyright and license notice. |  |
| express-rate-limit | 8.5.1 | dependencies | api, p/api | 35 prod uses, e.g. api\server\middleware\limiters\emailChangeLimiter.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| express-session | 1.18.2 | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. api\server\socialLogins.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| express-static-gzip | 2.2.0 | dependencies | api | 1 prod uses, e.g. api\server\utils\staticCache.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| form-data | 4.0.6 | dependencies, peerDependencies | api, p/api | 9 prod uses, e.g. api\app\clients\tools\structured\OpenAIImageTools.js:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| framer-motion | 12.40.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 17 prod uses, e.g. client\src\components\Agents\AgentCard.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| github-slugger | NOT-IN-LOCK | dependencies | scripts/readme | 1 prod uses, e.g. scripts\readme\lib.mjs:2 | NOT-IN-LOCK | UNKNOWN | Resolve before commercial launch. | Not in package-lock.json. No local node_modules copy checked. UNKNOWN. |
| helmet | 8.3.0 | dependencies | p/api | 1 prod uses, e.g. packages\api\src\security\headers.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| https-proxy-agent | 7.0.6 | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. api\typedefs.js:1662 | MIT | Commercial OK | Keep copyright and license notice. |  |
| i18next | 24.2.2, 24.2.3 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 9 prod uses, e.g. client\src\components\Chat\Messages\Content\live.ts:28 | MIT | Commercial OK | Keep copyright and license notice. |  |
| i18next-browser-languagedetector | 8.2.0 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\client\src\locales\i18n.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| input-otp | 1.4.2 | dependencies, peerDependencies | client, p/client | 6 prod uses, e.g. client\src\components\Auth\TwoFactorScreen.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| jotai | 2.12.5 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 249 prod uses, e.g. client\src\components\Artifacts\Artifacts.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| jsonwebtoken | 9.0.2 | dependencies, peerDependencies | api, p/api, p/data-schemas | 29 prod uses, e.g. api\server\routes\actions.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| js-yaml | 4.3.2 | dependencies, devDependencies, peerDependencies | api, p/api, p/client, p/data-provider | 8 prod uses, e.g. .github\scripts\test-channel-release.mjs:6 | MIT | Commercial OK | Keep copyright and license notice. |  |
| keyv | 5.6.0 | dependencies, peerDependencies | api, p/api | 18 prod uses, e.g. api\cache\getLogStores.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| keyv-file | 5.2.0 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\cache\keyvFiles.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| lodash | 4.18.1 | dependencies, devDependencies, peerDependencies | api, client, p/api, p/data-schemas | 38 prod uses, e.g. api\server\utils\handleText.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| lucide | 0.528.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 28 prod uses, e.g. client\src\components\Agents\CopyLink.tsx:2 | ISC | Commercial OK | Keep copyright and license notice. |  |
| lucide-react | 0.528.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 391 prod uses, e.g. client\src\common\types.ts:15 | ISC | Commercial OK | Keep copyright and license notice. |  |
| match-sorter | 8.1.0 | dependencies, peerDependencies | client, p/client | 4 prod uses, e.g. client\src\components\SidePanel\Memories\MemoryPanel.tsx:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mdast-util-directive | 3.0.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/data-schemas | 3 prod uses, e.g. client\src\utils\richtext.ts:10 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mdast-util-from-markdown | 2.0.1 | dependencies, devDependencies, peerDependencies | client, p/channel-gateway, p/chat, p/data-schemas, scripts/readme | 7 prod uses, e.g. client\src\utils\artifacts.ts:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mdast-util-gfm | 3.0.0 | dependencies, devDependencies, peerDependencies | client, p/channel-gateway, p/chat, p/data-schemas, scripts/readme | 6 prod uses, e.g. client\src\utils\artifacts.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mdast-util-math | 3.0.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/data-schemas | 3 prod uses, e.g. client\src\utils\richtext.ts:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| memorystore | 1.6.7 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\cache\cacheFactory.ts:10 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-extension-directive | 3.0.1 | dependencies, devDependencies, peerDependencies | client, p/chat, p/data-schemas | 3 prod uses, e.g. client\src\utils\richtext.ts:9 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-extension-gfm | 3.0.0 | dependencies, devDependencies, peerDependencies | client, p/channel-gateway, p/chat, p/data-schemas, scripts/readme | 6 prod uses, e.g. client\src\utils\artifacts.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-extension-llm-math | 3.1.0 | dependencies | client, p/data-schemas | 1 prod uses, e.g. packages\data-schemas\src\utils\stripUIResourceMarkers.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-extension-math | 3.1.0 | dependencies, devDependencies, peerDependencies | client, p/chat | 2 prod uses, e.g. client\src\utils\richtext.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-util-character | 2.1.0 | dependencies | client | 1 prod uses, e.g. client\src\utils\latex.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-util-decode-string | 2.0.0 | dependencies | p/data-schemas | 1 prod uses, e.g. packages\data-schemas\src\utils\stripUIResourceMarkers.ts:7 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-util-symbol | 2.0.0 | dependencies | client | 1 prod uses, e.g. client\src\utils\latex.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| micromark-util-types | 2.0.0 | devDependencies | client | 2 prod uses, e.g. client\src\utils\latex.ts:10 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mime | 3.0.0 | dependencies | api | 2 prod uses, e.g. api\server\services\Files\Azure\crud.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| module-alias | 2.2.3 | dependencies | api | 27 prod uses, e.g. api\server\experimental.js:12 | MIT | Commercial OK | Keep copyright and license notice. |  |
| mongodb | 6.20.0 | dependencies, devDependencies, peerDependencies | api, p/api | 23 prod uses, e.g. packages\api\src\cache\keyvMongo.ts:3 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. | Driver. Apache-2.0. Server license is separate. |
| mongoose | 8.24.9 | dependencies, peerDependencies | api, p/api, p/data-schemas | 626 prod uses, e.g. api\db\connect.js:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| multer | 2.5.0 | dependencies | api | 5 prod uses, e.g. api\server\routes\files\speech\tts.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| nanoid | 3.3.18 | dependencies, devDependencies, peerDependencies | api, p/api, p/data-schemas | 19 prod uses, e.g. api\server\controllers\agents\callbacks.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| node-fetch | 2.7.0 | dependencies, peerDependencies | api, p/api | 7 prod uses, e.g. api\app\clients\tools\structured\FluxAPI.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport | 0.6.0 | dependencies | api | 11 prod uses, e.g. api\server\middleware\optionalJwtAuth.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-jwt | 4.0.1 | dependencies | api | 3 prod uses, e.g. api\strategies\jwtStrategy.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-local | 1.0.0 | dependencies | api | 1 prod uses, e.g. api\strategies\localStrategy.js:3 | legacy:MIT | Commercial OK | Keep copyright and license notice. | license field is legacy form (MIT). |
| rc-input-number | 7.4.2 | peerDependencies | p/client | 2 prod uses, e.g. packages\client\src\components\InputNumber.tsx:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| re2js | 2.9.1 | dependencies, peerDependencies | api, p/api, p/data-provider | 4 prod uses, e.g. packages\api\src\files\regexEngine.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react | 18.3.1 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 1583 prod uses, e.g. client\src\@types\react.d.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-dnd | 16.0.1 | dependencies, devDependencies, peerDependencies | client, p/chat | 10 prod uses, e.g. client\src\components\Conversations\Conversations.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-dnd-html5-backend | 16.0.1 | dependencies, devDependencies, peerDependencies | client, p/chat | 2 prod uses, e.g. client\src\hooks\Files\useDragHelpers.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-dom | 18.3.1 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 12 prod uses, e.g. client\src\components\Agents\VirtualizedAgentGrid.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-flip-toolkit | 7.1.0 | dependencies | client | 1 prod uses, e.g. client\src\components\Chat\Menus\Presets\PresetItems.tsx:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-hook-form | 7.50.0, 7.60.0 | dependencies, peerDependencies | client, p/client | 103 prod uses, e.g. client\src\components\Auth\LoginForm.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-i18next | 15.4.0 | dependencies, devDependencies, peerDependencies | client, p/chat, p/client | 26 prod uses, e.g. client\src\components\Auth\LegalConsent.tsx:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-markdown | 9.0.1 | dependencies | client | 12 prod uses, e.g. client\src\components\Chat\Messages\Content\MarkdownBlocks.bench.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-resizable-panels | 4.7.4 | dependencies, peerDependencies | client, p/client | 4 prod uses, e.g. client\src\components\Projects\ProjectWorkspace.tsx:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-router-dom | 7.18.2 | dependencies | client | 99 prod uses, e.g. client\src\components\Agents\AgentDetailContent.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-textarea-autosize | 8.5.3 | dependencies, peerDependencies | client, p/client | 4 prod uses, e.g. client\src\components\Endpoints\Settings\Assistants.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-transition-group | 4.4.5 | dependencies | client | 2 prod uses, e.g. client\src\components\SidePanel\Builder\AssistantConversationStarters.tsx:4 | BSD-3-Clause | Commercial OK | Keep copyright and license notice. |  |
| react-virtualized | 9.22.6 | dependencies | client | 9 prod uses, e.g. client\src\components\Chat\Input\CommandList.tsx:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-vtree | 3.0.0 | dependencies | client | 2 prod uses, e.g. client\src\components\Skills\lists\SkillListItem.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| recoil | 0.7.7 | dependencies | client | 178 prod uses, e.g. client\src\common\types.ts:16 | MIT | Commercial OK | Keep copyright and license notice. |  |
| rehype-highlight | 6.0.0 | dependencies | client | 1 prod uses, e.g. client\src\components\Chat\Messages\Content\rehype.ts:23 | MIT | Commercial OK | Keep copyright and license notice. |  |
| rehype-katex | 6.0.3 | dependencies | client | 1 prod uses, e.g. client\src\components\Chat\Messages\Content\rehype.ts:22 | MIT | Commercial OK | Keep copyright and license notice. |  |
| remark-directive | 3.0.0 | dependencies | client | 1 prod uses, e.g. client\src\components\Chat\Messages\Content\markdownConfig.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| remark-gfm | 4.0.0 | dependencies | client | 8 prod uses, e.g. client\src\components\Chat\Messages\Content\markdownConfig.ts:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| remark-math | 6.0.0 | dependencies | client | 7 prod uses, e.g. client\src\components\Chat\Messages\Content\markdownConfig.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| remark-supersub | 1.0.0 | dependencies | client | 9 prod uses, e.g. client\src\components\Chat\Messages\Content\markdownConfig.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| sanitize-html | 2.18.1 | dependencies, peerDependencies | api, p/api | 4 prod uses, e.g. packages\api\src\files\documents\html.ts:21 | MIT | Commercial OK | Keep copyright and license notice. |  |
| sse.js | 2.8.0 | dependencies | client, p/chat | 1 prod uses, e.g. packages\chat\src\core\transport\sse.ts:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| tailwind-merge | 3.7.0 | dependencies, peerDependencies | client, p/client | 3 prod uses, e.g. client\src\utils\cn.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| undici | 7.30.2 | dependencies, peerDependencies | api, p/api, p/channel-gateway | 17 prod uses, e.g. api\app\clients\tools\structured\TavilySearchResults.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| unified | 11.0.5 | devDependencies, peerDependencies | p/chat | 11 prod uses, e.g. client\src\components\Artifacts\Artifact.tsx:7 | MIT | Commercial OK | Keep copyright and license notice. |  |
| uuid | 11.1.1 | devDependencies, peerDependencies | p/chat | 37 prod uses, e.g. api\app\clients\tools\structured\FluxAPI.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| winston | 3.19.0 | dependencies, devDependencies, peerDependencies | api, p/api, p/data-provider, p/data-schemas | 10 prod uses, e.g. api\utils\logger.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| winston-daily-rotate-file | 5.0.0 | dependencies, peerDependencies | api, p/data-schemas | 2 prod uses, e.g. packages\data-schemas\src\config\meiliLogger.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| zod | 4.6.7 | dependencies, peerDependencies | api, client, p/api, p/channel-gateway, p/data-provider | 112 prod uses, e.g. api\server\controllers\agents\v1.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |

## 4. Optional packages (OFF in beta)

These are needed only by modules that are OFF in beta. They can stay in `package.json`. Nothing is removed.

| Package | Version | Module (OFF) | Declared in | Used by | Usage (prod) | License | Category | Conditions | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| @aws-sdk/client-cloudfront | 3.1042.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\storage\cloudfront\crud.ts:5 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @aws-sdk/client-s3 | 3.980.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\cdn\s3.ts:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @aws-sdk/cloudfront-signer | 3.1036.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. packages\api\src\cdn\cloudfront-cookies.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @aws-sdk/s3-request-presigner | 3.758.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\storage\s3\crud.ts:5 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @azure/identity | 4.14.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\cdn\azure.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @azure/search-documents | 12.0.0 | Cloud storage / Graph | dependencies | api | 1 prod uses, e.g. api\app\clients\tools\structured\AzureAISearch.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @azure/storage-blob | 12.30.0 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\cdn\azure.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @google/genai | 2.13.0 | Image generation | dependencies | api | 1 prod uses, e.g. api\app\clients\tools\structured\GeminiImageGen.js:4 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @hyperdx/otel-web | 0.18.0 | Observability / RUM | dependencies | client | 2 prod uses, e.g. client\src\lib\rum\browser.ts:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @hyperdx/otel-web-session-recorder | 2.0.0 | Observability / RUM | dependencies | client | 3 prod uses, e.g. client\src\lib\rum\browser.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @keyv/redis | 5.1.6 | Redis (OPS-03) | dependencies, peerDependencies | api, p/api | 5 prod uses, e.g. packages\api\src\cache\cacheFactory.ts:8 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @langchain/langgraph | 1.4.8 | Agents, MCP, code execution | devDependencies | p/api | 4 prod uses, e.g. api\server\controllers\agents\client.js:5456 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @langchain/langgraph-checkpoint | 1.1.3 | Agents, MCP, code execution | dependencies | p/api | 4 prod uses, e.g. packages\api\src\agents\checkpoints\saver.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @langchain/langgraph-checkpoint-mongodb | 1.4.0 | Agents, MCP, code execution | dependencies | p/api | 2 prod uses, e.g. packages\api\src\agents\checkpoints\saver.ts:19 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @mcp-ui/client | 5.7.0 | Agents, MCP, code execution | dependencies | client | 2 prod uses, e.g. client\src\components\MCPUIResource\Renderer.tsx:15 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @microsoft/microsoft-graph-client | 3.0.7 | Cloud storage / Graph | dependencies | api | 2 prod uses, e.g. api\server\services\GraphApiService.js:11 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @modelcontextprotocol/ext-apps | 1.7.5 | Agents, MCP, code execution | dependencies | client | 2 prod uses, e.g. client\src\hooks\MCP\useAppBridge.ts:6 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @modelcontextprotocol/sdk | 1.32.1 | Agents, MCP, code execution | dependencies, peerDependencies | api, p/api | 43 prod uses, e.g. client\src\hooks\MCP\useAppBridge.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @node-saml/passport-saml | 5.1.0 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\samlStrategy.js:6 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @opentelemetry/api | 1.9.1 | Observability / RUM | dependencies, peerDependencies | api, p/api | 9 prod uses, e.g. packages\api\src\agents\triggers\engine.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/exporter-trace-otlp-http | 0.218.0 | Observability / RUM | dependencies | client | 1 prod uses, e.g. client\src\lib\rum\browser.ts:3 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-express | 0.56.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:7 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-http | 0.222.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:4 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-ioredis | 0.55.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:6 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-mongodb | 0.60.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:8 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-mongoose | 0.67.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:9 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/instrumentation-undici | 0.18.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:5 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/resources | 2.10.0, 2.7.1 | Observability / RUM | dependencies, peerDependencies | api, client, p/api | 2 prod uses, e.g. client\src\lib\rum\exporter.ts:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/sdk-node | 0.221.0, 0.218.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. packages\api\src\telemetry\sdk.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/sdk-trace-base | 2.7.1 | Observability / RUM | dependencies | client | 1 prod uses, e.g. client\src\lib\rum\exporter.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/semantic-conventions | 1.41.1 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\sdk.ts:10 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @opentelemetry/winston-transport | 0.28.0 | Observability / RUM | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\telemetry\logs.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| @redis/client | 5.10.0 | Redis (OPS-03) | dependencies, peerDependencies | api, p/api | 4 prod uses, e.g. packages\api\src\app\readiness.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @simplewebauthn/browser | 13.3.0 | Passkeys | dependencies | client | 2 prod uses, e.g. client\src\hooks\Auth\usePasskey.ts:18 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @simplewebauthn/server | 13.3.3 | Passkeys | dependencies | p/api | 3 prod uses, e.g. packages\api\src\auth\passkey\handlers.ts:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @slack/socket-mode | 3.1.0 | Channels (Slack) | dependencies | p/channel-gateway | 1 prod uses, e.g. packages\channel-gateway\src\socket.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @slack/types | 3.2.0 | Channels (Slack) | dependencies | p/channel-gateway | 2 prod uses, e.g. packages\channel-gateway\src\review.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @slack/web-api | 8.2.0 | Channels (Slack) | dependencies | p/channel-gateway | 3 prod uses, e.g. packages\channel-gateway\src\slack.ts:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| @smithy/node-http-handler | 4.9.11 | Cloud storage / Graph | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\endpoints\bedrock\initialize.ts:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| cluster-key-slot | 1.1.2 | Redis (OPS-03) | dependencies | p/api | 2 prod uses, e.g. packages\api\src\cache\redisClients.ts:2 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |
| connect-redis | 8.1.0 | Redis (OPS-03) | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\cache\cacheFactory.ts:15 | MIT | Commercial OK | Keep copyright and license notice. |  |
| downloadjs | 1.4.7 | Export | dependencies | client | 1 prod uses, e.g. client\src\hooks\Conversations\useExportConversation.ts:27 | MIT | Commercial OK | Keep copyright and license notice. |  |
| export-from-json | 1.7.4 | Export | dependencies | client | 2 prod uses, e.g. client\src\hooks\Conversations\useExportConversation.ts:29 | MIT | Commercial OK | Keep copyright and license notice. |  |
| filenamify | 6.0.0 | Export | dependencies | client | 3 prod uses, e.g. client\src\components\Nav\ExportConversation\ExportModal.tsx:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| html-to-image | 1.11.11 | Export | dependencies | client | 1 prod uses, e.g. client\src\hooks\ScreenshotContext.tsx:45 | MIT | Commercial OK | Keep copyright and license notice. |  |
| ioredis | 5.3.2 | Redis (OPS-03) | dependencies, peerDependencies | api, p/api | 14 prod uses, e.g. api\server\experimental.js:14 | MIT | Commercial OK | Keep copyright and license notice. |  |
| meilisearch | 0.38.0 | Search (Meilisearch) | dependencies, peerDependencies | api, p/data-schemas | 7 prod uses, e.g. api\db\indexSync.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| openid-client | 6.5.0 | SSO and social login | dependencies | api | 13 prod uses, e.g. api\server\routes\admin\auth.js:4 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-apple | 2.0.2 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\appleStrategy.js:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-discord | 0.1.4 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\discordStrategy.js:1 | ISC | Commercial OK | Keep copyright and license notice. |  |
| passport-facebook | 3.0.0 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\facebookStrategy.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-github2 | 0.1.12 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\githubStrategy.js:1 | legacy:MIT | Commercial OK | Keep copyright and license notice. | license field is legacy form (MIT). |
| passport-google-oauth20 | 2.0.0 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\googleStrategy.js:1 | MIT | Commercial OK | Keep copyright and license notice. |  |
| passport-ldapauth | 3.0.1 | SSO and social login | dependencies | api | 1 prod uses, e.g. api\strategies\ldapStrategy.js:2 | MIT | Commercial OK | Keep copyright and license notice. |  |
| qrcode.react | 4.2.0 | Shared links | dependencies | client | 3 prod uses, e.g. client\src\components\Conversations\ConvoOptions\ShareButton.tsx:3 | ISC | Commercial OK | Keep copyright and license notice. |  |
| rate-limit-redis | 4.2.0 | Redis (OPS-03) | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\cache\cacheFactory.ts:11 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-gtm-module | 2.0.11 | Analytics | dependencies | client | 1 prod uses, e.g. client\src\hooks\Config\useAnalytics.ts:3 | MIT | Commercial OK | Keep copyright and license notice. |  |
| react-speech-recognition | 3.10.0 | Speech (STT/TTS) | dependencies | client | 1 prod uses, e.g. client\src\hooks\Input\useSpeechToTextBrowser.ts:5 | MIT | Commercial OK | Keep copyright and license notice. |  |
| swagger-ui-dist | 5.32.15 | API docs route | dependencies | api | 2 prod uses, e.g. api\server\routes\openapi.js:1 | Apache-2.0 | Commercial OK | Keep copyright and license notice. Keep NOTICE if shipped upstream; mark changed files. |  |

## 5. Dev-only packages

Test, lint, build, or docs tooling. Not in the production image. `mongodb-memory-server` is listed in `api` dependencies, but it is used by CI prewarm and tests.

| Package | Version | Declared in | License | Category | Notes |
| --- | --- | --- | --- | --- | --- |
| @antithesishq/bombadil | 0.6.1 | devDependencies | MIT | Commercial OK |  |
| @axe-core/playwright | 4.10.1 | devDependencies | MPL-2.0 | MPL-2.0 file-level | MPL-2.0. Test tool. |
| @babel/core | 7.29.7 | devDependencies | MIT | Commercial OK |  |
| @babel/plugin-transform-runtime | 7.23.9 | devDependencies | MIT | Commercial OK |  |
| @babel/preset-env | 7.29.5 | devDependencies | MIT | Commercial OK |  |
| @babel/preset-react | 7.23.3, 7.28.5 | devDependencies | MIT | Commercial OK |  |
| @babel/preset-typescript | 7.28.5 | devDependencies | MIT | Commercial OK |  |
| @eslint/compat | 1.2.6 | devDependencies | Apache-2.0 | Commercial OK |  |
| @eslint/eslintrc | 3.3.4 | devDependencies | MIT | Commercial OK |  |
| @eslint/js | 9.39.1 | devDependencies | MIT | Commercial OK |  |
| @happy-dom/jest-environment | 21.0.4 | devDependencies | MIT | Commercial OK |  |
| @playwright/test | 1.62.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| @rollup/plugin-replace | 5.0.5 | devDependencies | MIT | Commercial OK |  |
| @shadcn/lint | 0.1.0 | devDependencies | MIT | Commercial OK |  |
| @stryker-mutator/api | 10.1.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| @stryker-mutator/core | 10.1.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| @stryker-mutator/instrumenter | 10.1.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| @stryker-mutator/jest-runner | 10.1.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| @tailwindcss/postcss | 4.3.3 | devDependencies | MIT | Commercial OK |  |
| @testing-library/dom | 9.3.4 | devDependencies | MIT | Commercial OK |  |
| @testing-library/jest-dom | 5.17.0, 6.9.1 | devDependencies | MIT | Commercial OK |  |
| @testing-library/react | 14.3.1, 16.3.0 | devDependencies | MIT | Commercial OK |  |
| @testing-library/user-event | 14.5.2 | devDependencies | MIT | Commercial OK |  |
| @tsdown/css | 0.22.2 | devDependencies | MIT | Commercial OK |  |
| @types/bun | 1.2.15 | devDependencies | MIT | Commercial OK |  |
| @types/express | 5.0.0 | devDependencies | MIT | Commercial OK |  |
| @types/express-session | 1.18.2 | devDependencies | MIT | Commercial OK |  |
| @types/hast | 3.0.4 | devDependencies, peerDependencies | MIT | Commercial OK |  |
| @types/jest | 29.5.14, 29.5.12 | devDependencies | MIT | Commercial OK |  |
| @types/js-cookie | 3.0.6 | devDependencies | MIT | Commercial OK |  |
| @types/jsdom | 21.1.7 | devDependencies | MIT | Commercial OK |  |
| @types/jsonwebtoken | 9.0.9 | devDependencies | MIT | Commercial OK |  |
| @types/js-yaml | 4.0.9 | devDependencies | MIT | Commercial OK |  |
| @types/lodash | 4.17.16 | devDependencies | MIT | Commercial OK |  |
| @types/mdast | 4.0.4 | devDependencies | MIT | Commercial OK |  |
| @types/multer | 1.4.13 | devDependencies | MIT | Commercial OK |  |
| @types/node | 24.12.4 | devDependencies | MIT | Commercial OK |  |
| @types/node-fetch | 2.6.13 | devDependencies | MIT | Commercial OK |  |
| @types/pg | 8.23.1 | devDependencies | MIT | Commercial OK |  |
| @types/react | 18.2.53 | devDependencies | MIT | Commercial OK |  |
| @types/react-dom | 18.2.18 | devDependencies | MIT | Commercial OK |  |
| @types/react-virtualized | 9.22.0 | devDependencies | MIT | Commercial OK |  |
| @types/sanitize-html | 2.16.1 | devDependencies | MIT | Commercial OK |  |
| @types/supertest | 7.2.0 | devDependencies | MIT | Commercial OK |  |
| @types/yauzl | 2.10.3 | devDependencies | MIT | Commercial OK |  |
| @vitejs/plugin-react | 6.0.2 | devDependencies | MIT | Commercial OK |  |
| ajv | 8.18.0 | devDependencies | MIT | Commercial OK |  |
| ajv-formats | 3.0.1 | devDependencies | MIT | Commercial OK |  |
| aws-sdk-client-mock | 4.1.0 | devDependencies | MIT | Commercial OK |  |
| babel-jest | 30.2.0 | devDependencies | MIT | Commercial OK |  |
| babel-plugin-replace-ts-export-assignment | 0.0.2 | devDependencies | ISC | Commercial OK |  |
| babel-plugin-root-import | 6.6.0 | devDependencies | MIT | Commercial OK |  |
| babel-plugin-transform-import-meta | 2.3.2 | devDependencies | BSD | Commercial OK (BSD, clause not recorded) | BSD (clause not recorded in package.json). Confirm. |
| babel-plugin-transform-vite-meta-env | 1.0.3 | devDependencies | MIT | Commercial OK |  |
| brace-expansion | 2.1.7 | devDependencies | MIT | Commercial OK |  |
| caniuse-lite | 1.0.30001810 | devDependencies | CC-BY-4.0 | Confirm (not in standard list) | CC-BY-4.0 browser data. Attribution. Build-time only. |
| cross-env | 7.0.3 | dependencies, devDependencies | MIT | Commercial OK |  |
| elliptic | 6.6.1 | devDependencies | MIT | Commercial OK |  |
| eslint | 9.39.1 | devDependencies | MIT | Commercial OK |  |
| eslint-config-prettier | 10.0.1 | devDependencies | MIT | Commercial OK |  |
| eslint-import-resolver-typescript | 3.7.0 | devDependencies | ISC | Commercial OK |  |
| eslint-plugin-i18next | 6.1.1 | devDependencies | ISC | Commercial OK |  |
| eslint-plugin-import | 2.31.0 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-jest | 29.1.0 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-jsx-a11y | 6.10.2 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-prettier | 5.2.3 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-react | 7.37.4 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-react-hooks | 5.1.0 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-simple-import-sort | 12.1.1 | devDependencies | MIT | Commercial OK |  |
| eslint-plugin-sonarjs | 4.2.2 | devDependencies | LGPL-3.0-only | Lawyer review (LGPL) | LGPL-3.0-only lint tool. Not shipped. |
| globals | 15.14.0 | devDependencies | MIT | Commercial OK |  |
| husky | 9.1.7 | devDependencies | MIT | Commercial OK |  |
| identity-obj-proxy | 3.0.0 | devDependencies | MIT | Commercial OK |  |
| jest | 30.2.0 | devDependencies | MIT | Commercial OK |  |
| jest-canvas-mock | 2.5.2 | devDependencies | MIT | Commercial OK |  |
| jest-environment-jsdom | 30.2.0 | devDependencies | MIT | Commercial OK |  |
| jest-file-loader | 1.0.3 | devDependencies | MIT | Commercial OK |  |
| jest-junit | 17.0.0 | devDependencies | Apache-2.0 | Commercial OK |  |
| lighthouse | 13.4.1 | devDependencies | Apache-2.0 | Commercial OK |  |
| lightningcss | 1.33.0 | devDependencies | MPL-2.0 | MPL-2.0 file-level | MPL-2.0. Build-time CSS tool. |
| lint-staged | 15.4.3 | devDependencies | MIT | Commercial OK |  |
| mongodb-memory-server | 11.3.0 | devDependencies | MIT | Commercial OK | Downloads a MongoDB server binary (server is SSPL). Used by CI prewarm (.github/actions/mongodb-binary/prewarm.mjs:70) and tests. Declared in api dependencies. Binary license not read locally. |
| nodemon | 3.1.14 | devDependencies | MIT | Commercial OK |  |
| openapi-types | 12.1.3 | devDependencies | MIT | Commercial OK |  |
| postcss | 8.5.23 | devDependencies | MIT | Commercial OK |  |
| prettier | 3.6.2 | devDependencies | MIT | Commercial OK |  |
| prettier-plugin-tailwindcss | 0.6.11 | devDependencies | MIT | Commercial OK |  |
| regenerator-runtime | 0.14.1 | dependencies | MIT | Commercial OK |  |
| rimraf | 6.1.4 | devDependencies | BlueOak-1.0.0 | Confirm (not in standard list) | BlueOak-1.0.0. Build tool. Not in standard list: confirm. |
| rollup | 4.59.0 | devDependencies | MIT | Commercial OK |  |
| supertest | 7.1.0 | devDependencies | MIT | Commercial OK |  |
| tailwindcss | 4.3.3 | devDependencies, peerDependencies | MIT | Commercial OK |  |
| tailwindcss-animate | 1.0.7 | dependencies, devDependencies, peerDependencies | MIT | Commercial OK |  |
| tsdown | 0.22.2 | devDependencies | MIT | Commercial OK |  |
| ts-node | 10.9.2 | devDependencies | MIT | Commercial OK |  |
| turbo | 2.10.5 | devDependencies | MIT | Commercial OK |  |
| typescript | 5.9.3 | devDependencies | Apache-2.0 | Commercial OK |  |
| typescript-eslint | 8.60.1 | devDependencies | MIT | Commercial OK |  |
| vite | 8.3.5 | devDependencies | MIT | Commercial OK |  |
| vite-plugin-compression2 | 2.5.3 | devDependencies | MIT | Commercial OK |  |
| vite-plugin-node-polyfills | 0.28.0 | devDependencies | MIT | Commercial OK |  |
| vite-plugin-pwa | 1.3.0 | devDependencies | MIT | Commercial OK |  |

## 6. Unused candidates

No third-party package in a non-dev section has zero production usage. Dynamic use (config, scripts, or string-based loading) was not searched for, so this result is UNVERIFIED for dynamic use. Nothing is deleted.

## 7. Lawyer review list

| Item | Reason | Obligation to decide |
| --- | --- | --- |
| `heic-to` (client runtime) | LGPL-3.0 in client bundle | Lawyer: whether LGPL terms require anything for the shipped bundle |
| `sharp` (api, image processing) | Apache-2.0 package bundles libvips (LGPL per npm metadata). Libvips LICENSE not read | Lawyer, after UNVERIFIED check in section 8 |
| `mongodb-memory-server` (api dependency) | Downloads MongoDB server binary (SSPL). Used only in CI prewarm and tests | Lawyer: confirm the binary never ships in production |
| `eslint-plugin-sonarjs` (root, dev) | LGPL-3.0-only | Lawyer only if the package is ever shipped. Currently dev only |
| `github-slugger` (scripts/readme) | UNKNOWN license, not in lockfile | Resolve before any commercial use of the readme script |
| `caniuse-lite` (dev/build) | CC-BY-4.0 browser data | Attribution rule. Confirm it is not shipped |
| `nodemailer`, `rimraf`, `babel-plugin-transform-import-meta` | MIT-0, BlueOak-1.0.0, BSD (clause not recorded) | Confirm category against the approved list |
| `dompurify`, `jszip` | Dual licenses (OR) | Owner picks option. Lawyer only if the owner picks the copyleft option |

## 8. Unknown and unverified items

- **`github-slugger`:** not in `package-lock.json`, no node_modules copy checked. To verify: owner approves install in a clean clone, then the CSV run in section 10.
- **`sharp` libvips:** `node_modules/sharp/LICENSE` and `package.json` read. `@img/sharp-libvips-*` LICENSE files not located. To verify: read the platform package LICENSE for the shipped build.
- **`mongodb-memory-server` binary:** README search for SSPL found nothing. The downloaded MongoDB binary license is not read locally.
- **Bundled notices:** `pdfjs-dist` LICENSE, `monaco-editor` ThirdPartyNotices.txt, `mermaid` LICENSE, and `@codesandbox/sandpack-react` notices exist or were not checked. Contents of ThirdPartyNotices.txt were not reviewed.
- **Transitive packages:** not inventoried. Needs approved `license-checker` run.
- **Installed vs locked:** license was read from `node_modules`, which may differ from the lock. Versions come from `package-lock.json`. Mismatch not checked.
- **Usage scan limits:** regex-based import/require search. Dynamic `import()` with variables, config-only references, and scripts are not covered.
- **Root `version` field:** `v0.8.9` in root and `api`/`client` manifests. Not a license issue, recorded as read.

## 9. Decisions for owner

- Project license: `MIT` (LICENSE) or `ISC` (package.json). Which one is authoritative?
- `packages/client` and `packages/chat` license fields: set them or leave blank?
- Dual licenses: `dompurify` (MPL-2.0 or Apache-2.0), `jszip` (MIT or GPL-3.0-or-later). Which option?
- Model provider SDKs for beta: `openai`, `@anthropic-ai/vertex-sdk`, `@aws-sdk/client-bedrock-runtime`, `@aws-sdk/credential-providers`, `google-auth-library`. Which providers are in beta?
- Beta features that set NECESSARY vs OPTIONAL: Mermaid, Monaco and Sandpack artifacts, document parsing (`pdfjs-dist`, `mammoth`, `xlsx`), image upload (`sharp`, `heic-to`), email (`nodemailer`), Turnstile, `prom-client`, avatar tools.
- Approve the clean-clone install in section 10 (step 1).
- Send the lawyer list (section 7) to a qualified lawyer.

### DECIDE rows (need owner or admin-only-features check)

| Package | Version | Declared in | Used by | Usage (prod) | License | Category | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- |
| @anthropic-ai/vertex-sdk | 0.16.0 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\endpoints\anthropic\vertex.ts:4 | MIT | Commercial OK |  |
| @aws-sdk/client-bedrock-runtime | 3.1095.0 | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\endpoints\bedrock\initialize.ts:3 | Apache-2.0 | Commercial OK |  |
| @aws-sdk/credential-providers | 3.1045.0 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\endpoints\bedrock\initialize.ts:2 | Apache-2.0 | Commercial OK |  |
| @codesandbox/sandpack-react | 2.19.10 | dependencies | client | 6 prod uses, e.g. client\src\components\Artifacts\ArtifactPreview.tsx:2 | Apache-2.0 | Commercial OK | Apache-2.0. Bundled notices not checked. |
| @dicebear/collection | 9.4.3 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\client\src\hooks\useAvatar.ts:3 | MIT | Commercial OK |  |
| @dicebear/core | 9.4.3 | dependencies, peerDependencies | client, p/client | 1 prod uses, e.g. packages\client\src\hooks\useAvatar.ts:2 | MIT | Commercial OK |  |
| @librechat/agents | 4.2.12 | dependencies, peerDependencies | api, p/api | 328 prod uses, e.g. api\app\clients\prompts\formatMessages.js:3 | MIT | Commercial OK | MIT (npm). Used in chat path (api/app/clients/prompts/formatMessages.js:3). |
| @marsidev/react-turnstile | 1.1.0 | dependencies | client | 2 prod uses, e.g. client\src\components\Auth\LoginForm.tsx:3 | MIT | Commercial OK |  |
| @monaco-editor/react | 4.7.0 | dependencies | client | 2 prod uses, e.g. client\src\components\Artifacts\ArtifactCodeEditor.tsx:3 | MIT | Commercial OK |  |
| @tanstack/react-query-devtools | 4.36.1 | devDependencies | client | 1 prod uses, e.g. client\src\components\QueryDevtoolsGate.tsx:14 | MIT | Commercial OK |  |
| ai-tokenizer | 1.0.6 | dependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\utils\tokenizer.ts:2 | MIT | Commercial OK |  |
| eventsource | 3.0.2 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. api\config\index.js:1 | MIT | Commercial OK |  |
| file-type | 21.3.2 | dependencies | api | 2 prod uses, e.g. api\server\utils\files.js:7 | MIT | Commercial OK |  |
| firebase | 11.0.2 | dependencies, peerDependencies | api, p/api | 5 prod uses, e.g. api\server\services\Files\Firebase\crud.js:18 | Apache-2.0 | Commercial OK |  |
| get-stream | 6.0.1 | dependencies, devDependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\files\encode\utils.ts:1 | MIT | Commercial OK |  |
| google-auth-library | 9.15.1 | peerDependencies | p/api | 1 prod uses, e.g. packages\api\src\endpoints\anthropic\vertex.ts:2 | Apache-2.0 | Commercial OK |  |
| handlebars | 4.7.10 | dependencies | api | 1 prod uses, e.g. api\server\utils\sendEmail.js:5 | MIT | Commercial OK |  |
| heic-to | 1.1.14 | dependencies | client | 2 prod uses, e.g. client\src\utils\heicConverter.ts:4 | LGPL-3.0 | Lawyer review (LGPL) | LGPL-3.0 in client runtime (HEIC conversion). Lawyer review. |
| js-cookie | 3.0.7 | dependencies | client | 3 prod uses, e.g. client\src\components\Nav\Settings\controls.tsx:2 | MIT | Commercial OK |  |
| jsdom | 26.1.0 | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. packages\api\src\mcp\icons.ts:8 | MIT | Commercial OK |  |
| jszip | 3.10.1 | dependencies, devDependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\skills\import.ts:2 | (MIT OR GPL-3.0-or-later) | Dual (OR) | Dual MIT OR GPL-3.0-or-later. Choose MIT (owner decision). |
| jwks-rsa | 3.2.0 | dependencies, peerDependencies | api, p/api | 2 prod uses, e.g. api\strategies\openIdJwtStrategy.js:2 | MIT | Commercial OK |  |
| klona | 2.0.6 | dependencies, peerDependencies | api, p/data-schemas | 2 prod uses, e.g. api\server\services\AssistantService.js:1 | MIT | Commercial OK |  |
| mammoth | 1.11.0 | dependencies, devDependencies, peerDependencies | api, p/api | 2 prod uses, e.g. packages\api\src\files\documents\crud.ts:110 | BSD-2-Clause | Commercial OK | BSD-2-Clause. |
| mathjs | 15.2.0 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\utils\math.ts:1 | Apache-2.0 | Commercial OK |  |
| mermaid | 11.17.2 | dependencies | client | 4 prod uses, e.g. client\src\hooks\Mermaid\useMermaid.ts:5 | MIT | Commercial OK | MIT. LICENSE present locally. |
| monaco-editor | 0.56.0 | dependencies | client | 3 prod uses, e.g. client\src\components\Artifacts\ArtifactCodeEditor.tsx:12 | MIT | Commercial OK | MIT. ThirdPartyNotices.txt present locally; contents not reviewed. |
| morphicons | 1.4.1 | dependencies, devDependencies, peerDependencies | client, p/client | 2 prod uses, e.g. packages\client\src\components\MorphIcon.ts:1 | MIT | Commercial OK |  |
| nodemailer | 10.2.1 | dependencies | api | 1 prod uses, e.g. api\server\utils\sendEmail.js:4 | MIT-0 | Confirm (not in standard list) | MIT-0 (no attribution clause). Not in standard list: confirm. |
| openai | 6.49.0 | dependencies | api | 41 prod uses, e.g. api\app\clients\tools\structured\OpenAIImageTools.js:3 | Apache-2.0 | Commercial OK | Apache-2.0. Also used as OpenAI provider SDK. |
| pdfjs-dist | 5.5.207 | dependencies, devDependencies, peerDependencies | api, p/api | 2 prod uses, e.g. packages\api\src\files\documents\crud.ts:5 | Apache-2.0 | Commercial OK | LICENSE present locally. Bundled font and third-party notices not checked. |
| pg | 8.23.1 | dependencies | p/data-schemas | 2 prod uses, e.g. packages\data-schemas\src\postgres\pool.ts:1 | MIT | Commercial OK |  |
| prom-client | 15.1.3 | dependencies, peerDependencies | api, p/api, p/channel-gateway | 2 prod uses, e.g. packages\api\src\app\metrics.ts:3 | Apache-2.0 | Commercial OK |  |
| protobufjs | 7.6.5 | dependencies | p/api | 1 prod uses, e.g. packages\api\src\rum\replay.ts:2 | BSD-3-Clause | Commercial OK |  |
| proxy-from-env | 2.1.0 | dependencies | p/api | 1 prod uses, e.g. packages\api\src\web\agent.ts:1 | MIT | Commercial OK |  |
| react-avatar-editor | 13.0.2 | dependencies | client | 1 prod uses, e.g. client\src\components\Nav\SettingsTabs\Account\Avatar.tsx:4 | MIT | Commercial OK |  |
| sharp | 0.35.5 | dependencies, peerDependencies | api, p/api | 13 prod uses, e.g. api\app\clients\tools\structured\GeminiImageGen.js:2 | Apache-2.0 | Commercial OK | Apache-2.0 package. Bundles libvips (LGPL per npm metadata). @img/sharp-libvips LICENSE not read locally. UNVERIFIED. |
| swr | 2.3.8 | dependencies | client | 1 prod uses, e.g. client\src\hooks\Mermaid\useMermaid.ts:2 | MIT | Commercial OK | MIT. Used by Mermaid hook only. |
| ts-md5 | 1.3.1 | dependencies | client | 1 prod uses, e.g. client\src\hooks\Mermaid\useMermaid.ts:3 | MIT | Commercial OK | MIT. Used by Mermaid hook only. |
| ua-parser-js | 1.0.37 | dependencies | api | 2 prod uses, e.g. api\server\middleware\checkBan.js:2 | MIT | Commercial OK |  |
| web-vitals | 3.5.2 | dependencies | client | 2 prod uses, e.g. client\src\lib\rum\diagnostics.ts:1 | Apache-2.0 | Commercial OK |  |
| ws | 8.21.0 | dependencies | p/api | 6 prod uses, e.g. packages\api\src\agents\remoteSdk\recovery\client.ts:2 | MIT | Commercial OK | MIT. |
| xlsx | 0.20.3 | dependencies, devDependencies | api, p/api | 6 prod uses, e.g. packages\api\src\files\documents\html.ts:654 | Apache-2.0 | Commercial OK |  |
| yauzl | 3.4.0 | dependencies, devDependencies, peerDependencies | api, p/api | 3 prod uses, e.g. packages\api\src\files\documents\crud.ts:2 | MIT | Commercial OK |  |
| zod-openapi | 6.0.2 | devDependencies | p/api | 2 prod uses, e.g. packages\api\src\openapi\adapter.ts:2 | MIT | Commercial OK |  |
| zod-to-json-schema | 3.25.2 | dependencies, peerDependencies | api, p/api | 1 prod uses, e.g. packages\api\src\tools\schema.ts:2 | ISC | Commercial OK |  |

## 10. Verification plan (not run)

1. Owner approves `npm ci` in a clean clone or a separate folder, not the working tree.
2. Run `npx license-checker --production --csv > docs/split/npm-license-raw.csv` in that clone.
3. Compare the CSV with this file. Update UNKNOWN rows with the verified licenses.
4. Re-run the commercial category check on the new rows.
5. Send the final list to a lawyer for the lawyer review list.

## 11. Evidence index

- `LICENSE` lines 1-8 (MIT, copyright line).
- `vendor/code/LICENSE` lines 1-5 (Apache-2.0). `vendor/code` NOTICE search: none.
- 11 top-level `package.json` files: name, version, license field (line numbers in section 2), and dependency sections for every declaration (CSV `File` and `Line` columns).
- `package-lock.json`: read by parsing only. Not modified. Resolved versions taken from `packages` entries.
- `node_modules/<name>/package.json` for 333 names: `license` field read.
- Production source scan (api, packages/*/src, client/src, excluding `__tests__`, `*.spec.*`, `*.test.*`, `e2e`, `test`, `dist`, `build`, `node_modules`): import and require usage per package (`%TEMP%\npm-usage.txt`, not in repo).
- `.github/actions/mongodb-binary/prewarm.mjs:70`: CI usage of `mongodb-memory-server`.
- `node_modules/sharp/LICENSE`, `node_modules/sharp/package.json` (libvips reference at line 157), `node_modules/pdfjs-dist/LICENSE`, `node_modules/monaco-editor/LICENSE` and `ThirdPartyNotices.txt`, `node_modules/mermaid/LICENSE`.
- `docs/split/features.md` (Beta column, from earlier pass). `docs/split/admin-only-features.md` was not read in this pass.

## 12. Disclaimer

Engineering inventory. Not legal advice. Commercial use decisions require review by a qualified lawyer.
