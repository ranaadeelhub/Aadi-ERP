# BATVIO FFBAK2 — Admin Recovery, Key Rotation & Security Operations Guide

## 1. Security Model Overview
Every `FFBAK2` backup uses **envelope encryption** with a fresh random 256-bit Data Encryption Key (DEK):

- **Payload encryption:** `AES-256-GCM` (12-byte random IV, 128-bit auth tag).
- **Tamper protection (AAD):** The exact raw header JSON bytes (`v`, `format`, `userId`, `alg`, `createdAt`, `dataIv`, `userWrap`, `adminWrap`) are passed as Additional Authenticated Data to `AES-256-GCM`. Modifying *any* header field or ciphertext byte invalidates the GCM tag.
- **User wrapper:** `PBKDF2WithHmacSHA256` (`100,000` iterations, random 16-byte salt) → `AES-256-GCM` with metadata AAD.
- **Admin wrapper:** `RSA-OAEP` with `SHA-256` and explicit `MGF1(SHA-256)` using a versioned **public key only**.

> **CRITICAL:** The Admin **Private Key** must NEVER be placed in the Android APK, source code, GitHub repository, Firebase client config, or any user device.

---

## 2. Initial Setup (One-Time Offline Key Generation)
Install the standard Python dependency on an **offline / air-gapped or hardware-protected admin machine**:

```bash
pip install cryptography
python3 tools/ffbak2_admin_recovery.py generate-keypair --key-version v1 --bits 3072 --out-dir ./offline_keys
```

1. Store `offline_keys/admin_private_v1.pem` securely offline in **two separate encrypted backups** (e.g., encrypted USB vault / HSM / password manager cold storage).
2. Store the private-key passphrase separately from the `.pem` file (split custody / 2-person rule if multiple admins exist).
3. Copy **only** the printed **SPKI Base64 public key** into `AdminRecoveryKeyRegistry.registerPublicKey(...)` in the Android app:

```kotlin
AdminRecoveryKeyRegistry.registerPublicKey(
    AdminPublicKeySpec(
        keyVersion = "v1",
        publicKeySpkiBase64 = "<PUBLIC_KEY_SPKI_BASE64>",
    ),
    makeActive = true,
)
```

---

## 3. Key Rotation (No Loss of Historical Backups)
1. Generate a new versioned keypair:
   ```bash
   python3 tools/ffbak2_admin_recovery.py generate-keypair --key-version v2 --bits 3072 --out-dir ./offline_keys
   ```
2. Keep `admin_private_v1.pem` archived offline alongside `admin_private_v2.pem`.
3. Register `v2` as the active public key in the Android app (`makeActive = true`). Keep `v1` registered only if you need to inspect old versions client-side.
4. When recovering an older backup, `tools/ffbak2_admin_recovery.py recover` reads `adminWrap.keyVersion` from the header and automatically selects `admin_private_v1.pem` for `v1` backups and `admin_private_v2.pem` for `v2` backups.

---

## 4. Inspecting & Recovering a Backup
```bash
# Read-only metadata inspection (no private key required)
python3 tools/ffbak2_admin_recovery.py inspect path/to/user_backup.ffbak

# Authorized recovery (never modifies original backup, writes mode 0600 output)
python3 tools/ffbak2_admin_recovery.py recover path/to/user_backup.ffbak \
  --keys-dir ./offline_keys \
  --ticket "SUP-1042" \
  --reason "Verified account owner lost backup passphrase" \
  --operator "owner@batvio" \
  --audit-log ./admin_recovery_audit.jsonl \
  --out ./user_backup.recovered.json
```

### Mandatory Authorization & Privacy Policy
- **User consent:** Only perform admin recovery after explicit verified request from the account owner (`userId` in backup header must match verified identity).
- **Least exposure:** Deliver the recovered file over an encrypted channel, advise the user to immediately re-export with a new strong password, and securely erase the temporary `.recovered.json` copy.
- **Audit trail:** Every attempt (recovered, failed, or cancelled) appends a JSONL entry with timestamp, operator, `userId`, `keyVersion`, ticket, reason, SHA-256 of the backup file, and outcome — **never** logging passphrases or financial contents.
- **Git safety:** `.gitignore` blocks `*.pem`, `*.key`, `offline_keys/`, `*.recovered.json`, and `admin_recovery_audit.jsonl`.
