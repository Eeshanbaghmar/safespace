# SafeSpace - Encrypted Vault & Isolated Work Profile

**SafeSpace** is an Android cybersecurity project designed to provide an encrypted vault with zero-knowledge dual-slot architecture (Real and Decoy PINs), restart-surviving brute-force protection, size-bucketed file encryption, and an isolated managed Work Profile.

---

## Technical Stack & Architecture

- **Language**: Kotlin
- **UI Toolkit**: Jetpack Compose + Material 3 Design
- **Architecture**: MVVM + Coroutines & StateFlow
- **Minimum SDK**: 29 (Android 10+)
- **Target SDK**: 36 (Android 16)
- **Cryptography**: AES-256-GCM, Android KeyStore, Bouncy Castle Argon2id
- **Security Declarations**: `android:allowBackup="false"`, `FLAG_SECURE` window protection

---

## Cryptographic Design & Key Hierarchy

### 1. Key Derivation Function (Argon2id)
- User PINs (minimum 6 digits) are never saved to disk or SharedPreferences.
- Key derivation uses **Argon2id** (`org.bouncycastle.crypto.generators.Argon2BytesGenerator`) with:
  - Iterations: 3
  - Memory: 64 MB (65,536 KB)
  - Parallelism: 4
  - Salt: 16-byte cryptographically random salt (`SecureRandom`)
  - Output Key: 256 bits (32 bytes)

### 2. Hardware Master Key Wrapping
- An AES-256-GCM Master Key is generated and stored in the hardware-backed **Android KeyStore** (`AndroidKeyStore`).
- KeyStore keys are non-exportable and protected by hardware security modules (HSM / TEE / StrongBox where available).

### 3. Double Envelope Vault Data Keys
- Each slot generates an independent 256-bit AES Vault Data Key (`K_data`).
- The Vault Data Key is double-encapsulated:
  1. Inner Encryption: `AES-256-GCM(K_pin, K_data + SlotType + MagicHeader)`
  2. Outer Encryption: `AES-256-GCM(MasterKeystoreKey, InnerCiphertext + PinIV)`
- Envelope payload structure: `E_keystore(E_pin(K_data))`

---

## Dual Vault Slot Architecture (Real & Decoy)

1. **Randomized Order**: Vault initialization always creates two slot envelopes (`Slot 0` and `Slot 1`) in random order.
2. **Dummy Slot Fallback**: If no Decoy PIN is configured during setup, a second slot is still created using a random dummy key and un-unlockable PIN.
3. **Zero-Knowledge Metadata**:
   - Both `REAL` and `DECOY` slots encrypt exactly 65 bytes of inner plaintext (`32 bytes K_data + 1 byte SlotType + 32 bytes MagicHeader`).
   - Encrypted payloads have identical byte lengths (97 bytes) and identical Base64 string lengths (132 chars).
   - Unencrypted file metadata reveals zero structural or length difference between Real and Decoy slots.
4. **Trial Unlock**: Unlock attempts execute identical trial decryption routines across `Slot 0` and `Slot 1`. Neither timing nor unencrypted metadata leaks which slot is real or decoy.

---

## Size Bucketing & File Encryption

1. **Random Disk Naming**: Stored files are named with random UUIDs (`<uuid>.enc`) on disk. Original filenames and MIME types are encrypted inside the per-slot `index.enc`.
2. **Size Bucketing / Padding**: To prevent size side-channel analysis, plaintext payloads are prefixed with a 4-byte original size header and padded with random bytes to size bucket tiers:
   - Tier 1: 64 KB
   - Tier 2: 512 KB
   - Tier 3: 4 MB
   - Tier 4+: Nearest 4 MB increment
3. **Fresh IVs**: Every file encryption generates a fresh 12-byte random IV (`SecureRandom`).
4. **Zero Temporary Files**: Images and notes are decrypted into memory and rendered directly in Compose buffers; no unencrypted temporary files are written to disk.

---

## Brute-Force Lockout & Intruder Log

1. **Restart-Surviving Lockout**: Failed attempt counts and lockout timers are saved to disk (`vault_attempts.json`). Force-closing or restarting the app does not bypass or reset lockout delays.
2. **Exponential Backoff Tiers**:
   - 1 - 2 failed attempts: 0s delay
   - 3 failed attempts: 3s lockout
   - 4 failed attempts: 10s lockout
   - 5 failed attempts: 30s lockout
   - 6+ failed attempts: `min(60s * 2^(attempts - 6), 900s)` lockout
3. **Privacy-Preserving Intruder Log**:
   - Logs **only** epoch timestamps and attempt numbers. Zero PINs, candidate strings, or file names are logged.
   - Intruder logs are encrypted with the `REAL` vault data key and displayed **exclusively** inside the REAL vault. The Decoy vault contains no intruder log interface.

---

## Isolated Work Profile

- **Device Admin Receiver**: `SafeSpaceDeviceAdminReceiver` subclasses `DeviceAdminReceiver` to manage the profile container.
- **Provisioning Check**: Queries `DevicePolicyManager.isProvisioningAllowed(ACTION_PROVISION_MANAGED_PROFILE)` before setup.
- **Profile Owner Capabilities**:
  - System App Enablement: `DevicePolicyManager.enableSystemApp()`
  - App Hiding / Visibility Toggle: `DevicePolicyManager.setApplicationHidden()`
  - Profile Lock: `DevicePolicyManager.lockNow()`
  - Profile Removal: `DevicePolicyManager.wipeData(0)` after explicit warning.

---

## Threat Model Analysis

| Threat | Mitigation Strategy |
| :--- | :--- |
| **Coercion / Duress Attacks** | Decoy Vault slot architecture. Opening decoy PIN displays a separate, clean vault with zero proof of real vault existence. |
| **Offline Disk Extraction** | AES-256-GCM encryption, hardware-backed KeyStore master key, and Argon2id memory-hard key derivation. |
| **Side-Channel File Size Analysis** | Size bucketing with random byte padding tiers (64KB, 512KB, 4MB...). |
| **Brute-Force PIN Recovery** | Restart-surviving exponential lockout delays (persisted to disk) and Argon2id memory-hard hashing. |
| **Screen Scraping & Task Switcher** | `FLAG_SECURE` obscures app content in recents switcher and blocks screenshot capture. |
| **Residual Temp File Recovery** | Stream-buffered in-memory processing (zero temporary unencrypted files written to disk). |

---

## Honest Android Platform Limitations

1. **Forgotten PIN Data Loss**: Because PINs are never stored and Argon2id keys cannot be reversed, forgetting a PIN results in permanent data loss. SafeSpace cannot recover lost PINs.
2. **Original File Deletion**: Android's scoped storage model prevents non-rooted apps from silently deleting original files from device gallery/downloads without user interaction. SafeSpace prompts the user with an explicit reminder dialog after every import.
3. **Non-System APK Installation in Work Profile**: Installing non-system third-party APKs into a managed profile requires standard user-confirmed package installer intents or Google Play Store inside the profile. Hidden APIs and root are avoided per official Android security policies.
4. **Kernel Root Compromise**: If the underlying Android OS kernel is rooted or compromised by malware, an attacker with kernel privileges could inspect memory keys while the vault is active.

---

## Testing & Verification

Run the automated test suite:
```bash
./gradlew testDebugUnitTest
```
Build the debug APK:
```bash
./gradlew assembleDebug
```
