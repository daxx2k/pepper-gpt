# Restored integration packaging

The downloadable restored integration is a sanitized packaging of the restored 2.7.x integration. It is separate from the Gradle development baseline in `Android/PepperGPT`; building that baseline does not reproduce this APK. A complete source-only reproduction of the restored integration is not yet available.

## Public 2.8.1 integration

Work on an isolated copy of the tested integration. Remove credential defaults from `MainActivity`, `ImageGenerationHelper` and `BuildConfig`. Retain runtime SSH configuration and strict host-key verification. Disable Android backup and debugging in the binary manifest and set `BuildConfig` to release.

Use the public asset mappings in `ContextGesture.java`. Include the license and attribution bundled with `pepper_core_anims` and exclude `pepper_private_gestures`. Align and sign the APK with the existing integration certificate. Audit the decompressed archive for credentials, host keys, personal identifiers, private paths and backups. Publish the signed APK and a SHA-256 checksum.

## Legacy 2.7.1 and 2.7.2 betas

`ReleaseSettings.java` supplies optional SSH configuration from runtime preferences. SSH remains disabled until host, user, password and a verified `known_hosts` entry are supplied. Connections require `StrictHostKeyChecking=yes`. Restart the app after changing SSH settings. Native speech, gestures and awareness use QiSDK.

`sanitize-integration.py` takes the path to an already prepared decoded restored integration. It deliberately checks the expected class layout and stops if that baseline differs. It removes legacy OpenAI/OpenWeather defaults from application classes and BuildConfig, removes embedded robot login defaults, adds the runtime settings hook, and disables Android backup and debugging in the existing binary manifest. It changes the manifest version to 2.7.1 / code 90.

Packaging procedure for maintainers:

1. Work on an isolated copy of the restored integration. Never commit or redistribute its unsanitized input.
2. Compile `ReleaseSettings.java` with Java 8 compatibility against Android SDK 28 and the existing JSch API. Convert it with D8, minimum API 23, and include its generated smali in the application DEX.
3. Run `python sanitize-integration.py <decoded-directory>` once on that copy, then rebuild with Apktool 2.11.1.
4. Preserve original resources, ARMv7 native libraries and dependency DEX. Replace only the application DEX and patched manifest, remove obsolete signatures, align and sign using a privately held signing key. Never publish that key.
5. Audit every decompressed APK entry for credential patterns, known legacy/private credential values in UTF8/UTF16, personal identifiers/paths/addresses and private files. Verify the package, version, API level, ABI and signatures. Compare all other ZIP entries with the baseline.
6. Publish the sanitized signed APK and SHA256 checksum as a beta until fresh on-device validation is complete.

The release is signed with the existing integration certificate so compatible installations can be updated. A build signed with a different certificate cannot be updated in place. Back up any needed settings/history before changing installation baselines; uninstalling erases app data. Never force-stop a robot-focused app: first return to the tablet home screen and let QiSDK release robot focus.


The 2.7.2 beta starts from the sanitized 2.7.1 integration. Compile `tools/stable-voice/RealtimeLab.java` against Android SDK 28, the existing OkHttp and Okio dependencies, QiSDK and the restored integration helpers. Convert with D8 at API 23 and merge its generated smali into the application DEX. Apply `tools/patch-realtime-lab.py` to the decoded copy, bump the manifest and BuildConfig to 2.7.2/code 91, then follow the alignment, signing and archive audit steps above. The patch adds a menu entry and ties the experimental session to robot focus, touch and activity pause.


## Public 2.9.0 GPT-Live update

Start from the sanitized public 2.8.8 APK and its decoded application DEX, keeping its release settings hooks and redistributable animations. Compile the Live transport/backend/protocol/timeline/standby helpers, WebSearchProtocol, RealtimeLab, ModelSettings and LiveBackendTools against API 23 and the integration dependencies. Replace only their DEX classes, and retain the original narration, motion, LEDs, camera and feature handlers. Keep the public ContextGesture mappings. Set manifest and BuildConfig to 2.9.0/code112, keep backup/debugging disabled and update the bundled personality JSON. Preserve all other APK payloads, sign with the existing private certificate and audit every decompressed entry and commit metadata before upload.

`tools/build-gpt-live.py` assists with a complete local integration build; its inputs may be private and its output is not automatically sanitized for distribution. The private robot APK must never be uploaded. Source-only reconstruction of the restored app still requires integration tooling/baseline not supplied by the Gradle project. Do not install the Gradle build over the full integration as a substitute.
