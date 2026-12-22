# StoryShelf product requirements

Latest direction: **2026-12-22 — profiles, age ranges and free/premium generation**. This supersedes conflicting parent-PIN/manual-approval/offline-only requirements in the starter and earlier discussions. The user requested recording the change and discussing UI next. **No runtime changes in this update:** delivered v0.10 still has the old PIN/review flow and local generation only.

## Core experience

- Maximum **three profiles**, each with a nickname, **age range**, its own bookshelf, collections/playlists and reading/listening progress. Enforce the cap on creation, future import and restore without silently discarding profiles.
- Age range guides vocabulary, themes, intensity and story length for local and premium generation. Exact ranges and existing-profile migration will be discussed with UI; do not invent fixed bands or collect exact DOB.
- Remove in-app parent mode, onboarding PIN and mandatory human review/approval. Do not replace them with another hidden parent gate.
- Generated/pasted stories can enter the selected profile's bookshelf without a separate human-review workflow, subject to automated content/format checks. Publication behavior is a planned change, not already implemented.
- No unrestricted assistant/chat experience, ads, tracking or public sharing added by this decision. Development uses fictional data; no personal child data in logs/Git.

## Language and bringing a story (2026-12-22)

- Use **Bring your story** for the import destination/action, replacing “Paste story.” Pasting remains the initial input method; this does not add file or URL import.
- Generation asks **Create story in** before starting, independently of the language used to describe the idea. Target language choices are English, Hindi and Marathi; actual availability depends on validated model/provider support. Do not silently generate in a different language or move a local request to Premium.
- Import asks for the **story's existing language** before saving. A future language detector may suggest an editable value; uncertain, short, mixed-language or ambiguous results require an explicit choice. Language selection labels the existing text; it does not translate it. The current wireframe uses the explicit-choice path and contains no real language detector.
- Store the selected/confirmed language with each story and retain it through save, reader and narration. Narration uses a matching available offline voice, with a clear missing-voice state; never substitute another language silently.
- Wireframe choices describe the proposed UI, not delivered multilingual generation, detection, screening or voice capability. v0.10 remains English-only until language-specific quality/safety/voice checks pass.

## Generation tiers

| Tier | Intended behavior | Connectivity and allowance |
|---|---|---|
| Free | Small open-source/open-weight local LLM; target medium-quality stories | Offline after explicit model setup; no premium API credits spent |
| Premium | Eligible paid model API; user requested OpenAI/Google options | Online, explicit selection, limited credits; provider/model and quota design pending |

“Medium quality” and premium quality improvement are product positioning, not measured guarantees. Do not confuse this label with the existing Medium output-token cap. Interpret “openAPI” as **OpenAI**, provisionally; confirm exact providers before implementation.

Define a common generation contract with local and premium adapters, consistent profile/age guidance and result/error handling. Never silently forward a free/local request to the cloud or charge it premium credits.

Credit quantity, cost per story, refill/expiry, purchases, wallet ownership (app/profile), retries/refunds/cancellation, account requirements and offline-premium behavior remain undecided. Design hard request/token/cost limits and durable idempotent usage accounting. App credits are not automatically provider tokens or promotional API credits. This note does not authorize paid calls, account/resource creation or charges.

## Content safeguards without parent review

Retain age-conditioned prompts, input validation and output screening before publishing/narrating. Flagged, incomplete, malformed or uncertain results need clear retry/edit/failure handling and must remain unavailable. Current prompts/keyword checks are not a child-safety guarantee; contextual screening needs evaluation.

Define re-screening/audio invalidation when text or profile age changes. Preserve saved data and define a migration for existing drafts/approval flags; do not remove the UI by marking every old draft approved. Until that redesign is implemented, current runtime eligibility checks remain intact.

Story age bands are not legal age verification or consent. Provider suitability, minors' data handling and purchase authorization remain separate design requirements.

## Premium providers and credentials

Checked 2026-12-22:

- **Google Gemini developer API is currently unsuitable for this child-directed app.** Its [additional terms](https://aistudio.google.com/docs/terms#age-requirements) exclude API clients directed toward or likely accessed by under-18s. Google is a requested candidate, not an approved/enabled integration. Removing parent mode, using parent-owned credits or adding a proxy does not remove that restriction.
- **OpenAI is a candidate requiring review.** Its [under-18 API guidance](https://developers.openai.com/api/docs/guides/safety-checks/under-18-api-guidance) requires safeguards and says not to process personal data of under-13s/applicable consent age without zero data retention. Minimize story payloads; do not send real child names/identifiers, exact DOB, full libraries or credentials as ordinary generation context. Age-range prompting alone does not fulfill provider requirements.
- Shared app-funded keys and enforceable credits need a trusted server-side boundary; never ship provider secrets in an APK/Git. See [API key guidance](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety). Backend/account/billing design is still undecided; no infrastructure is created now.
- The earlier no-cloud/no-backend rule is superseded for the **planned explicit premium generation path**. The delivered free implementation stays local. Google Drive consent does not authorize premium model calls or vice versa.

## Retained stories, reader, narration and collections

- Retain paste-title/body import, stable IDs/source, text bounds and literal handling. Do not execute/fetch pasted URLs/markup or treat JSON IDs/approval claims as metadata. Import itself needs no generator/cloud call. Initial support remains English; additional languages are separate work.
- Each profile keeps its own bookshelf and named collections/ordered playlists, with shared story references and stable entry IDs/resume. Do not duplicate text/audio for each placement.
- Retain the Kindle-like reader direction: page turns, font controls, themes, chapters and resume. [Family UI](family-ui.md) records the historical delivered subset.
- Retain Narrate with installed offline voices, cached audio, background controls, seek/speed, timer and resume. Missing voice/data must not silently become cloud speech or another language. Premium cloud narration was not requested.
- Replace the manual-approval dependency with defined content/revision eligibility when implementing the new flow; failed screening must not become playable. [Listening](listening-playlists.md) and [paste import](story-import.md) describe the historical v0.9/v0.10 gates.

## Storage and settings

- Google Drive remains optional after permission; otherwise library/settings save automatically to app-private data without a location chooser. Keep an offline working copy and preserve data on failures, conflicts and revocation. [Drive setup](google-drive-setup.md) is still preparation only.
- Stories, profiles/age ranges, ordinary preferences, groups and reading/listening progress follow that policy. Provider credentials/tokens, device grants/private paths, model binaries and regenerable audio remain local/outside ordinary shared settings. A client-edited or Drive-synced premium balance is not an authoritative wallet.
- Retain verified explicit model download/import in Settings, reusable selected on-device model archive and private working copy. No automatic launch/generation downloads. No parent-PIN prerequisite in planned UI; OS file grants still apply.
- Existing local caps: Small 4,096 / Medium **20,480 default** / Large 40,960 maximum output tokens. These are not quality tiers, paid credits or equally sized contexts. Premium request/output limits need separate design.

## Agreed navigation (2026-12-22)

- Bottom navigation: **Bookshelf · Create · Settings**.
- Bookshelf contains **Stories / Playlists**; playlists are ordered references to stories, not a separate global destination. Collections remain inside the bookshelf.
- The active profile dropdown stays at the top; all story/playlist views use that selected profile and its age range.
- Create contains **Generate / Bring your story**, both with language controls; Settings groups the less frequent configuration. Wireframes broadly accepted 2026-12-22, with import naming and language changes requested. Age bands and save/tier details still need refinement. Approval of this structure does not mean the v0.10 runtime has changed.

## Next work and retained constraints

Wireframe palette approved 2026-12-22: warm cream `#FFF8EE`, deep teal `#176B63`, dark ink `#243447`, soft peach `#F2AA91`, lavender `#DCD6F7` and sunshine yellow `#F4C95D`. Use teal for primary actions/selected navigation, dark text on light surfaces, accents on profile symbols/cover placeholders and restrained cream reading pages. Pair white text with teal buttons and dark ink with pastels; keep theme-aware dark counterparts. This palette is applied to the design preview; Android theming is not yet changed.

**UI is the next discussion**, one flow at a time: profile/age setup, creation/import/save, bookshelf/navigation and tier presentation before implementing the redesign. Provider eligibility, wallet ownership and secure backend choices remain separate decisions; do not fabricate prices/credit packages.

Retain Android 16+ (API 36), arm64, 8 GB target; GitHub CI-only builds/lint/Android tests and no Android SDK/tooling/Gradle execution on the laptop. Keep exact build/artifact evidence. User reports overall features working; this is not an itemized safety/voice/offline/reliability benchmark. Stable signing, backup/export, full reader/profile details, Hindi/Marathi and curated content remain pending.
