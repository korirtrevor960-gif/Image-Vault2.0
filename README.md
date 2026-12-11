# Image Vault

A native Android app that keeps selected images in a private area inside the app, behind a numeric PIN.
It is fully offline: no account, no server, no cloud, and **no INTERNET permission**.

- Package: `com.imagevault.app`
- Min SDK 26 (Android 8.0), target/compile SDK 35
- Kotlin, Jetpack Compose (Material 3), Room, Coil

## What v1 does

1. **First launch:** create and confirm a 4–8 digit numeric PIN.
2. **Unlock:** enter the PIN on later launches.
3. **Add Images:** pick one or many images with Android's system Photo Picker. No storage permission is requested.
   Each image is copied into the app's private storage; the original in your gallery is untouched.
4. **Gallery:** thumbnail grid loaded from the private copies.
5. **Viewer:** full-screen, pinch-to-zoom, double-tap to reset.
6. **Delete:** only after confirmation; removes the private file and its database row.
7. **Locking:** manual **Lock** button, and automatic lock after 60 seconds in the background.

## Security: read this

- The PIN is an **app-level access gate**. It stops casual access by someone opening the app.
- **Image files are NOT encrypted in v1.** They sit in app-private storage protected by Android's app
  sandbox. Someone with privileged access to the device storage (for example a rooted device) may be able to
  read them. Do not describe this version as encrypted or forensic-grade.
- The PIN is never stored. A random 16-byte salt and a PBKDF2-HMAC-SHA256 hash (210,000 iterations) are stored.
- Android backup and device transfer are disabled for app data.
- The window is marked `FLAG_SECURE`: the recent-apps preview is blank, and **screenshots are blocked** inside the app.
  Set `SECURE_WINDOW` to `false` in `MainActivity.kt` if you prefer to allow screenshots.
- No PIN retry limit or lockout in v1.

## Data-loss warnings

- **There is no PIN recovery.** If you forget the PIN, the only way back in is clearing the app's data,
  which deletes the vault.
- Uninstalling the app deletes the stored images.
- The vault is not a backup. Keep separate copies of irreplaceable originals.

## Planned (not implemented)

- Authenticated file encryption (AES-GCM, keys protected by Android Keystore), including migration of existing plaintext files
- PIN change/reset, retry rate-limiting
- Encrypted export/import

## Build

### GitHub Actions (no Android Studio needed)

Every push to `main` runs `.github/workflows/build.yml`: unit tests, `assembleDebug`, a merged-manifest audit
(fails if `INTERNET` is present or backup is enabled), then uploads the debug APK as the
**image-vault-debug-apk** artifact (Actions tab → latest run → Artifacts).

### Locally

Requires JDK 17 and the Android SDK (platform 35).

```
./gradlew test
./gradlew assembleDebug
```

On Windows use `.\gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`.

### Install on a phone

1. Copy `app-debug.apk` to the phone and open it (allow installs from that source if asked), or
2. Enable USB debugging and run from Android Studio.

## Project layout

```
app/src/main/java/com/imagevault/app/
  MainActivity.kt            window flags, lifecycle observer for auto-lock
  data/                      ImageEntity, ImageDao, VaultDatabase, VaultFileStorage, ImageRepository
  security/                  PinHasher, PinStore, AutoLockPolicy
  ui/                        VaultViewModel, VaultApp, pin/, gallery/, viewer/, theme/
app/src/test/                PIN hashing and auto-lock unit tests
```

## Import consistency

Each import copies to a temporary `.part` file, validates it decodes as an image, renames it into
`filesDir/vault/`, and only then inserts the Room row (the file is removed if the insert fails).
Deletion removes the file first and the row only once the file is gone, so a failure is reported instead of
silently losing track of a file. After each unlock a cleanup pass drops rows with missing files and
removes orphan files.

## Not committed

Keystores, signing properties, `local.properties`, build output and APKs are git-ignored. Use only synthetic
test images in this repository.
