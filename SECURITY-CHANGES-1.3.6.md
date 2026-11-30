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

## 2. NOT fixed in this build — needs a backend change first (findings 1 and 2)

These values are still compiled into the SDK because removing them changes the
contract with `apigw.umangapp.in` and the UMANG web app:

| Value | Location |
|---|---|
| Gateway Bearer token, `x-api-key` | `data/api/WsCoreApiInterceptor.java` lines 34, 39 |
| Request-signing salts (2) | `ui/jeevan_pramaan/EncryptionDecryptionHelper.java` lines 210, 225 |
| RSA key pair, including the PRIVATE key used to decrypt responses | same file, lines 31–35 |
| AES key and all-zero IV for the mobile number | `ui/JwtUtil.java` lines 161, 169, 195 |

Hiding them better (obfuscation, native code, fetching at runtime) does not fix
this: anything the app can read, a person with the app can read. See the ATR
document for the target design and the rotation order.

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
