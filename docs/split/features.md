# Feature Inventory

Branch: `split/backend-standalone`. Read-only inventory of this repo. No code, config, or `.env` file was changed. `f:\Developer\Temp\admin-panel` was not read: admin panel features are marked UNVERIFIED.

Coverage: this pass verified the route mounts, the settings registry, the `configSchema`, the export and import UI, the edit-message UI, the keyboard shortcuts, the Docker build stages, and the top-level folder listings. Items not verified are marked UNVERIFIED and listed in Open items. The inventory is not exhaustive for `client/` components, `api/server/services`, or `packages/api` internals. Those areas need a follow-up pass.

## Summary for planning

Ye 200 features ka classification hai. Beta ON 14, OFF 31 aur DECIDE 155 hain. Module candidates 60 hain, aur inmein se koi bhi beta mein ON nahi hai. Admin-controlled features 31 hain (Group A 20 aur Admin 11). Company/team relevance 39 features ka hai. Minor features 76 hain. High server cost 16 features ka hai, aur 7 features backend ko break kar sakte hain. Baaki Separation "Hard" 58 rows mein hai. Server cost aur separation code reading se estimate kiye gaye hain, measured nahi.

- **Module candidates (60):** CHAT-34, CHAT-36, FILE-11 to FILE-25, SRCH-01 to SRCH-04, AGT-01 to AGT-11, AGT-13, MEM-03, AUTH-04 to AUTH-08, ADM-10, ADM-11, UI-17, INT-01 to INT-07, INT-09, INT-10, OPS-03, OPS-11 to OPS-18. Group B (29) OFF hai. Baaki 31 ka beta status DECIDE hai, sirf OPS-03 (Redis) owner ke hisaab se OFF hai.
- **Beta must-have (22, proposed):** CHAT-01, CHAT-02, CHAT-03, CHAT-04, CHAT-16, AUTH-01, MEM-01, BIL-04, UI-01, UI-02, OPS-01, OPS-09, ADM-01 to ADM-09, ADM-15. Owner decisions wali items ke alawa sab proposal hain, owner ko confirm karna hai.
- **Company/team relevance (39):** CHAT-34, CHAT-36, CHAT-44, MOD-01, MOD-02, MOD-03, MOD-10, SRCH-04, AGT-12, AGT-15, AUTH-02, AUTH-03, AUTH-06, AUTH-07, AUTH-08, AUTH-17, ADM-01 to ADM-09, ADM-12 to ADM-16, BIL-01 to BIL-06, INT-01 to INT-03.
- **High server cost (16):**
  - LLM streaming aur tool loop: CHAT-01, AGT-01, AGT-10.
  - Large file ya media processing: FILE-05 (OCR), FILE-10 (images), FILE-11 (image generation), FILE-12 (STT), FILE-19 (TTS).
  - Search, index ya vector storage: SRCH-01, SRCH-03, SRCH-04, MEM-03.
  - Long-running ya always-on runtime: AGT-05 (MCP sandbox), AGT-08 (code execution), AGT-13 (scheduled runs), INT-03 (channel gateway).
- **Breaks backend (7):** CHAT-01 (core chat loop), MOD-01 and MOD-02 (endpoint aur model routing), AGT-01 (agent runtime), AUTH-01 (login), ADM-02 (admin config overrides), BIL-05 (quota caps). Ye shared config, auth ya routing ko change karte hain, isliye alag karne se pehle full backend test zaroori hai.
- **Minor features (76):** CHAT-02, CHAT-05 to CHAT-16 (CHAT-17 Normal hai), CHAT-18 to CHAT-25, CHAT-28, CHAT-31 to CHAT-33, CHAT-38, MOD-09, MOD-11, FILE-06, FILE-08, FILE-09, FILE-13 to FILE-18, FILE-20 to FILE-25, AGT-15, AUTH-03, AUTH-10, AUTH-16, ADM-01, ADM-04, UI-01, UI-03 to UI-16, UI-19, INT-04, OPS-01, OPS-04, OPS-07, OPS-08, OPS-17, DEV-05, DEV-06, DEV-08, DEV-09, DEV-10.
- **Third-party dependencies:** LLM providers (OpenAI, Anthropic, Google, Azure OpenAI, AWS Bedrock, custom endpoints), Meilisearch, Tavily, rag_api aur pgvector, Azure AI Search, S3 ya Azure Blob, AWS CloudFront, OCR provider, STT aur TTS providers, OpenAI Images API, OpenAI Assistants API, MCP servers aur sandbox host, code execution service, OAuth providers, Google/GitHub/Discord/Facebook/Apple login, OpenID, LDAP, SAML IdP, email provider, Cloudflare Turnstile, Slack, GitHub API, Langfuse, OpenTelemetry collector, Redis, MongoDB, Docker registry, Kubernetes, payment provider, analytics provider.

## How to read this file

Paths are relative to the repo root. Line numbers refer to the files at the time of reading.

**New classification columns**
- **Complexity:** Size ka mirror (Minor = Low, Normal = Medium, Complex = High).
- **Separation:** Easy (alag module ban sakta hai), Hard (shared wiring ya data ko touch karta hai), Breaks backend (shared core ko change karne se poora backend affect ho sakta hai).
- **Module:** Y = module candidate (planned boundary). N = core ya UI setting.
- **Beta must:** Y = beta ke liye zaroori (proposal, owner confirm karega). N = optional.
- **Company / team:** Y = enterprise ya team/admin use (groups, roles, shared items, SSO, billing, admin controls).
- **Server cost:** Low, Medium ya High (estimate, code path se). n/a = dev tooling.
- **3rd party:** external service ya provider ka naam. `-` = koi external dependency nahi.

**Size**
- Minor: one setting, toggle, or small UI element.
- Normal: self-contained feature with one route or UI area.
- Complex: several routes, services, or external dependencies.

**Group** (owner decisions)
- Core: stays in the main app for beta. Only applies when the owner has decided it. Items not in the owner's decisions are set to Core with an open item.
- A: removed from user UI, enforced on backend, controlled from admin panel.
- B: hidden from user UI, isolated as a module, OFF in beta.
- Admin: admin-only functionality, not in the user UI.
- Developer: tooling for the team, not part of the product runtime.

**Beta**
- ON: owner decided ON, or the owner's brief lists it as ON.
- OFF: owner decided OFF, or the feature is in a B module.
- DECIDE: owner has not decided. Needs an answer (see Owner decisions needed).

## Summary counts

Counted by a read-only command over the table rows in this file.

- **Total features:** 200 (table rows across 13 areas).
- **By size:** Minor 76, Normal 72, Complex 52.
- **By group:** Core 130, A 20, B 29, Admin 11, Developer 10.
- **By beta status:** ON 14, OFF 31, DECIDE 155.
- **Check:** size, group, and beta counts each sum to 200.
- **Not machine-checked:** ID uniqueness. IDs are assigned by area prefix and sequence, and were not verified by a script.
- **UNVERIFIED items:** see Open items (O-01 to O-15).

## Feature table, grouped by area

### Chat core

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| CHAT-01 | Send message and stream response | Complex | Core | DECIDE | Frontend send path not located in this pass | High | Breaks backend | N | Y | N | High | LLM providers | UNVERIFIED | `api/server/index.js:492` (messages), `api/server/routes/agents/index.js:309-318` (SSE headers) | - | `api/server/index.js:492` |
| CHAT-02 | Stop generation | Minor | Core | DECIDE | Open item O-01 | Low | Easy | N | Y | N | Low | - | UNVERIFIED | UNVERIFIED | - | none |
| CHAT-03 | Edit user message and resubmit | Normal | Core | DECIDE | Edit only on user turns or turns with a rerun parent | Medium | Easy | N | Y | N | Low | - | `client/src/components/Chat/Messages/Content/EditMessage.tsx:14-111` | `api/server/index.js:492` | - | `client/src/components/Chat/Messages/Content/EditMessage.tsx:76-103` |
| CHAT-04 | Regenerate response (rerun) | Normal | Core | DECIDE | Rerun is a regenerate with `isRegenerate: true` | Medium | Easy | N | Y | N | Low | - | `client/src/components/Chat/Messages/Content/EditMessage.tsx:112-143` | `api/server/index.js:492` | - | `client/src/components/Chat/Messages/Content/EditMessage.tsx:112-143` |
| CHAT-05 | Markdown rendering of user messages (toggle) | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:393-402` | - | - | `client/src/components/Nav/Settings/registry.tsx:393-402` |
| CHAT-06 | LaTeX parsing (toggle) | Minor | Core | DECIDE | KaTeX render code not located (O-02) | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:417-427` | - | - | `client/src/components/Nav/Settings/registry.tsx:417-427` |
| CHAT-07 | Mermaid diagram rendering | Minor | Core | DECIDE | Open item O-02 | Low | Easy | N | N | N | Low | - | UNVERIFIED | - | - | none |
| CHAT-08 | Code block syntax highlighting and copy button | Minor | Core | DECIDE | Open item O-02 | Low | Easy | N | N | N | Low | - | UNVERIFIED | - | - | none |
| CHAT-09 | Copy message as rich text | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:453-464` | - | - | `client/src/components/Nav/Settings/registry.tsx:453-464` |
| CHAT-10 | Collapse long user messages | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:404-415` | - | - | `client/src/components/Nav/Settings/registry.tsx:404-415` |
| CHAT-11 | Show reasoning (thinking) | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:429-438` | - | - | `client/src/components/Nav/Settings/registry.tsx:429-438` |
| CHAT-12 | Smooth streaming animation | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:440-451` | - | - | `client/src/components/Nav/Settings/registry.tsx:440-451` |
| CHAT-13 | Auto-expand tool output | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:466-475` | - | - | `client/src/components/Nav/Settings/registry.tsx:466-475` |
| CHAT-14 | Auto-scroll to new messages | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:489-498` | - | - | `client/src/components/Nav/Settings/registry.tsx:489-498` |
| CHAT-15 | Scroll-to-bottom button | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:178-187` | - | - | `client/src/components/Nav/Settings/registry.tsx:178-187` |
| CHAT-16 | Enter to send (toggle) | Minor | Core | DECIDE | - | Low | Easy | N | Y | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:302-313` | - | - | `client/src/components/Nav/Settings/registry.tsx:302-313` |
| CHAT-17 | During-run action (steer, queue, interrupt) | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:315-321` | - | - | `client/src/components/Nav/Settings/registry.tsx:315-321` |
| CHAT-18 | Save drafts | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:323-333` | - | - | `client/src/components/Nav/Settings/registry.tsx:323-333` |
| CHAT-19 | Temporary chat by default | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:511-521` | - | - | `client/src/components/Nav/Settings/registry.tsx:511-521` |
| CHAT-20 | Modular chat | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:500-509` | - | - | `client/src/components/Nav/Settings/registry.tsx:500-509` |
| CHAT-21 | New chat switches to history | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:478-487` | - | - | `client/src/components/Nav/Settings/registry.tsx:478-487` |
| CHAT-22 | Fork default settings | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:523-529` | - | - | `client/src/components/Nav/Settings/registry.tsx:523-529` |
| CHAT-23 | `@` command (endpoint and agent picker) | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:357-365` | - | - | `client/src/components/Nav/Settings/registry.tsx:357-365` |
| CHAT-24 | `+` command (multi-conversation) | Minor | Core | DECIDE | Shown only when `hasMultiConvo` | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:368-377` | - | - | `client/src/components/Nav/Settings/registry.tsx:368-377` |
| CHAT-25 | `/` command (prompt slash command) | Minor | Core | DECIDE | Shown only when `hasPrompts` | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:380-389` | - | - | `client/src/components/Nav/Settings/registry.tsx:380-389` |
| CHAT-26 | Keyboard shortcuts with custom bindings | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/hooks/useKeyboardShortcuts.ts:1084-1103`, `client/src/components/Nav/KeyboardShortcutsDialog.tsx:1-111` | - | - | `client/src/hooks/useKeyboardShortcuts.ts:1084-1103` |
| CHAT-27 | Conversation title generation | Normal | Core | DECIDE | Open item O-03 | Medium | Easy | N | N | N | Medium | LLM providers | UNVERIFIED | UNVERIFIED | `.env.example:701-702` (`TITLE_CONVO`, `OPENAI_TITLE_MODEL`) | `.env.example:701-702` |
| CHAT-28 | Manual conversation rename | Minor | Core | DECIDE | Open item O-03 | Low | Easy | N | N | N | Low | - | UNVERIFIED | UNVERIFIED | - | none |
| CHAT-29 | Conversation search (history) | Normal | Core | DECIDE | Open item O-03 | Medium | Hard | N | N | N | Medium | Meilisearch (optional) | UNVERIFIED | `api/server/routes/convos.js` (exists; search parameter UNVERIFIED) | - | `api/server/index.js:493` |
| CHAT-30 | Conversation tags | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | UNVERIFIED | `api/server/index.js:524` (`/api/tags`) | - | `api/server/index.js:524` |
| CHAT-31 | Archive all chats | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:726-732` | UNVERIFIED | - | `client/src/components/Nav/Settings/registry.tsx:726-732` |
| CHAT-32 | Clear all chats | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:786-791` | UNVERIFIED | - | `client/src/components/Nav/Settings/registry.tsx:786-791` |
| CHAT-33 | Delete local cache | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:779-784` | - | - | `client/src/components/Nav/Settings/registry.tsx:779-784` |
| CHAT-34 | Conversation projects | Normal | Core | DECIDE | - | Medium | Hard | Y | N | Y | Medium | - | UNVERIFIED | `api/server/index.js:497` (`/api/projects`) | `packages/data-provider/src/config.ts:4927` (`projects`) | `api/server/index.js:497` |
| CHAT-35 | Session rail (background tasks panel) | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:189-201` | UNVERIFIED | - | `client/src/components/Nav/Settings/registry.tsx:189-201` |
| CHAT-36 | Shared conversation links | Normal | Core | DECIDE | Owner brief: shared links partially supported | Medium | Hard | Y | N | Y | Low | - | `client/src/components/Nav/Settings/registry.tsx:711-716` | `api/server/index.js:514` (`/api/share`) | - | `api/server/index.js:514` |
| CHAT-37 | Export conversation as Markdown | Normal | Core | DECIDE | Export runs client-side (`useExportConversation`) | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:16-22` | UNVERIFIED | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:16-22` |
| CHAT-38 | Export conversation as plain text | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:16-22` | UNVERIFIED | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:16-22` |
| CHAT-39 | Export conversation as JSON (branches, recursive) | Normal | Core | DECIDE | Branch and recursive options apply to JSON and CSV | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:44-79, 165-186` | UNVERIFIED | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:165-186` |
| CHAT-40 | Export conversation as CSV (branches) | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:62-68` | UNVERIFIED | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:62-68` |
| CHAT-41 | Export conversation as screenshot (PNG) | Normal | Core | DECIDE | Endpoint options not included | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:21, 64, 71` | UNVERIFIED | - | `client/src/components/Nav/ExportConversation/ExportModal.tsx:21` |
| CHAT-42 | Import conversations from JSON file | Normal | Core | DECIDE | Import sources (ChatGPT, Chatbot UI) not confirmed in code (O-04) | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/SettingsTabs/Data/ImportConversations.tsx:11-144` | UNVERIFIED | - | `client/src/components/Nav/SettingsTabs/Data/ImportConversations.tsx:136` (`accept=".json"`) |
| CHAT-43 | Personal presets | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | UNVERIFIED | `api/server/index.js:496` (`/api/presets`) | - | `api/server/index.js:496` |
| CHAT-44 | Shared presets (admin-created) | Normal | A | DECIDE | Owner Group A8. Users select only | Medium | Hard | N | N | Y | Low | - | UNVERIFIED | `api/server/index.js:496` | `packages/data-provider/src/config.ts:5193` (`modelSpecs`) | `packages/data-provider/src/config.ts:5193` |

### Models and providers

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| MOD-01 | Endpoint and model list | Complex | A | DECIDE | Owner Group A1: users see Quick, Smart, Deep only | High | Breaks backend | N | N | Y | Medium | - | UNVERIFIED | `api/server/index.js:501` (`/api/endpoints`), `:503` (`/api/models`) | `packages/data-provider/src/config.ts:5196-5228` | `api/server/index.js:501-503` |
| MOD-02 | Model routing and tier mapping (Quick, Smart, Deep) | Complex | A | DECIDE | Open item O-05 (highest priority) | High | Breaks backend | N | N | Y | Medium | - | UNVERIFIED | UNVERIFIED | - | none |
| MOD-03 | Custom endpoints (admin-defined) | Complex | A | DECIDE | Owner Group A6 | High | Hard | N | N | Y | Medium | Custom LLM endpoints | UNVERIFIED | `api/server/index.js:501` | `packages/data-provider/src/config.ts:5221` (`customEndpointsSchema`) | `packages/data-provider/src/config.ts:5221` |
| MOD-04 | OpenAI provider | Complex | Core | DECIDE | - | High | Hard | N | N | N | Medium | OpenAI API | - | UNVERIFIED | `.env.example:696-702` | `.env.example:696-702` |
| MOD-05 | Anthropic provider | Normal | Core | DECIDE | - | Medium | Hard | N | N | N | Medium | Anthropic API | - | UNVERIFIED | `.env.example:537-539` | `.env.example:537-539` |
| MOD-06 | Google (Gemini) provider | Normal | Core | DECIDE | - | Medium | Hard | N | N | N | Medium | Google Gemini API | - | UNVERIFIED | `.env.example:631-634` | `.env.example:631-634` |
| MOD-07 | Azure OpenAI provider | Complex | Core | DECIDE | - | High | Hard | N | N | N | Medium | Azure OpenAI | - | UNVERIFIED | `packages/data-provider/src/config.ts:5217` | `packages/data-provider/src/config.ts:5217` |
| MOD-08 | AWS Bedrock provider | Complex | Core | DECIDE | - | High | Hard | N | N | N | Medium | AWS Bedrock | - | UNVERIFIED | `packages/data-provider/src/config.ts:5222` | `packages/data-provider/src/config.ts:5222` |
| MOD-09 | Model catalog cache TTL | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | - | `packages/api/src/admin/config.ts:3267` | `packages/data-provider/src/config.ts:5205` | `packages/data-provider/src/config.ts:5205` |
| MOD-10 | Bring your own API key (BYOK) | Normal | A | DECIDE | Owner Group A5: default not allowed | Medium | Easy | N | N | Y | Low | Provider APIs | `client/src/components/Nav/Settings/registry.tsx:744-751` | `api/server/index.js:488` (`/api/keys`) | `.env.example:537` (`ANTHROPIC_API_KEY=user_provided`) | `client/src/components/Nav/Settings/registry.tsx:744-751` |
| MOD-11 | Revoke provider keys | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:761-766` | `api/server/index.js:489` (`/api/api-keys`) | - | `client/src/components/Nav/Settings/registry.tsx:761-766` |

### Files and media

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| FILE-01 | File upload in chat | Normal | Core | DECIDE | - | Medium | Hard | N | N | N | Medium | - | UNVERIFIED | `api/server/index.js:506` (`/api/files`) | `packages/data-provider/src/config.ts:5192` (`fileConfig`) | `api/server/index.js:506` |
| FILE-02 | File storage strategies (local, cloud) | Complex | Core | DECIDE | Storage choice open (Q6, Q8) | High | Hard | N | N | N | Medium | S3 or Azure Blob | - | `api/server/index.js:506` | `packages/data-provider/src/config.ts:5128-5129` (`fileStrategy`, `fileStrategies`) | `packages/data-provider/src/config.ts:5128-5129` |
| FILE-03 | Signed CloudFront downloads | Normal | Core | DECIDE | - | Medium | Hard | N | N | N | Medium | AWS CloudFront | - | UNVERIFIED | `packages/data-provider/src/config.ts:5130` (`cloudfront`) | `packages/data-provider/src/config.ts:5130` |
| FILE-04 | Spreadsheet parsing | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Medium | - | - | UNVERIFIED | `packages/data-provider/src/config.ts:5191` | `packages/data-provider/src/config.ts:5191` |
| FILE-05 | OCR for uploads | Normal | Core | DECIDE | - | Medium | Hard | N | N | N | High | OCR provider | - | UNVERIFIED | `packages/data-provider/src/config.ts:4928` (`ocr`) | `packages/data-provider/src/config.ts:4928` |
| FILE-06 | File list row limit | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | - | `api/server/index.js:506` | `packages/data-provider/src/config.ts:5126-5127` (`fileListLimit`) | `packages/data-provider/src/config.ts:5127` |
| FILE-07 | Manage files (storage view) | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:718-724` | UNVERIFIED | - | `client/src/components/Nav/Settings/registry.tsx:718-724` |
| FILE-08 | Client-side image resize before upload | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:335-341` | - | - | `client/src/components/Nav/Settings/registry.tsx:335-341` |
| FILE-09 | Paste long text as file | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:343-354` | - | - | `client/src/components/Nav/Settings/registry.tsx:343-354` |
| FILE-10 | Serve generated images | Normal | Core | DECIDE | Writes to container path (R4) | Medium | Easy | N | N | N | High | - | - | `api/server/index.js:507-513` (`/images/`) | `packages/data-provider/src/config.ts:4960-4961` (`secureImageLinks`, `imageOutputType`) | `api/server/index.js:507-513` |
| FILE-11 | Image generation (OpenAI image tools) | Complex | B | OFF | Owner B4. No per-user cap needed in beta | High | Easy | Y | N | N | High | OpenAI Images API | UNVERIFIED | UNVERIFIED | `.env.example:747` (OpenAI Image Tools section) | `.env.example:747` |
| FILE-12 | Speech to text (STT) | Normal | Core | DECIDE | - | Medium | Easy | Y | N | N | High | STT provider | `client/src/components/Nav/Settings/registry.tsx:568-573` | UNVERIFIED | `.env.example:810` (`STT_API_KEY`), `packages/data-provider/src/config.ts:5167-5173` | `client/src/components/Nav/Settings/registry.tsx:568-573` |
| FILE-13 | STT engine selection | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:575-580`, `client/src/components/Nav/Settings/SpeechControls.tsx:8-11` | - | - | `client/src/components/Nav/Settings/registry.tsx:575-580` |
| FILE-14 | STT language | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:582-587` | - | - | `client/src/components/Nav/Settings/registry.tsx:582-587` |
| FILE-15 | Auto-transcribe audio | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:589-594` | - | - | `client/src/components/Nav/Settings/registry.tsx:589-594` |
| FILE-16 | Auto-send transcribed text | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:604-609` | - | - | `client/src/components/Nav/Settings/registry.tsx:604-609` |
| FILE-17 | Decibel threshold (external STT) | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:596-602` | - | - | `client/src/components/Nav/Settings/registry.tsx:596-602` |
| FILE-18 | Speech input preset | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:611-617`, `client/src/components/Nav/Settings/SpeechControls.tsx:18-31` | - | - | `client/src/components/Nav/Settings/SpeechControls.tsx:18-31` |
| FILE-19 | Text to speech (TTS) | Normal | Core | DECIDE | - | Medium | Easy | Y | N | N | High | TTS provider | `client/src/components/Nav/Settings/registry.tsx:621-626` | UNVERIFIED | `.env.example:811` (`TTS_API_KEY`), `packages/data-provider/src/config.ts:5167-5173` | `client/src/components/Nav/Settings/registry.tsx:621-626` |
| FILE-20 | TTS engine selection | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:628-633`, `client/src/components/Nav/Settings/SpeechControls.tsx:13-16` | - | - | `client/src/components/Nav/Settings/registry.tsx:628-633` |
| FILE-21 | TTS voice | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:635-640` | - | - | `client/src/components/Nav/Settings/registry.tsx:635-640` |
| FILE-22 | TTS automatic playback | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:642-647` | - | - | `client/src/components/Nav/Settings/registry.tsx:642-647` |
| FILE-23 | Cloud browser voices | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:649-655` | - | - | `client/src/components/Nav/Settings/registry.tsx:649-655` |
| FILE-24 | TTS playback rate | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:657-663` | - | - | `client/src/components/Nav/Settings/registry.tsx:657-663` |
| FILE-25 | TTS audio cache | Minor | Core | DECIDE | - | Low | Easy | Y | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:665-671` | - | - | `client/src/components/Nav/Settings/registry.tsx:665-671` |

### Search and retrieval

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| SRCH-01 | Message search (Meilisearch) | Complex | Core | DECIDE | Off unless `SEARCH=true`. Optional service (Phase 6.2) | High | Hard | Y | N | N | High | Meilisearch | UNVERIFIED | `api/server/index.js:491` (`/api/search`), `api/server/routes/search.js` | `.env.example:796-803` (`SEARCH`, `MEILI_HOST`, `MEILI_MASTER_KEY`) | `.env.example:796` |
| SRCH-02 | Web search | Complex | B | OFF | Owner B3. Other provider keys UNVERIFIED | High | Easy | Y | N | N | Medium | Tavily | UNVERIFIED | `packages/data-provider/src/config.ts:4929` (`webSearch`) | `.env.example:777` (`TAVILY_API_KEY`) | `packages/data-provider/src/config.ts:4929` |
| SRCH-03 | Retrieval-augmented generation (rag_api, pgvector) | Complex | B | OFF | Owner B6 and Q10. RAG env lines UNVERIFIED | High | Hard | Y | N | N | High | rag_api and pgvector | - | UNVERIFIED | `rag.yml` (repo root), `helm/librechat-rag-api` | `rag.yml` |
| SRCH-04 | Azure AI Search | Complex | Core | DECIDE | Consuming feature UNVERIFIED (O-06) | High | Hard | Y | N | Y | High | Azure AI Search | - | UNVERIFIED | `.env.example:738-745` | `.env.example:738-745` |

### Agents and tools

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AGT-01 | Agents builder and chat | Complex | B | OFF | Owner B1 | High | Breaks backend | Y | N | N | High | LLM providers | UNVERIFIED | `api/server/index.js:516-517` (`/api/agents/chat`, `/api/agents`), `:409` | `packages/data-provider/src/config.ts:5220` (`agents`) | `api/server/index.js:517` |
| AGT-02 | Agents marketplace | Complex | B | OFF | Owner B1 | High | Hard | Y | N | N | Low | - | UNVERIFIED | `api/server/routes/agents/` (31 items; marketplace route UNVERIFIED) | - | `api/server/index.js:517` |
| AGT-03 | Actions (OpenAPI tools for agents) | Complex | B | OFF | Part of agents module (B1) | High | Hard | Y | N | N | Medium | Third-party APIs per action | UNVERIFIED | `api/server/index.js:487` (`/api/actions`) | `packages/data-provider/src/config.ts:5131-5136` (`actions`) | `api/server/index.js:487` |
| AGT-04 | MCP server connections | Complex | B | OFF | Owner B2 | High | Hard | Y | N | N | Medium | MCP servers | UNVERIFIED (no MCP settings entry in `registry.tsx`) | `api/server/index.js:525` (`/api/mcp`) | `packages/data-provider/src/config.ts:4970` (`mcpServers`), `:5054` (`mcpSettings`) | `api/server/index.js:525` |
| AGT-05 | MCP app sandbox | Complex | B | OFF | Owner B2. `.env.example` build arg `VITE_MCP_SANDBOX_URL` in `Dockerfile.multi:102` | High | Hard | Y | N | N | High | MCP sandbox host | UNVERIFIED | UNVERIFIED | `packages/data-provider/src/config.ts:4971-5053` (`mcpAppSandbox`) | `packages/data-provider/src/config.ts:4971` |
| AGT-06 | MCP OAuth connections | Complex | B | OFF | Owner B2. Lines from earlier pass | High | Hard | Y | N | N | Low | OAuth providers | UNVERIFIED | `api/server/routes/mcp.js:745-782` (OAuth routes) | - | `api/server/routes/mcp.js:782` |
| AGT-07 | Plugins | Normal | B | OFF | Owner B3. Open item O-07 | Medium | Hard | Y | N | N | Medium | - | UNVERIFIED | UNVERIFIED | - | none |
| AGT-08 | Code Interpreter (code environments and stateful workspace) | Complex | B | OFF | Owner B5 | High | Hard | Y | N | N | High | Code execution service | `client/src/components/Nav/Settings/registry.tsx:685-701` | `api/server/index.js:479` (`/api/code-environments`) | `.env.example:813` (Code Interpreter section) | `client/src/components/Nav/Settings/registry.tsx:685-701` |
| AGT-09 | Code environments (admin) | Normal | B | OFF | Owner B5 | Medium | Easy | Y | N | N | Medium | Code execution service | - | `api/server/index.js:478` (`/api/admin/code-environments`) | - | `api/server/index.js:478` |
| AGT-10 | Assistants API | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | High | OpenAI Assistants API | UNVERIFIED | `api/server/index.js:505` (`/api/assistants`) | `packages/data-provider/src/config.ts:5218-5219`; `.env.example:717-719` | `api/server/index.js:505` |
| AGT-11 | Skills | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | Medium | - | UNVERIFIED | `api/server/index.js:499` (`/api/skills`) | `packages/data-provider/src/config.ts:4941-4959` (`skillSync`, `skillDeletion`) | `api/server/index.js:499` |
| AGT-12 | Skills admin management | Normal | Admin | DECIDE | Follows AGT-11 | Medium | Easy | N | N | Y | Low | - | - | `api/server/index.js:484` (`/api/admin/skills`) | - | `api/server/index.js:484` |
| AGT-13 | Scheduled agent runs | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | High | - | UNVERIFIED | `api/server/index.js:521` (`/api/schedules`) | - | `api/server/index.js:521` |
| AGT-14 | Tool call previews | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | UNVERIFIED | - | `packages/data-provider/src/config.ts:4965-4967` (`toolCallPreviews`) | `packages/data-provider/src/config.ts:4965` |
| AGT-15 | Included and filtered tools allowlist | Minor | Core | DECIDE | - | Low | Easy | N | N | Y | Low | - | - | - | `packages/data-provider/src/config.ts:4968-4969` | `packages/data-provider/src/config.ts:4968-4969` |

### Memory

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| MEM-01 | Saved memories (layers 1 and 2) and user opt-out | Complex | Core | ON | Owner: layers 1 and 2 ON | High | Hard | N | Y | N | Medium | - | `client/src/components/Nav/Settings/registry.tsx:674-682` | `api/server/index.js:520` (`/api/memories`) | `packages/data-provider/src/config.ts:4939` (`memory`) | `api/server/index.js:520` |
| MEM-02 | Memory summarization | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Medium | LLM providers | - | UNVERIFIED | `packages/data-provider/src/config.ts:4940` (`summarization`) | `packages/data-provider/src/config.ts:4940` |
| MEM-03 | Vector memory (layer 3) | Complex | B | OFF | Owner B8. Evidence is the split doc, not a code search | High | Hard | Y | N | N | High | Vector DB | - | Not implemented in code (per decision) | - | `docs/split/supabase-references.md` (Decision 1) |

### Auth and accounts

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AUTH-01 | Email and password login | Normal | Core | ON | Owner: email login ON | Medium | Breaks backend | N | Y | N | Low | - | UNVERIFIED | `api/server/index.js:474` (`/api/auth`) | `.env.example:980` (`ALLOW_EMAIL_LOGIN=true`) | `.env.example:980` |
| AUTH-02 | Registration (sign up) | Normal | A | DECIDE | Owner Group A7 | Medium | Hard | N | N | Y | Low | - | UNVERIFIED | `api/server/index.js:474` | `.env.example:982` (`ALLOW_REGISTRATION=true`); `packages/data-provider/src/config.ts:5137-5146` (`registration`) | `.env.example:982` |
| AUTH-03 | Allowed email domains for registration | Minor | A | DECIDE | Owner Group A7 | Low | Easy | N | N | Y | Low | - | - | UNVERIFIED | `packages/data-provider/src/config.ts:5137-5146` (`registration.allowedDomains`) | `packages/data-provider/src/config.ts:5139-5140` |
| AUTH-04 | Guest login | Normal | B | OFF | Owner B12. Code path UNVERIFIED (O-09). Add flag default off | Medium | Easy | Y | N | N | Low | - | UNVERIFIED | UNVERIFIED | none in `.env.example` | none |
| AUTH-05 | Social login (Google, GitHub, Discord, Facebook, Apple) | Complex | B | OFF | Owner B11 and Q25. Google OFF. Apple is not in the owner's list | High | Hard | Y | N | N | Low | Google, GitHub, Discord, Facebook, Apple | - | `api/server/index.js:449-451` (warns when disabled) | `.env.example:983` (`ALLOW_SOCIAL_LOGIN=false`), `:1020-1044` (provider IDs) | `.env.example:983` |
| AUTH-06 | OpenID (SSO) | Complex | B | OFF | Owner B11 (OpenID in the social list) | High | Hard | Y | N | Y | Low | OpenID provider | - | UNVERIFIED | `.env.example:1066-1072`; `packages/data-provider/src/config.ts:5144` (`openidDiscovery`) | `.env.example:1066` |
| AUTH-07 | LDAP | Complex | B | OFF | Owner B10. Open item O-10 | High | Hard | Y | N | Y | Low | LDAP server | - | UNVERIFIED | LDAP env names in `.env.example` (line numbers UNVERIFIED) | none |
| AUTH-08 | SAML | Complex | B | OFF | Owner B10. Open item O-10 | High | Hard | Y | N | Y | Low | SAML IdP | - | UNVERIFIED | UNVERIFIED | none |
| AUTH-09 | Two-factor authentication | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:812-818` | UNVERIFIED | `.env.example:994-1005` (2FA policy and quotas) | `client/src/components/Nav/Settings/registry.tsx:812-818` |
| AUTH-10 | Backup codes | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:820-826` | UNVERIFIED | `.env.example:1005` | `client/src/components/Nav/Settings/registry.tsx:820-826` |
| AUTH-11 | Passkeys (WebAuthn) | Complex | Core | DECIDE | Off by default in `.env.example` | High | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:828-835` | UNVERIFIED | `.env.example:1049-1054` (`ALLOW_PASSKEY_LOGIN=false`); `packages/data-provider/src/config.ts:5159-5164` | `client/src/components/Nav/Settings/registry.tsx:828-835` |
| AUTH-12 | Email verification (unverified email login) | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | Email provider | - | UNVERIFIED | `.env.example:993` (`ALLOW_UNVERIFIED_EMAIL_LOGIN=true`) | `.env.example:993` |
| AUTH-13 | Password reset | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | Email provider | - | UNVERIFIED | `.env.example:986` (`ALLOW_PASSWORD_RESET=false`) | `.env.example:986` |
| AUTH-14 | Change email | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:802-809` | UNVERIFIED | `.env.example:988`; `packages/data-provider/src/config.ts:5149-5156` (`emailChange`) | `client/src/components/Nav/Settings/registry.tsx:802-809` |
| AUTH-15 | Account deletion | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:881-887` | UNVERIFIED | `.env.example:987` (`ALLOW_ACCOUNT_DELETION`) | `client/src/components/Nav/Settings/registry.tsx:881-887` |
| AUTH-16 | Avatar | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:795-800` | - | - | `client/src/components/Nav/Settings/registry.tsx:795-800` |
| AUTH-17 | Login and register rate limits | Normal | A | DECIDE | Owner Group A4 | Medium | Easy | N | N | Y | Low | - | - | UNVERIFIED | `.env.example:930-936` (`LOGIN_MAX`, `REGISTER_MAX`), `:953-954` (`PASSKEY_STEPUP_*`) | `.env.example:930-936` |
| AUTH-18 | Session and refresh token expiry | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | - | - | UNVERIFIED | `.env.example:1007-1008` (`SESSION_EXPIRY`, `REFRESH_TOKEN_EXPIRY`) | `.env.example:1007-1008` |
| AUTH-19 | Bot protection (Turnstile) | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | Cloudflare Turnstile | UNVERIFIED | UNVERIFIED | `packages/data-provider/src/config.ts:5125` (`turnstile`) | `packages/data-provider/src/config.ts:5125` |

### Admin and config

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ADM-01 | Admin panel link (external admin app) | Minor | Admin | ON | Shown when `adminPanelURL` is set. Admin panel side UNVERIFIED | Low | Easy | N | Y | Y | Low | - | `client/src/components/Nav/Settings/registry.tsx:291-298` | - | `.env.example:69-74` (`ADMIN_PANEL_URL`) | `client/src/components/Nav/Settings/registry.tsx:291-298` |
| ADM-02 | Admin config overrides (per principal, with audit) | Complex | Admin | ON | Owner: admin-only management ON for ADMIN | High | Breaks backend | N | Y | Y | Medium | - | - | `api/server/index.js:477` (`/api/admin/config`), `packages/api/src/admin/config.ts:2567-2581` | - | `packages/api/src/admin/config.ts:2567` |
| ADM-03 | Resolved and effective config views | Normal | Admin | ON | - | Medium | Easy | N | Y | Y | Low | - | - | `packages/api/src/admin/resolved.ts:167-170` | - | `packages/api/src/admin/resolved.ts:167-170` |
| ADM-04 | Config meta and reload | Minor | Admin | ON | - | Low | Easy | N | Y | Y | Low | - | - | `packages/api/src/admin/config.ts:3249-3276` (meta), `:4955-5004` (reload) | - | `packages/api/src/admin/config.ts:4955` |
| ADM-05 | Admin roles | Normal | Admin | ON | - | Medium | Easy | N | Y | Y | Low | - | - | `api/server/index.js:483` (`/api/admin/roles`) | - | `api/server/index.js:483` |
| ADM-06 | Admin grants and access permissions | Complex | Admin | ON | - | High | Hard | N | Y | Y | Low | - | - | `api/server/index.js:481` (`/api/admin/grants`), `:522` (`/api/permissions`) | - | `api/server/index.js:481` |
| ADM-07 | Admin groups | Normal | Admin | ON | - | Medium | Easy | N | Y | Y | Low | - | - | `api/server/index.js:482` (`/api/admin/groups`) | - | `api/server/index.js:482` |
| ADM-08 | Admin users | Normal | Admin | ON | - | Medium | Easy | N | Y | Y | Low | - | - | `api/server/index.js:485` (`/api/admin/users`) | - | `api/server/index.js:485` |
| ADM-09 | Admin audit log | Normal | A | ON | Owner A13. Retention 3 years | Medium | Easy | N | Y | Y | Medium | - | - | `api/server/index.js:486` (`/api/admin/audit-log`), `packages/api/src/admin/auditLog.ts` | - | `api/server/index.js:486` |
| ADM-10 | Admin Langfuse settings | Normal | Admin | DECIDE | Follows INT-06 | Medium | Easy | Y | N | N | Low | Langfuse | `client/src/components/Nav/Settings/registry.tsx:769-776` | `api/server/index.js:480` (`/api/admin/langfuse`) | `packages/data-provider/src/config.ts:4937` | `client/src/components/Nav/Settings/registry.tsx:769-776` |
| ADM-11 | Insights dashboard (MongoDB) | Normal | Admin | DECIDE | Not in owner decisions (O-08) | Medium | Easy | Y | N | N | Medium | MongoDB | - | `api/server/index.js:475` (`/api/insights`) | `.env.example:86-87` (`ENABLE_INSIGHTS=false`) | `.env.example:86-87` |
| ADM-12 | Announcements and banner | Normal | A | DECIDE | Owner Group A12 | Medium | Easy | N | N | Y | Low | - | - | `api/server/index.js:519` (`/api/banner`) | - | `api/server/index.js:519` |
| ADM-13 | Feature visibility flags (feature registry) | Complex | A | DECIDE | Owner Group A9. Planned only | High | Hard | N | N | Y | Low | - | - | Not implemented (planned Phase 4b.1) | - | `docs/split/phase-4b1-plan.md` |
| ADM-14 | Usage and spend dashboard | Complex | A | DECIDE | Owner Group A11. Admin panel side UNVERIFIED | High | Hard | N | N | Y | Medium | - | - | Not implemented in this repo | - | `docs/split/admin-only-features.md` (support summary) |
| ADM-15 | Plans and coupons | Complex | A | ON | Owner: ON for ADMIN only. Not built yet | High | Hard | N | Y | Y | Low | Payment provider | - | Not implemented in this repo | - | `docs/split/admin-only-features.md` (support summary) |
| ADM-16 | Rate limit configuration | Normal | A | DECIDE | Owner Group A4. Per-replica (R5) | Medium | Easy | N | N | Y | Low | - | - | UNVERIFIED | `packages/data-provider/src/config.ts:5174` (`rateLimits`), `.env.example:956-965` (`LIMIT_*`) | `packages/data-provider/src/config.ts:5174` |

### Billing and quotas

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| BIL-01 | Credit balance | Complex | A | DECIDE | Owner A3: users see status only | High | Hard | N | N | Y | Low | - | `client/src/components/Nav/Settings/registry.tsx:864-871` | `api/server/index.js:502` (`/api/balance`) | `packages/data-provider/src/config.ts:5165` (`balance`) | `client/src/components/Nav/Settings/registry.tsx:864-871` |
| BIL-02 | Auto-refill | Normal | A | DECIDE | - | Medium | Hard | N | N | Y | Low | Payment provider | `client/src/components/Nav/Settings/registry.tsx:872-879` | UNVERIFIED | - | `client/src/components/Nav/Settings/registry.tsx:872-879` |
| BIL-03 | Transactions log | Normal | A | DECIDE | - | Medium | Hard | N | N | Y | Low | - | - | UNVERIFIED | `packages/data-provider/src/config.ts:5166` (`transactions`) | `packages/data-provider/src/config.ts:5166` |
| BIL-04 | Daily quota status (status only, no numbers) | Normal | A | ON | Owner: ON, status only. Open item O-05 | Medium | Easy | N | Y | Y | Low | - | UNVERIFIED | UNVERIFIED (no quota code found in this pass) | - | none |
| BIL-05 | Tier budgets, daily user quota, global daily cap, downgrade order | Complex | A | DECIDE | Owner A2. Open item O-05 | High | Breaks backend | N | N | Y | Medium | - | - | UNVERIFIED | - | none |
| BIL-06 | Per-user spend and exact usage (admin view) | Complex | A | DECIDE | Owner A3. Open item O-05 | High | Hard | N | N | Y | Medium | - | - | Not implemented in this repo | - | `docs/split/admin-only-features.md` (support summary) |

### UI and UX

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| UI-01 | Theme (light, dark, system) and contrast | Minor | Core | DECIDE | - | Low | Easy | N | Y | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:76-90` | - | - | `client/src/components/Nav/Settings/registry.tsx:76-90` |
| UI-02 | Language | Normal | Core | DECIDE | - | Medium | Easy | N | Y | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:92-98`, `client/src/components/Nav/Settings/controls.tsx:40-53` | - | - | `client/src/components/Nav/Settings/controls.tsx:40-53` |
| UI-03 | Font size | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:100-106` | - | - | `client/src/components/Nav/Settings/registry.tsx:100-106` |
| UI-04 | UI scale | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:108-114` | - | - | `client/src/components/Nav/Settings/registry.tsx:108-114` |
| UI-05 | Chat direction (RTL and LTR) | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:116-122` | - | - | `client/src/components/Nav/Settings/registry.tsx:116-122` |
| UI-06 | Clock format | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:124-130` | - | - | `client/src/components/Nav/Settings/registry.tsx:124-130` |
| UI-07 | Week start day | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:132-138` | - | - | `client/src/components/Nav/Settings/registry.tsx:132-138` |
| UI-08 | Maximize chat space | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:141-150` | - | - | `client/src/components/Nav/Settings/registry.tsx:141-150` |
| UI-09 | Center chat input on landing | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:152-161` | - | - | `client/src/components/Nav/Settings/registry.tsx:152-161` |
| UI-10 | Mascot (Lia) | Minor | Core | DECIDE | Marked beta in the UI | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:163-176` | - | - | `client/src/components/Nav/Settings/registry.tsx:174` (`beta: true`) |
| UI-11 | Mobile drawer strip | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:203-214` | - | - | `client/src/components/Nav/Settings/registry.tsx:203-214` |
| UI-12 | Chat title in browser tab | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:216-222` | - | - | `client/src/components/Nav/Settings/registry.tsx:216-222` |
| UI-13 | Unseen tab badge | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:225-236` | - | - | `client/src/components/Nav/Settings/registry.tsx:225-236` |
| UI-14 | Reply desktop notifications | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:238-256` | - | - | `client/src/components/Nav/Settings/registry.tsx:238-256` |
| UI-15 | Reply notification sound | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:258-276` | - | - | `client/src/components/Nav/Settings/registry.tsx:258-276` |
| UI-16 | Keep screen awake | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:279-288` | - | - | `client/src/components/Nav/Settings/registry.tsx:279-288` |
| UI-17 | Analytics consent | Normal | Core | DECIDE | Shown when analytics is configured | Medium | Easy | Y | N | N | Low | Analytics provider | `client/src/components/Nav/Settings/registry.tsx:734-741` | - | - | `client/src/components/Nav/Settings/registry.tsx:734-741` |
| UI-18 | Settings page (tabs and search) | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:73-899` | - | - | `client/src/components/Nav/Settings/registry.tsx:73-899` |
| UI-19 | About and version info | Minor | Core | DECIDE | Shown when `aboutEnabled` | Low | Easy | N | N | N | Low | - | `client/src/components/Nav/Settings/registry.tsx:890-898` | - | - | `client/src/components/Nav/Settings/registry.tsx:890-898` |

### Integrations and channels

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| INT-01 | Slack workspaces | Complex | B | OFF | Owner B9 | High | Hard | Y | N | Y | Medium | Slack | `client/src/components/Nav/Settings/registry.tsx:838-844` | `api/server/index.js:518` (`/api/channels`), `api/server/routes/slack-workspaces.js`, `api/server/routes/slack-dispatch.js` | `docker-compose.slack-workspaces.yml` | `client/src/components/Nav/Settings/registry.tsx:838-844` |
| INT-02 | Channel identity links | Normal | B | OFF | Owner B9 | Medium | Hard | Y | N | Y | Low | Slack | `client/src/components/Nav/Settings/registry.tsx:846-852` | `api/server/routes/channels-identity.js` | - | `client/src/components/Nav/Settings/registry.tsx:846-852` |
| INT-03 | Channel gateway service | Complex | B | OFF | Owner B9 | High | Hard | Y | N | Y | High | Slack and channel APIs | - | `packages/channel-gateway/` (37 items); `.github/workflows/tag-images.yml:71` | `docker-compose.channels.yml` | `.github/workflows/tag-images.yml:71` |
| INT-04 | Channel feedback | Minor | B | OFF | Owner B9 | Low | Easy | Y | N | N | Low | - | - | `api/server/routes/channels-feedback.js` | - | `api/server/routes/channels-feedback.js` |
| INT-05 | GitHub pull request compare | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | Medium | GitHub API | `client/src/components/Nav/Settings/registry.tsx:854-861` | `api/server/index.js:494` (`/api/pull-requests`) | `packages/data-provider/src/config.ts:4930-4936` (`githubCompare`) | `api/server/index.js:494` |
| INT-06 | Langfuse tracing | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | Medium | Langfuse | `client/src/components/Nav/Settings/registry.tsx:769-776` | `api/server/index.js:495` (`/api/traces`) | `packages/data-provider/src/config.ts:4937` (`langfuse`) | `packages/data-provider/src/config.ts:4937` |
| INT-07 | OpenTelemetry | Complex | Core | DECIDE | Not in owner decisions (O-08) | High | Hard | Y | N | N | Medium | OpenTelemetry collector | - | UNVERIFIED | `packages/data-provider/src/config.ts:4899` (`telemetry`); `otel/` (9 items) | `packages/data-provider/src/config.ts:4899` |
| INT-08 | Browser RUM telemetry proxy | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | - | - | `api/server/index.js:526` (`/api/rum`), `api/server/routes/rum.js` | - | `api/server/index.js:526` |
| INT-09 | Email sending (SMTP or provider) | Normal | Core | DECIDE | Needed by AUTH-13. Open item O-11 | Medium | Easy | Y | N | N | Low | SMTP or email provider | - | UNVERIFIED | UNVERIFIED env names | none |
| INT-10 | Public API and OpenAPI docs | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | Y | N | N | Low | - | - | `api/server/index.js:530` (`/api`) | `packages/data-provider/src/config.ts:5229-5233` (`openapi`, off by default) | `packages/data-provider/src/config.ts:5229-5233` |

### Deployment and ops

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| OPS-01 | Health endpoints (`/health`, `/livez`, `/readyz`) | Minor | Core | DECIDE | Not in owner decisions (O-08) | Low | Easy | N | Y | N | Low | - | - | `api/server/index.js:396-398` (from Phase 0 read) | - | `api/server/index.js:396-398` |
| OPS-02 | Metrics endpoint | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | - | - | `api/server/index.js:528` (`/metrics`) | UNVERIFIED secret name | `api/server/index.js:528` |
| OPS-03 | Redis (`USE_REDIS`) | Complex | Core | OFF | Owner: `USE_REDIS=false` | High | Hard | Y | N | N | Medium | Redis | - | UNVERIFIED | `USE_REDIS=false` for beta (owner) | owner brief |
| OPS-04 | Trust proxy | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | - | - | `.env.example:94` (`TRUST_PROXY=1`) | `.env.example:94` |
| OPS-05 | Security headers | Normal | Core | DECIDE | - | Medium | Easy | N | N | N | Low | - | - | `api/server/index.js:243-247` | `.env.example:96-97` | `api/server/index.js:243-247` |
| OPS-06 | CORS | Normal | Core | DECIDE | Phase 4 change (R2) | Medium | Easy | N | N | N | Low | - | - | `api/server/index.js:430` (`cors()`) | - | `api/server/index.js:430` |
| OPS-07 | Response compression | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | - | `api/server/index.js:433-437` | `DISABLE_COMPRESSION` | `api/server/index.js:433-437` |
| OPS-08 | Debug logging | Minor | Core | DECIDE | - | Low | Easy | N | N | N | Low | - | - | UNVERIFIED | `.env.example:229-233` | `.env.example:229-233` |
| OPS-09 | Docker image: `Dockerfile.multi` api-build target | Complex | Core | ON | Owner: stays in production images (CI depends) | High | Hard | N | Y | N | Medium | Docker registry | - | `Dockerfile.multi:108-139` | - | `Dockerfile.multi:108-139` |
| OPS-10 | Docker image: single-stage `Dockerfile` | Normal | Core | DECIDE | Not in owner decisions (O-08) | Medium | Easy | N | N | N | Low | - | - | `.github/workflows/tag-images.yml:70` | - | `.github/workflows/tag-images.yml:70` |
| OPS-11 | Self-host compose stacks | Complex | B | OFF | Owner B13 and Q30 | High | Hard | Y | N | N | Medium | - | - | - | `docker-compose.yml`, `deploy-compose.yml`, `docker-compose.mongo-replica.yml`, `docker-compose.override.yml.example` | `docker-compose.yml` |
| OPS-12 | Langfuse compose stack | Normal | Core | DECIDE | Follows INT-06 | Medium | Easy | Y | N | N | Low | Langfuse | - | - | `docker-compose.langfuse-fanout.yml`, `deploy-compose.langfuse-fanout.yml` | `docker-compose.langfuse-fanout.yml` |
| OPS-13 | Channels compose stack | Normal | B | OFF | Owner B9 | Medium | Hard | Y | N | N | Medium | Channel providers | - | - | `docker-compose.channels.yml`, `docker-compose.channels-build.yml` | `docker-compose.channels.yml` |
| OPS-14 | Slack compose stack | Normal | B | OFF | Owner B9 | Medium | Hard | Y | N | N | Medium | Slack | - | - | `docker-compose.slack-workspaces.yml` | `docker-compose.slack-workspaces.yml` |
| OPS-15 | Helm chart (`librechat`) | Complex | B | OFF | Owner B13 and Q30 | High | Hard | Y | N | N | Medium | Kubernetes | - | - | `helm/librechat/` (28 items) | `helm/` listing |
| OPS-16 | Helm chart (`librechat-rag-api`) | Normal | B | OFF | Owner B6 and B13 | Medium | Hard | Y | N | N | Medium | Kubernetes | - | - | `helm/librechat-rag-api/` (9 items) | `helm/` listing |
| OPS-17 | Redis config files | Minor | B | OFF | Follows OPS-03 | Low | Easy | Y | N | N | Low | Redis | - | - | `redis-config/` (11 items) | `redis-config/` listing |
| OPS-18 | `search/` PostgreSQL and FerretDB PoC | Complex | B | OFF | Owner B15 and Q12. Keep unchanged | High | Hard | Y | N | N | Medium | PostgreSQL or FerretDB | - | - | `search/compose.yml`, `search/README.md` | `search/` listing |

### Developer and internal

| ID | Feature | Size | Group | Beta | Notes | Complexity | Separation | Module | Beta must | Company / team | Server cost | 3rd party | Frontend location | Backend location | Config or env | Evidence (file:line) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEV-01 | CI workflows | Complex | Developer | DECIDE | Tooling, not product. Beta status not applicable | High | Hard | N | N | N | n/a | GitHub Actions | - | `.github/` (84 items) | - | `.github/workflows/docker-smoke.yml` |
| DEV-02 | Static checks and quality gates | Complex | Developer | DECIDE | Tooling | High | Easy | N | N | N | n/a | - | - | `scripts/static-checks.mts` | - | `scripts/static-checks.mts` |
| DEV-03 | Pre-push hook | Normal | Developer | DECIDE | Tooling | Medium | Easy | N | N | N | n/a | - | - | `scripts/pre-push.mts` | - | `scripts/pre-push.mts` |
| DEV-04 | Locize i18n sync | Normal | Developer | DECIDE | Tooling | Medium | Easy | N | N | N | n/a | Locize | - | `scripts/merge-locize-download.mjs`, `scripts/validate-locize-download.mjs` | - | `scripts/merge-locize-download.mjs` |
| DEV-05 | Import sort tool | Minor | Developer | DECIDE | Tooling | Low | Easy | N | N | N | n/a | - | - | `scripts/sort-imports.mts` | - | `scripts/sort-imports.mts` |
| DEV-06 | Typecheck script | Minor | Developer | DECIDE | Tooling | Low | Easy | N | N | N | n/a | - | - | `scripts/typecheck.mts` | - | `scripts/typecheck.mts` |
| DEV-07 | E2E tests | Complex | Developer | DECIDE | Tooling | High | Hard | N | N | N | n/a | - | - | `e2e/` (713 items) | - | `e2e/` listing |
| DEV-08 | Vendored code | Minor | Developer | DECIDE | Copied into image build | Low | Easy | N | N | N | n/a | - | - | `vendor/` (5 items), `Dockerfile.multi:31` | - | `Dockerfile.multi:31` |
| DEV-09 | Local MongoDB memory helper | Minor | Developer | OFF | Owner: stays out of split branch | Low | Easy | N | N | N | n/a | - | - | `scripts/mongo-memory.mjs` | - | `scripts/mongo-memory.mjs` |
| DEV-10 | Code-quality reports (crap, css-colors) | Minor | Developer | DECIDE | Tooling | Low | Easy | N | N | N | n/a | - | - | `scripts/crap.mts`, `scripts/css-colors.mts` | - | `scripts/crap.mts` |

## Open items

UNVERIFIED items and what is needed to verify them.

| ID | Item | What is needed |
| --- | --- | --- |
| O-01 | Stop generation (CHAT-02) | Frontend and backend abort path search (`client/src/**`, `api/server/routes/agents/`) |
| O-02 | Mermaid, KaTeX render, code copy (CHAT-06 to CHAT-08) | Search `client/src/components/Chat` for renderers and copy buttons |
| O-03 | Title generation, rename, conversation search (CHAT-27 to CHAT-29) | Read `api/server/routes/convos.js` search params and client rename mutation |
| O-04 | Import sources beyond JSON (CHAT-42) | Read backend import handler (`uploadConversations` route) |
| O-05 | Model routing, tier budgets, daily quota enforcement, spend (MOD-02, BIL-04 to BIL-06) | Search `packages/api` and `api/server` for tier, quota, and spend code. Highest priority: owner's Group A rules depend on it |
| O-06 | Azure AI Search consumer (SRCH-04) | Find code that reads `AZURE_AI_SEARCH_*` |
| O-07 | Plugins location (AGT-07) | Search for plugin routes or components |
| O-08 | Owner decisions for Core items (see Owner decisions needed) | Owner answers |
| O-09 | Guest login code path (AUTH-04) | Search `packages/api` and `api/server/routes/auth.js` for guest login. No guest env flag in `.env.example` |
| O-10 | LDAP and SAML code and env names (AUTH-07, AUTH-08) | Read the LDAP and SAML sections of `.env.example` (lines not captured) and their route files |
| O-11 | Email sending provider (INT-09) | Read the email section of `.env.example` and the mailer service |
| O-12 | Admin panel features (ADM-01 to ADM-15, admin-side callers) | Read `f:\Developer\Temp\admin-panel` in a separate read-only session. Not done here |
| O-13 | `.env.example` lines not captured | Only names and some lines were captured. Full section pass needed for STT, TTS, SRCH, AUTH groups |
| O-14 | Mongo replica and other compose files, `rag.yml`, `tool-intent-spec.md` contents | Read files and map their features |
| O-15 | Not inventoried in this pass | `client/` components beyond the Settings registry, `api/server/services/`, `packages/api/` internals, `packages/data-schemas/` models, `packages/chat/`, `packages/client/`. Needs a follow-up pass |

## Owner decisions needed

Each DECIDE item, one line each. Items marked DECIDE are not in the owner's decisions. Group Core items that the owner did not list are included here.

### Chat core
- CHAT-01 Send message and stream response
- CHAT-02 Stop generation
- CHAT-03 Edit user message and resubmit
- CHAT-04 Regenerate response
- CHAT-05 Markdown rendering toggle
- CHAT-06 LaTeX parsing toggle
- CHAT-07 Mermaid diagrams
- CHAT-08 Code block highlighting and copy
- CHAT-09 Copy as rich text
- CHAT-10 Collapse long user messages
- CHAT-11 Show reasoning
- CHAT-12 Smooth streaming
- CHAT-13 Auto-expand tool output
- CHAT-14 Auto-scroll
- CHAT-15 Scroll-to-bottom button
- CHAT-16 Enter to send
- CHAT-17 During-run action
- CHAT-18 Save drafts
- CHAT-19 Temporary chat by default
- CHAT-20 Modular chat
- CHAT-21 New chat switches to history
- CHAT-22 Fork default settings
- CHAT-23 `@` command
- CHAT-24 `+` command
- CHAT-25 `/` command
- CHAT-26 Keyboard shortcuts
- CHAT-27 Title generation
- CHAT-28 Manual rename
- CHAT-29 Conversation search
- CHAT-30 Conversation tags
- CHAT-31 Archive all chats
- CHAT-32 Clear all chats
- CHAT-33 Delete local cache
- CHAT-34 Conversation projects
- CHAT-35 Session rail
- CHAT-36 Shared conversation links
- CHAT-37 Export as Markdown
- CHAT-38 Export as plain text
- CHAT-39 Export as JSON
- CHAT-40 Export as CSV
- CHAT-41 Export as screenshot
- CHAT-42 Import from JSON file
- CHAT-43 Personal presets
- CHAT-44 Shared presets (Group A)

### Models and providers
- MOD-01 Endpoint and model list (Group A)
- MOD-02 Model routing and tier mapping (Group A)
- MOD-03 Custom endpoints (Group A)
- MOD-04 OpenAI provider
- MOD-05 Anthropic provider
- MOD-06 Google provider
- MOD-07 Azure OpenAI provider
- MOD-08 AWS Bedrock provider
- MOD-09 Model catalog cache TTL
- MOD-10 Bring your own API key (Group A)
- MOD-11 Revoke provider keys

### Files and media
- FILE-01 File upload in chat
- FILE-02 File storage strategies
- FILE-03 Signed CloudFront downloads
- FILE-04 Spreadsheet parsing
- FILE-05 OCR for uploads
- FILE-06 File list row limit
- FILE-07 Manage files
- FILE-08 Client-side image resize
- FILE-09 Paste long text as file
- FILE-10 Serve generated images
- FILE-12 Speech to text
- FILE-13 STT engine selection
- FILE-14 STT language
- FILE-15 Auto-transcribe audio
- FILE-16 Auto-send transcribed text
- FILE-17 Decibel threshold
- FILE-18 Speech input preset
- FILE-19 Text to speech
- FILE-20 TTS engine selection
- FILE-21 TTS voice
- FILE-22 TTS automatic playback
- FILE-23 Cloud browser voices
- FILE-24 TTS playback rate
- FILE-25 TTS audio cache

### Search and retrieval
- SRCH-01 Message search (Meilisearch)
- SRCH-04 Azure AI Search

### Agents and tools
- AGT-10 Assistants API
- AGT-11 Skills
- AGT-12 Skills admin management
- AGT-13 Scheduled agent runs
- AGT-14 Tool call previews
- AGT-15 Included and filtered tools

### Memory
- MEM-02 Memory summarization

### Auth and accounts
- AUTH-02 Registration (Group A)
- AUTH-03 Allowed email domains (Group A)
- AUTH-09 Two-factor authentication
- AUTH-10 Backup codes
- AUTH-11 Passkeys
- AUTH-12 Email verification
- AUTH-13 Password reset
- AUTH-14 Change email
- AUTH-15 Account deletion
- AUTH-16 Avatar
- AUTH-17 Login and register rate limits (Group A)
- AUTH-18 Session and refresh token expiry
- AUTH-19 Turnstile bot protection

### Admin and config
- ADM-10 Admin Langfuse settings
- ADM-11 Insights dashboard
- ADM-12 Announcements and banner (Group A)
- ADM-13 Feature visibility flags (Group A, planned)
- ADM-14 Usage and spend dashboard (Group A)
- ADM-16 Rate limit configuration (Group A)

### Billing and quotas
- BIL-01 Credit balance (Group A)
- BIL-02 Auto-refill (Group A)
- BIL-03 Transactions log (Group A)
- BIL-05 Tier budgets and caps (Group A)
- BIL-06 Per-user spend admin view (Group A)

### UI and UX
- UI-01 Theme
- UI-02 Language
- UI-03 Font size
- UI-04 UI scale
- UI-05 Chat direction (RTL and LTR)
- UI-06 Clock format
- UI-07 Week start day
- UI-08 Maximize chat space
- UI-09 Center chat input on landing
- UI-10 Mascot (Lia)
- UI-11 Mobile drawer strip
- UI-12 Chat title in browser tab
- UI-13 Unseen tab badge
- UI-14 Reply desktop notifications
- UI-15 Reply notification sound
- UI-16 Keep screen awake
- UI-17 Analytics consent
- UI-18 Settings page
- UI-19 About and version info

### Integrations and channels
- INT-05 GitHub pull request compare
- INT-06 Langfuse tracing
- INT-07 OpenTelemetry
- INT-08 Browser RUM telemetry
- INT-09 Email sending
- INT-10 Public API and OpenAPI docs

### Deployment and ops
- OPS-01 Health endpoints
- OPS-02 Metrics endpoint
- OPS-04 Trust proxy
- OPS-05 Security headers
- OPS-06 CORS
- OPS-07 Response compression
- OPS-08 Debug logging
- OPS-10 Single-stage Dockerfile
- OPS-12 Langfuse compose stack

### Developer and internal
- DEV-01 CI workflows
- DEV-02 Static checks
- DEV-03 Pre-push hook
- DEV-04 Locize i18n sync
- DEV-05 Import sort tool
- DEV-06 Typecheck script
- DEV-07 E2E tests
- DEV-08 Vendored code
- DEV-10 Code-quality reports

## Evidence index

Files read in this pass, with line ranges relied on.

- `api/server/routes/index.js` 1-98: route module list.
- `api/server/index.js` 243-247, 396-398, 405-545: security headers, health, middleware, route mounts, CORS, compression.
- `packages/data-provider/src/config.ts` 4896-5257: `configSchema` sections.
- `client/src/components/Nav/Settings/registry.tsx` 1-899: settings entries.
- `client/src/components/Nav/Settings/controls.tsx` 12-53: toggle, theme, language controls.
- `client/src/components/Nav/Settings/SpeechControls.tsx` 1-32: speech controls.
- `client/src/components/Nav/ExportConversation/ExportModal.tsx` 1-201: export formats.
- `client/src/components/Nav/SettingsTabs/Data/ImportConversations.tsx` 1-145: import UI.
- `client/src/components/Chat/Messages/Content/EditMessage.tsx` 1-143: edit and rerun.
- `client/src/hooks/useKeyboardShortcuts.ts` 1080-1103; `client/src/components/Nav/KeyboardShortcutsDialog.tsx` 1-111.
- `Dockerfile.multi` 13-139: build stages.
- `.env.example` 66-94, 96-97, 229-233, 537-539, 631-634, 696-702, 717-719, 738-745, 747, 777, 796-803, 810-811, 813, 891-912 (partial), 930-936, 953-965, 980-1008, 1020-1044, 1049-1054, 1066-1072. Some sections were truncated in the search output (O-13).
- Directory listings (names and counts only): repo root, `api/server/routes/`, `packages/`, `helm/`, `search/`, `scripts/`.
- `docs/split/admin-only-features.md`, `docs/split/supabase-references.md`, `docs/split/phase-4b1-plan.md`: owner decisions and support summary.
- `api/server/routes/mcp.js` 745, 782 (from the earlier Phase 0 pass).
- `packages/api/src/admin/config.ts` 2567-2581, 3249-3276, 4955-5004; `packages/api/src/admin/resolved.ts` 167-170 (from the admin config read).
- `.github/workflows/tag-images.yml` 66-71; `.github/workflows/docker-smoke.yml` (name only).
