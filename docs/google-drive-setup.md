# Google Drive setup

The APK implements consented Drive app-data snapshots, automatic foreground saves, manual Save to Drive, backup preview/reload and local Undo last reload. It still needs a Google Cloud project/Android OAuth registration before an actual account can connect. No project was supplied earlier; no Google account access is claimed by CI. [Behavior and limits](marathi-drive.md).

## 1. Establish stable CI signing

**2026-12-23: stable CI signing is now configured with explicit user approval.** The already-authenticated repository-owner account supplied the two signing secrets through the prepared helper; a private backup is at `~/.local/share/storyshelf-signing`. Keep its contents private and outside Git. Preserve this key for future builds; do not generate a replacement. The public certificate SHA-1 is **`EE:20:7C:AB:85:39:8A:8E:52:16:76:B8:1D:7E:7C:5E:35:75:41:F5`**. It was verified against the actual signed [v0.13 APK-31 artifact](https://github.com/ConfluxData/kiddo-apps/actions/runs/51323194633/artifacts/17659691720), not only the local key. Google Cloud registration is still required.

The earlier active GitHub credential was read-only and returned HTTP 403; the alternate existing account has repo admin/secrets access. The instructions below describe first-time setup for another environment. Do not paste any private key/password/token into chat.

If you already have a signing key, preserve it rather than creating a replacement. Configure these two repository secrets together:

- `STORYSHELF_KEYSTORE_BASE64`: Base64 of the private PKCS12 keystore, alias `storyshelf`.
- `STORYSHELF_KEYSTORE_PASSWORD`: matching store/key password.

For a first key, the reviewable helper `tools/configure-ci-signing.py` uses standard Java keytool and GitHub CLI, not Android SDK/Studio/Gradle. It refuses existing signing secrets/backup files and Git-tracked backup directories. Run it only after the credential has repository-secrets access, with a private backup directory outside Git:

```sh
python3 tools/configure-ci-signing.py --backup-dir "$HOME/.local/share/storyshelf-signing"
gh workflow run android.yml --repo ConfluxData/kiddo-apps
```

Keep the key/password backup private and outside Git. The helper completed on 2026-12-23 after explicit user approval; do not rerun it to rotate this key. It does not print secret values. All Android compilation/signing and public certificate inspection occur on CI.

Download `signing-certificate.txt` from the **new successful CI APK artifact**. Copy the **Signer #1 certificate SHA-1 digest**. A fingerprint is public identity metadata, not a password. If secrets are absent the build uses an ephemeral test key; every rebuild then changes the OAuth registration fingerprint. Do not use that for a durable setup.

The v0.11 private signing key is unavailable. Stable signing starts a new key lineage; it cannot make an incompatible old APK accept an upgrade. Do not uninstall an app containing wanted local stories to bypass a signature conflict.

For a **temporary test of the exact v0.12 APK** built in [51134985277](https://github.com/ConfluxData/kiddo-apps/actions/runs/51134985277), its public SHA-1 is `B9:C3:B9:02:C4:DB:71:B9:79:16:D3:4E:64:B5:F6:9B:DC:78:96:DA`. You can register that fingerprint for this APK, but future ephemeral builds need a new registration. The artifact includes public signing-certificate.txt; stable signing remains the durable approach.

## 2. Configure Google Cloud

Use your developer/parent Google account in [Google Cloud Console](https://console.cloud.google.com/):

1. Create/select your project and enable **Google Drive API**. [Enable API instructions](https://developers.google.com/workspace/guides/enable-apis). Do not enable Gemini or create a service account/API key for this feature.
2. In **Google Auth Platform → Branding**, enter StoryShelf branding, your support/developer contact and any required homepage/privacy information.
3. Set the development audience to **External / Testing**, and add the Google account you will use on the phone as a test user. A restricted Workspace project may require its administrator.
4. In Data Access, allow only `https://www.googleapis.com/auth/drive.appdata`. This is hidden storage for this app, not access to all Drive files.
5. In **Clients → Create client → Android**, register:
   - Package for v0.13 **StoryShelf Next**: `com.confluxdata.storyshelf`.
   - SHA-1: the stable CI certificate fingerprint from step 1.
   - Client name: StoryShelf Android test.
6. Save the project/client configuration. No client secret, service-account key or Google API key belongs in this APK or repository. This native-only access-token flow does not request a server authorization code and does not need a backend/web client ID.
7. Historical v0.12 `com.confluxdata.storyshelf.debug` and its old ephemeral certificate need a separate matching Android client if you want to connect that old app. The v0.13 test build deliberately uses `com.confluxdata.storyshelf` and the label **StoryShelf Next** to install alongside it without deleting wanted local stories. Their libraries are separate; no automatic transfer is claimed. Any different package/certificate needs its own registration.

Primary references: [Android authorization setup](https://developer.android.com/identity/authorization), [Android OAuth credentials](https://developers.google.com/workspace/guides/create-credentials#android), [Drive app-data scope](https://developers.google.com/workspace/drive/api/guides/appdata).

## 3. Connect on the phone

1. Install the APK matching the registered package/certificate; Google Play services and the Drive/API account must be available.
2. Open **Settings → Storage & Google Drive → Connect Google Drive**. Pick the account and grant the requested app-data access.
3. If Drive already has snapshots, choose **Reload from Drive** or explicitly save this device as a new version. No cloud/local data is silently overwritten.
4. For reload, choose a snapshot, review counts and confirm replacement. **Undo last reload** retains the previous local copy. On a fresh installation, Settings is accessible before creating a profile so cloud profiles can be restored.
5. New story/settings changes are saved locally immediately and snapshotted while the app is open, at most one automatic attempt per minute. **Save to Drive now** is explicit. Offline/denied/revoked/failed requests retain local data and show pending/error state.
6. **Disconnect · keep local library** stops this device's saves and forgets its in-memory token. For full permission revocation, use your Google account's third-party access controls. Existing snapshots are not deleted by this button.

## Troubleshooting

- **Developer error / setup needed:** check exact package and SHA-1, stable signing, enabled Drive API, project/client association, consent audience/test user and Google Play services.
- **Permission/HTTP 403:** verify grant, Drive API enablement, Google account/Workspace policy and available Drive quota.
- **Expired/revoked:** reconnect. Tokens are not stored in the library; Google authorization may need a new consent step.
- **Offline:** read/generate/save locally; retry Drive when online with the app open.
- **No backups:** check the selected Google account, registered app/project and current grant. Snapshots live in hidden app data and are intentionally absent from normal Drive folder browsing.
- **Another device changed Drive:** select/review a version or explicitly save this device as a separate new snapshot. No merge/deletion propagation is implemented.
- **Restore interrupted:** use Retry opening library to finish the durable pending restore; the previous local snapshot remains available for undo.

## Validation status

Actual Google account consent/denial/cancellation/revocation, quota/network failures, cross-device restore/conflicts, restart/interrupted restore and stable-key upgrade checks are **NOT RUN** until performed on the phone. CI validates compilation and deterministic snapshot/migration/guard policies, not a live account connection. Snapshot retention is not unlimited: versions consume your Drive quota, and Google account/app-data removal can delete them.
