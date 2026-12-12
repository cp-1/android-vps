# Building

## Requirements

- JDK 21
- Android SDK with platform 36 and build-tools 36
- Android NDK 28.2.13676358 (install with `sdkmanager "ndk;28.2.13676358"`) for the arm64 terminal PTY
- Gradle 8.14.3 (the wrapper is included)
- An arm64 Android device or emulator for testing

`local.properties` must point at the SDK:

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

## Debug build

Debug packages install as **AndroidVPS Preview** with application ID
**com.karuhundeveloper.androidvps.preview**. They do not update the stable app or
share its Debian data. Hosted runners may still use different debug keys between preview builds.

PowerShell:

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Bash:

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The APK is about 74 MB because it bundles proot, its loader, and cloudflared.

## Release build

Create `keystore.properties` in the project root (gitignored):

```properties
storeFile=keystore/release.jks
storePassword=...
keyAlias=androidvps
keyPassword=...
```

Then:

```bash
./gradlew assembleRelease
```

`app/build.gradle.kts` reads `keystore.properties` from the project root. If any of the
four values are missing, the release build is unsigned. CI uses the same values passed as
`ANDROIDVPS_*` environment variables, so the local and CI APKs use the same certificate.
See `.github/workflows/release.yml`.

## Native binaries

The following files must exist:

```
app/src/main/jniLibs/arm64-v8a/libproot.so
app/src/main/jniLibs/arm64-v8a/libproot-loader.so
app/src/main/jniLibs/arm64-v8a/libcloudflared.so
```

They come from [Homedroid](https://github.com/sudiptacmd/homedroid) and
[cloudflared](https://github.com/cloudflare/cloudflared). They are real executables named
`lib*.so` so Android extracts them to `nativeLibraryDir`.

## CI

APK workflows on the integration branch are manual only. **Verify AndroidVPS**
produces a Preview APK, not a stable release. Use **Release** with ref
**integrate/upstream-v0.8.0** only when an actual stable build has been authorized.
On this branch it refuses to build without signing credentials and verifies the
APK ID, increasing versionCode, and the expected certificate (including continuity
with the previous signing fingerprint) before publishing the release. Never replace
or edit an existing stable release artifact. Increase versionName and versionCode
in app/build.gradle.kts for the next release.

### Setup signing fork

If your exact production key already exists, reuse it. Do not regenerate or overwrite
existing signing secrets. Add its **public** certificate SHA-256 as Actions repository
variable **ANDROIDVPS_SIGNER_SHA256**. The other values are Actions **repository secrets**:

| Secret | Value |
| --- | --- |
| KEYSTORE_BASE64 | Base64 of the private keystore |
| KEYSTORE_PASSWORD | Store password |
| KEY_ALIAS | Signing alias |
| KEY_PASSWORD | Signing key password |

If there is **no existing production key or signing setup**, use the one-time helper on
a trusted machine with JDK, Bash, standard utilities, and GitHub CLI. Sign into GitHub
as an owner of **cp-1/android-vps** first, check out this branch, then run:

    bash scripts/setup-fork-signing.sh

The helper stores the new keystore outside the repo, asks for the password privately
on your terminal, never overwrites an existing signing secret, and does not start
an APK build. Keep an encrypted offline copy of the keystore and its password. Do not
post the keystore, base64, or passwords in chat or source control. The public fingerprint
can be shared to check APK compatibility.

For a signed APK, inspect the signature without installing:

    "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk

For existing installs and the device smoke test, see [safe updates](safe-updates.md).

## Project layout

```
app/src/main/java/com/karuhundeveloper/androidvps/
├── core/
│   ├── Paths.kt              storage layout
│   ├── Proot.kt              proot command builder
│   ├── Rootfs.kt             download and unpack Debian
│   ├── Tar.kt                safe tar extractor
│   ├── Proc.kt               process-tree helpers
│   ├── TerminalSession.kt    PTY shell
│   ├── Metrics.kt            CPU/RAM/disk/network sampler
│   ├── Settings.kt           non-secret preferences
│   ├── RuntimeManager.kt     install/discover runtimes
│   └── ServerController.kt   state, services, supervision
├── service/ServerService.kt  foreground service
└── ui/                       Compose screens and components
```
