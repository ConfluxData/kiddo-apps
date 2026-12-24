# BookBunny product requirements

2026-12-24 first revamp: user approved the library-first preview and requested native implementation. v0.15 opens a populated Explore bookshelf with Ramayana/Mahabharata lanes, Hanuman/Ganapati character collections, animal tales, Story Radio and the same editions available to read. A bounded starter catalog contains **10 distinct stories / 20 English and Marathi editions**, not the proposed 300-title launch catalog. No model setup is needed to browse/read included text; listening still requires a matching installed offline voice. Profiles keep separate saved copies/progress and private stories. [Implementation and validation](bookbunny-first-revamp.md).

2026-12-23 branding decision: the user chose **BookBunny** as the visible app name and requested a small rabbit reading a book with headphones, with a simple friendly mascot feel. v0.14 applies the name/logo to the launcher and app UI; stable package `com.confluxdata.storyshelf`, signing key, library formats, Drive identity and existing model archives remain compatible. This branding change does not select a new catalog, generation model, premium provider or pricing. [Assets and evidence](bookbunny-branding.md).

2026-12-23 implementation update: direct Marathi on the small LLM candidates failed real-output quality checks. User approved optional **on-device Google ML Kit translation with disclosed SDK diagnostics/usage metadata**, a narrow exception to the no-analytics rule. v0.13 drafts/checks English with the existing reusable local model, optionally translates Marathi-script ideas to English and the finished story to Marathi on the phone, then checks again. Device-local consent, explicit Wi-Fi language-pack download, persisted Google attribution, strict UTF-8 and cancellation/size/time bounds are required. No cloud story translation/inference, paid API credits, import translation or general analytics are authorized. Actual CI/phone evidence is tracked in [the investigation](marathi-login-fix.md). Stable signing and exact-package Google OAuth setup replace ephemeral identity; a separate StoryShelf Next package preserves the old app's private library.

Latest direction: **2026-12-22 — profiles, age ranges and free/premium generation**. This supersedes conflicting parent-PIN/manual-approval/offline-only requirements in the starter and earlier discussions. v0.11 implements the [native UI/migration](ui-redesign.md). User then requested Marathi generation and Drive save/reload; **v0.12 adds an experimental local Marathi path and consented Drive snapshots/previewed restore/undo**, with [one-time Google Cloud/OAuth/signing setup](google-drive-setup.md) still required. Premium remains unconfigured; phone/real-account quality/operation checks are NOT RUN.

## Core experience

- Maximum **three profiles**, each with a nickname, **age range**, its own bookshelf, collections/playlists and reading/listening progress. Enforce the cap on creation, future import and restore without silently discarding profiles.
- Age range guides vocabulary, themes, intensity and story length for local and premium generation. Exact ranges and existing-profile migration will be discussed with UI; do not invent fixed bands or collect exact DOB.
- Remove in-app parent mode, onboarding PIN and mandatory human review/approval. Do not replace them with another hidden parent gate.
- v0.11 generated/imported stories enter the selected profile's bookshelf without a separate human-review workflow after bounded content/format checks. Incomplete or flagged results stay unavailable; checks are not a safety guarantee.
- No unrestricted assistant/chat experience, ads, tracking or public sharing added by this decision. Development uses fictional data; no personal child data in logs/Git.

## Language and bringing a story (2026-12-22)

- Use **Bring your story** for the import destination/action, replacing “Paste story.” Pasting remains the initial input method; this does not add file or URL import.
- Generation asks **Create story in** before starting, independently of the language used to describe the idea. Target language choices are English, Hindi and Marathi; actual availability depends on validated model/provider support. Do not silently generate in a different language or move a local request to Premium.
- Import asks for the **story's existing language** before saving. A future language detector may suggest an editable value; uncertain, short, mixed-language or ambiguous results require an explicit choice. Language selection labels the existing text; it does not translate it. The current wireframe uses the explicit-choice path and contains no real language detector.
- Store the selected/confirmed language with each story and retain it through save, reader and narration. Narration uses a matching available offline voice, with a clear missing-voice state; never substitute another language silently.
- Explicit English/Hindi/Marathi import/reading and matching installed offline voices remain available; actual phone voice quality/availability is NOT RUN. v0.13 replaces direct Marathi prompting on failed small models with checked English drafting and explicitly enabled local Google ML Kit translation. Reuse the existing English model; provision the small language pack in Settings over Wi-Fi, with diagnostics disclosure and Google attribution. No startup/generation downloads or import translation. [Actual inference/translation evidence](marathi-login-fix.md) is distinct from physical-phone quality/speed; automated checks do not guarantee linguistic accuracy or semantic safety. Hindi generation remains unavailable.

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

v0.11 reruns the bounded content screen on edits/age changes, invalidates obsolete audio, and preserves old pending drafts off shelves/queues in schema 4. Historical approved stories are retained; no bulk approval. Internal `approved` remains the legacy field name for exact-revision eligibility. See [migration details](ui-redesign.md); this does not establish a semantic safety benchmark.

Story age bands are not legal age verification or consent. Provider suitability, minors' data handling and purchase authorization remain separate design requirements.

## Premium providers and credentials

Checked 2026-12-22:

- **Google Gemini developer API is currently unsuitable for this child-directed app.** Its [additional terms](https://aistudio.google.com/docs/terms#age-requirements) exclude API clients directed toward or likely accessed by under-18s. Google is a requested candidate, not an approved/enabled integration. Removing parent mode, using parent-owned credits or adding a proxy does not remove that restriction.
- **OpenAI is a candidate requiring review.** Its [under-18 API guidance](https://developers.openai.com/api/docs/guides/safety-checks/under-18-api-guidance) requires safeguards and says not to process personal data of under-13s/applicable consent age without zero data retention. Minimize story payloads; do not send real child names/identifiers, exact DOB, full libraries or credentials as ordinary generation context. Age-range prompting alone does not fulfill provider requirements.
- Shared app-funded keys and enforceable credits need a trusted server-side boundary; never ship provider secrets in an APK/Git. See [API key guidance](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety). Backend/account/billing design is still undecided; no infrastructure is created now.
- The earlier no-cloud/no-backend rule is superseded for the **planned explicit premium generation path**. The delivered free implementation stays local. Google Drive consent does not authorize premium model calls or vice versa.

## Retained stories, reader, narration and collections

- Retain title/body import, stable IDs/source, text bounds and literal handling. Do not execute/fetch pasted URLs/markup or trust JSON IDs/eligibility claims. Import itself needs no generator/cloud call; explicit English/Hindi/Marathi language labels are supported. A consented Drive library may subsequently back up saved imported text as ordinary storage.
- Each profile keeps its own bookshelf and named collections/ordered playlists, with shared story references and stable entry IDs/resume. Do not duplicate text/audio for each placement.
- Retain the Kindle-like reader direction: page turns, font controls, themes, chapters and resume. [Family UI](family-ui.md) records the historical delivered subset.
- Retain Narrate with installed offline voices, cached audio, background controls, seek/speed, timer and resume. Missing voice/data must not silently become cloud speech or another language. Premium cloud narration was not requested.
- v0.11 uses exact-revision content eligibility in the new flow; failed screening must not become playable. [Listening](listening-playlists.md) and [paste import](story-import.md) describe historical v0.9/v0.10 gates.

## Storage and settings

- Google Drive remains optional after permission; otherwise library/settings save automatically to app-private data without a location chooser. v0.12 implements hidden app-data immutable snapshots, debounced foreground/manual saves, bounded backup preview/reload and durable local undo/journal. Existing/changed remote data requires an explicit choice; no automatic merge or deletion. [External OAuth/signing setup](google-drive-setup.md) is required before a real account connects. Preserve local data on failures/revocation; no background process-closed save guarantee.
- Stories, profiles/age ranges, ordinary preferences, groups and reading/listening progress follow that policy. Provider credentials/tokens, device grants/private paths, model binaries and regenerable audio remain local/outside ordinary shared settings. A client-edited or Drive-synced premium balance is not an authoritative wallet.
- Retain verified explicit model download/import in Settings, reusable selected on-device model archive and private working copy. No automatic launch/generation downloads. No parent-PIN prerequisite in planned UI; OS file grants still apply.
- Existing local caps: Small 4,096 / Medium **20,480 default** / Large 40,960 maximum output tokens. These are not quality tiers, paid credits or equally sized contexts. Premium request/output limits need separate design.

## Agreed navigation (2026-12-22)

- Bottom navigation: **Bookshelf · Create · Settings**.
- Bookshelf contains **Stories / Playlists**; playlists are ordered references to stories, not a separate global destination. Collections remain inside the bookshelf.
- The active profile dropdown stays at the top; all story/playlist views use that selected profile and its age range.
- Create contains **Generate / Bring your story**, both with language controls; Settings groups the less frequent configuration. Wireframes accepted and implemented in v0.11; current defaults/migration and remaining tier limitations are in [implementation notes](ui-redesign.md).

## Next work and retained constraints

Palette approved 2026-12-22 and applied to wireframes/native v0.11: warm cream `#FFF8EE`, deep teal `#176B63`, dark ink `#243447`, soft peach `#F2AA91`, lavender `#DCD6F7` and sunshine yellow `#F4C95D`. Teal actions/selected navigation, dark text on light surfaces, accented profiles/title covers and cream reading pages; white on teal, dark ink on pastels and dark counterparts.

**Next:** physical-phone validation and UI refinements. Provider eligibility, wallet ownership and secure backend choices remain separate decisions; do not fabricate prices/credit packages or enable unconfigured services.

Retain Android 16+ (API 36), arm64, 8 GB target; GitHub CI-only builds/lint/Android tests and no Android SDK/tooling/Gradle execution on the laptop. Keep exact build/artifact evidence. User reports overall features working; this is not an itemized safety/voice/offline/reliability benchmark. Stable signing, backup/export, full reader/profile details, Hindi/Marathi and curated content remain pending.
