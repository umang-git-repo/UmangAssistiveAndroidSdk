# UMANG Assistive Android SDK 1.3.6 — security changes

Ref: CERT-In CERTIn-78822526 (DigiLocker Android 9.5.2, integrated UMANG SDK).

This build was prepared from source only. It has been syntax-checked and the new
`BridgeOriginGuard` logic unit-tested off-device, but it has NOT been compiled with
the Android toolchain or run on a device. Build it and run the regression pass in
section 3 before publishing.

## 1. Changed in this build (client-side, no API contract change)

| Area | Change | Files |
|---|---|---|
| HTTP logging (finding 3) | `HttpLoggingInterceptor` (BODY level, all build types) removed, dependency dropped | `data/api/APIClient.java`, `umangWebView/build.gradle` |
| Logcat (finding 3) | 172 direct `android.util.Log` calls and 56 `printStackTrace()` calls routed through `LogUtil`, silent unless `BuildConfig.DEBUG` | 21 files |
| Logcat (finding 3) | Timber `DebugTree` planted in debug builds only, once (was planted on every activity start in all builds) | `utils/AppLogger.java` |
| Logcat (finding 3) | Session token no longer logged (`MyValueIs`) | `data/model/common/CommonParams.java` |
| Logcat (finding 3) | Uploaded document bytes no longer printed to stdout (4 places) | `ui/UmangWebActivity.java` |
| JS bridge (finding 4) | All 83 `@JavascriptInterface` methods check the page origin before doing anything | `callbacks/*.java`, `utils/BridgeOriginGuard.java`, `ui/UmangWebActivity.java` |
| JS bridge (finding 4) | Callback names from sites outside UMANG's own hosts must be plain function references; UMANG-hosted pages are unchanged | `callbacks/*.java` |
| JS bridge (finding 4) | `openBrowser` / `openWebView` / `openWebViewFeedback` refuse `file:`, `content:`, `javascript:`, `data:` and `intent:` links; web and ordinary app links work as before | `callbacks/CommonInterface.java` |
| TLS | Certificate errors always cancel; the "continue anyway" dialog is removed | `ui/UmangWebActivity.java` |
| Source hygiene | Old API key in a comment removed | `data/api/APIInterface.java` |
| Sample app | Partner tenant tokens removed from source; read from the untracked `demo-urls.properties` | `app/` |
| Repository | Prebuilt `app/libs/UmangAssistiveSdk.aar` deleted (unused, contains the old code and keys) | `app/libs/` |
| Publishing | Sources jar no longer published; version 1.3.6 (code 44) | `umangWebView/build.gradle` |

## 2. Embedded credentials (findings 1 and 2)

**Finding 1: removed from the SDK.** The SDK no longer calls `apigw.umangapp.in`, so
the gateway Bearer token, `x-api-key`, both request-signing salts and the RSA key
pair are gone, together with `APIClient`, `APIInterface`, `WsCoreApiInterceptor`,
`EncryptionDecryptionHelper` and `RdDeviceRequest`.

| Feature that used them | Now |
|---|---|
| RD device picker (`JPDeviceSelectActivity`) | Reads `umangWebView/src/main/assets/rd_device_list.json`, bundled with the SDK |
| `logoutUser()` | Clears web storage and stored tokens on the device; no server call |

`rd_device_list.json` ships EMPTY. Before release, paste the current device list
into it in the shape the biolist API returned: `{"pd":{"deviceList":[ ... ]}}`.
Until then the picker shows "Biometric device list is not available."

The removed values were public (old APKs, repository history, the assistive web
bundle) and still work on the server until the gateway credential is revoked or
narrowed. Removing them from the SDK does not change that.

**Finding 2: removed from the SDK.** The `AESUtil` class, its fixed AES key and the
all-zero IV are deleted. `getEncryptedMobileNumber()` is kept as a bridge method so
existing pages do not break, but it always returns an empty string. For the Bank of
India tenant this means the silent sign-in no longer happens and the user signs in
with OTP on the existing register/login screen.

The old key is public and the `lgboi` sign-in on the server still accepts values made
with it until the server side is switched off or changed. Removing the key from the
SDK does not change that.

## 3. Regression pass required before release

1. Build `:umangWebView:assembleRelease` and the sample app.
2. Run with the library in debug and filter logcat on `BridgeOriginGuard`: every
   "Bridge call blocked" line names the host that was refused. Walk through each
   onboarded service (DigiLocker, BOI, Spice Money, RNFI flows; Jeevan Pramaan;
   document upload; downloads; location; barcode; date picker).
3. Bridge allow-list (`BridgeOriginGuard`): UMANG's own hosts (`umang.gov.in`
   and sub-domains, `umangapp.in`, `web.umangapp.in`) get every method. Ten named
   sites in `PARTNER_HOSTS` get the device-capability methods only, matched by
   exact host. google.com and google.co.in were deliberately left out: they serve
   other people's content, and the list is not needed for a site to open in the
   WebView. If the debug log shows a legitimate host being blocked, add that
   exact host.
4. The department web apps themselves were not reviewed, so walk through each
   service that uploads documents, takes photos, scans, downloads or uses
   location, and confirm it still works from its UMANG-hosted page.
5. Callback names: pages on UMANG's own hosts may pass any callback, as before.
   Only the ten outside sites in `PARTNER_HOSTS` must pass plain function names.
6. Release build: run a full session and confirm `adb logcat` shows no SDK output.
