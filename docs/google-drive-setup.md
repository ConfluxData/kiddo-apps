# Google Drive setup — preparation only

User decision, 2026-12-22: prepare instructions while building offline features. No Google Cloud project or Android OAuth client has been supplied. This APK does not request Drive access or upload stories. Local app-private storage remains automatic, without a folder chooser.

## Before connecting a phone

1. Establish stable APK signing in GitHub CI. Current debug signing is generated afresh on each runner; it is unsuitable for a durable Android OAuth registration and may require uninstalling between builds. Keep the signing keystore/passwords in restricted CI secrets, never the public repository. Configure/build/inspect the signing certificate on CI only; do not install Android tooling or run Gradle on the laptop. Signing setup is still pending.
2. In [Google Cloud Console](https://console.cloud.google.com/), select or create the project owned by the parent/developer. Record its project ID. Enable the Google Drive API using the [Workspace API setup guide](https://developers.google.com/workspace/guides/enable-apis).
3. Configure the app branding, support contact, audience, consent screen and development test users in Google Auth Platform. Use the parent's own account for testing. Complete production consent/privacy requirements before distributing publicly.
4. Create an **Android OAuth client** for the actual installed package `com.confluxdata.storyshelf.debug` and the stable signing certificate's SHA-1 fingerprint from CI. A future release package `com.confluxdata.storyshelf` needs its own matching registration. Follow [Google's Android credential instructions](https://developers.google.com/workspace/guides/create-credentials#android). Do not copy a service-account key or client secret into the app.
5. The integration should use Google's [Android authorization flow](https://developer.android.com/identity/authorization), requested only after the parent unlocks Settings and taps Connect Google Drive. It must tolerate denial/revocation/offline operation. Android OAuth client IDs identify an app; they are not a password. Tokens and device credentials stay private and must never enter the ordinary library document or logs.

## Planned storage contract

- Request only `https://www.googleapis.com/auth/drive.appdata` for automatically managed app data, rather than access to the parent's entire Drive. Google's [app-data guide](https://developers.google.com/workspace/drive/api/guides/appdata) describes a hidden folder available only to this app; it is not visible as a normal Drive folder. Explain that during consent. No location chooser.
- Persist the family library, ordinary model/token/reader preferences, groups and reading/listening progress. Keep a working copy on the phone and queue offline changes. PIN verifiers, Google tokens, signing/device keys, device-specific folder grants/private paths, model weights and regenerable audio files stay local.
- First connection must preserve both local and remote libraries. Use versioned snapshots and an explicit restore/merge choice when they differ; never silently replace either copy or exceed three profiles. Editing/translation/restore approval rules must remain enforced.
- Revocation/disconnection preserves the local copy and shows local/pending status. Reconnect checks remote changes before saving. Failed uploads must not erase a local story or claim it was synced. Cross-device deletion/conflict rules require implementation and tests before enabling sync.
- Android uninstall removes local app-private data. Google says users can separately remove this integration's hidden app-data folder from Drive; Drive data is not an unlimited retention guarantee.

## Acceptance before enabling Drive

Real parent consent and denial; offline launch/edit and later save; new-phone restore; conflict resolution; revoked permissions; quota/storage failure; disconnect/reconnect; three-profile restore cap; credentials/PIN/audio/model excluded from uploads; no cloud inference. These checks are **NOT RUN**. Creating the project alone does not implement or validate synchronization.
