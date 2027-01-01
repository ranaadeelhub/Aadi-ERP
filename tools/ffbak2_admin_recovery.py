#!/usr/bin/env python3
"""
BATVIO FFBAK2 — Standalone Admin Recovery & Key Management Utility.

SECURITY INVARIANTS:
- Read-only against original .ffbak backup files (never modifies/overwrites them).
- Never stores per-user or per-export keys. Only versioned admin RSA keypairs are used.
- Private keys are stored strictly encrypted on disk (PKCS#8 PEM with mode 0600) and
  MUST NEVER be added to the Android APK, source code, GitHub, Firebase, or user devices.
- Uses ONLY standard audited cryptographic primitives from `cryptography`:
  RSA-OAEP (SHA-256 / MGF1-SHA-256) and AES-256-GCM with full header AAD.
- Requires explicit authorization metadata (--ticket and --reason) and appends a
  privacy-safe audit entry (no financial contents or passphrases logged).

Install dependency:
    pip install cryptography
"""

from __future__ import annotations

import argparse
import base64
import datetime as dt
import getpass
import hashlib
import json
import os
import re
import stat
import sys
from pathlib import Path
from typing import Any

try:
    from cryptography.exceptions import InvalidTag
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.asymmetric import padding, rsa
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
except ImportError as exc:  # pragma: no cover
    print("Missing dependency: cryptography. Install with: pip install cryptography", file=sys.stderr)
    raise SystemExit(2) from exc

FORMAT_PREFIX = "FFBAK2"
FORMAT_VERSION = 2
DATA_ALG = "AES-256-GCM"
USER_WRAP_KDF = "PBKDF2WithHmacSHA256"
ADMIN_WRAP_ALG = "RSA-OAEP-256"
MIN_RSA_BITS = 2048
MIN_KDF_ITERATIONS = 100_000
MAX_KDF_ITERATIONS = 2_000_000
DEK_BYTES = 32
SALT_BYTES = 16


def _strip_invisible(text: str) -> str:
    for ch in ("\ufeff", "\u200b", "\u200c", "\u200d", "\u2060", "\x00"):
        text = text.replace(ch, "")
    return text


def _decode_b64(raw: str) -> bytes:
    cleaned = re.sub(r"\s+", "", _strip_invisible(raw)).replace("-", "+").replace("_", "/")
    rem = len(cleaned) % 4
    if rem == 1:
        raise ValueError("Truncated Base64 data.")
    if rem == 2:
        cleaned += "=="
    elif rem == 3:
        cleaned += "="
    return base64.b64decode(cleaned, validate=True)


def _unwrap_payload(raw: str) -> str:
    cleaned = _strip_invisible(raw).strip().strip('"\'')
    if cleaned.upper().startswith((f"{FORMAT_PREFIX}:", "FFBAK1:")):
        return cleaned
    try:
        decoded = _strip_invisible(_decode_b64(cleaned).decode("utf-8")).strip().strip('"\'')
        if decoded.upper().startswith((f"{FORMAT_PREFIX}:", "FFBAK1:")):
            return decoded
    except Exception:
        pass
    return cleaned


def _write_private_file(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fd = os.open(str(path), os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    try:
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
    except Exception:
        try:
            path.unlink()
        except OSError:
            pass
        raise
    try:
        os.chmod(path, stat.S_IRUSR | stat.S_IWUSR)
    except OSError:
        pass


def parse_ffbak2(raw_bytes: bytes) -> tuple[dict[str, Any], bytes, bytes]:
    """Parse and strictly validate an FFBAK2 envelope while preserving exact headerBytes."""
    raw_text = raw_bytes.decode("utf-8", errors="strict")
    payload = _unwrap_payload(raw_text)
    parts = [p.strip() for p in payload.split(":")]
    if len(parts) != 3 or parts[0].upper() != FORMAT_PREFIX:
        raise ValueError(f"Expected FFBAK2:<header>:<ciphertext>, found {len(parts)} parts.")

    header_bytes = _decode_b64(parts[1])
    cipher_bytes = _decode_b64(parts[2])
    if len(cipher_bytes) < 16:
        raise ValueError("Ciphertext is truncated (missing 16-byte GCM authentication tag).")

    header = json.loads(header_bytes.decode("utf-8"))
    if not isinstance(header, dict):
        raise ValueError("Backup header must be a JSON object.")
    if header.get("v") != FORMAT_VERSION or header.get("format") != FORMAT_PREFIX:
        raise ValueError(f"Unsupported FFBAK2 header version: {header.get('v')} / {header.get('format')}")
    if not str(header.get("userId", "")).strip():
        raise ValueError("Backup header is missing userId.")
    if header.get("alg") != DATA_ALG:
        raise ValueError(f"Unsupported data algorithm: {header.get('alg')}")

    data_iv = _decode_b64(str(header.get("dataIv", "")))
    if not (12 <= len(data_iv) <= 16):
        raise ValueError(f"Invalid data IV length: {len(data_iv)}")

    user_wrap = header.get("userWrap")
    if not isinstance(user_wrap, dict):
        raise ValueError("Backup header is missing userWrap.")
    if user_wrap.get("alg") != DATA_ALG or user_wrap.get("kdf") != USER_WRAP_KDF:
        raise ValueError("Unsupported userWrap algorithm or KDF.")
    iters = int(user_wrap.get("iterations", -1))
    if not (MIN_KDF_ITERATIONS <= iters <= MAX_KDF_ITERATIONS):
        raise ValueError(f"Invalid PBKDF2 iteration count: {iters}")
    if len(_decode_b64(str(user_wrap.get("salt", "")))) != SALT_BYTES:
        raise ValueError("Invalid userWrap salt length.")
    if not (12 <= len(_decode_b64(str(user_wrap.get("iv", "")))) <= 16):
        raise ValueError("Invalid userWrap IV length.")
    if len(_decode_b64(str(user_wrap.get("wrappedDek", "")))) != DEK_BYTES + 16:
        raise ValueError("Invalid userWrap wrappedDek length.")

    admin_wrap = header.get("adminWrap")
    if admin_wrap is not None:
        if not isinstance(admin_wrap, dict):
            raise ValueError("adminWrap must be a JSON object.")
        if admin_wrap.get("alg") != ADMIN_WRAP_ALG:
            raise ValueError(f"Unsupported adminWrap algorithm: {admin_wrap.get('alg')}")
        if not str(admin_wrap.get("keyVersion", "")).strip():
            raise ValueError("adminWrap is missing keyVersion.")
        if len(_decode_b64(str(admin_wrap.get("wrappedDek", "")))) < MIN_RSA_BITS // 8:
            raise ValueError("adminWrap wrappedDek is shorter than minimum RSA modulus size.")

    return header, header_bytes, cipher_bytes


def decrypt_with_private_key(
    raw_bytes: bytes,
    private_key: rsa.RSAPrivateKey,
    expected_key_version: str | None = None,
) -> tuple[dict[str, Any], str]:
    header, header_bytes, cipher_bytes = parse_ffbak2(raw_bytes)
    admin_wrap = header.get("adminWrap")
    if not isinstance(admin_wrap, dict):
        raise ValueError("This FFBAK2 backup does not contain an admin recovery key envelope.")

    key_version = str(admin_wrap["keyVersion"]).strip()
    if expected_key_version and key_version != expected_key_version:
        raise ValueError(f"Key version mismatch: backup requires '{key_version}', provided '{expected_key_version}'.")

    if private_key.key_size < MIN_RSA_BITS:
        raise ValueError(f"RSA private key must be at least {MIN_RSA_BITS} bits (got {private_key.key_size}).")

    wrapped_dek = _decode_b64(str(admin_wrap["wrappedDek"]))
    try:
        dek = private_key.decrypt(
            wrapped_dek,
            padding.OAEP(
                mgf=padding.MGF1(algorithm=hashes.SHA256()),
                algorithm=hashes.SHA256(),
                label=None,
            ),
        )
    except Exception as exc:
        raise ValueError("Invalid admin private key or corrupted admin key envelope.") from exc

    if len(dek) != DEK_BYTES:
        raise ValueError(f"Unwrapped DEK has unexpected length ({len(dek)} bytes).")

    data_iv = _decode_b64(str(header["dataIv"]))
    try:
        plaintext_bytes = AESGCM(dek).decrypt(data_iv, cipher_bytes, header_bytes)
    except InvalidTag as exc:
        raise ValueError("Backup tampering detected: AES-256-GCM header/ciphertext authentication failed.") from exc

    plaintext = plaintext_bytes.decode("utf-8")
    validate_batvio_json(plaintext)
    return header, plaintext


def validate_batvio_json(plaintext: str) -> dict[str, Any]:
    obj = json.loads(plaintext)
    if not isinstance(obj, dict):
        raise ValueError("Recovered payload is not a JSON object.")
    has_scope = obj.get("backupScope") in ("UNIFIED_AADI_ERP", "PERSONAL", "BUSINESS")
    has_records = any(k in obj for k in ("personal", "business", "accounts", "transactions", "ledgerEntries"))
    if not (has_scope or has_records):
        raise ValueError("Recovered JSON does not match a valid BATVIO backup schema.")
    return obj


def append_audit_log(
    audit_path: Path,
    *,
    operator: str,
    user_id: str,
    key_version: str,
    ticket: str,
    reason: str,
    backup_sha256: str,
    outcome: str,
) -> None:
    """Append a privacy-safe audit record (never logs financial records or passphrases)."""
    entry = {
        "timestampUtc": dt.datetime.now(dt.timezone.utc).isoformat(),
        "operator": operator,
        "userId": user_id,
        "keyVersion": key_version,
        "ticket": ticket,
        "reason": reason,
        "backupSha256": backup_sha256,
        "outcome": outcome,
    }
    audit_path.parent.mkdir(parents=True, exist_ok=True)
    with audit_path.open("a", encoding="utf-8") as handle:
        handle.write(json.dumps(entry, sort_keys=True) + "\n")
    try:
        os.chmod(audit_path, stat.S_IRUSR | stat.S_IWUSR)
    except OSError:
        pass


def load_private_key_for_version(keys_dir: Path, key_version: str, password: bytes | None) -> rsa.RSAPrivateKey:
    if not re.fullmatch(r"[A-Za-z0-9._-]+", key_version):
        raise ValueError(f"Unsafe keyVersion identifier: {key_version!r}")
    key_path = (keys_dir / f"admin_private_{key_version}.pem").resolve()
    base = keys_dir.resolve()
    if not str(key_path).startswith(str(base) + os.sep):
        raise ValueError("Resolved private key path escapes keys directory.")
    if not key_path.is_file():
        raise FileNotFoundError(f"Private key for version '{key_version}' not found at {key_path}")
    loaded = serialization.load_pem_private_key(key_path.read_bytes(), password=password)
    if not isinstance(loaded, rsa.RSAPrivateKey):
        raise ValueError("Loaded private key is not an RSA private key.")
    return loaded


def cmd_generate_keypair(args: argparse.Namespace) -> int:
    key_version = args.key_version.strip()
    if not re.fullmatch(r"[A-Za-z0-9._-]+", key_version):
        print("Error: key-version must contain only letters, numbers, '.', '_', or '-'.", file=sys.stderr)
        return 1
    if args.bits < 3072:
        print("Warning: RSA 3072 or 4096 bits is recommended for long-term backup escrow.", file=sys.stderr)
    if args.bits < MIN_RSA_BITS:
        print(f"Error: RSA modulus must be at least {MIN_RSA_BITS} bits.", file=sys.stderr)
        return 1

    out_dir = Path(args.out_dir)
    priv_path = out_dir / f"admin_private_{key_version}.pem"
    pub_path = out_dir / f"admin_public_{key_version}.pem"
    if priv_path.exists() or pub_path.exists():
        print(f"Error: Key files for version '{key_version}' already exist in {out_dir}. Refusing to overwrite.", file=sys.stderr)
        return 1

    pw1 = getpass.getpass(f"Set passphrase to encrypt admin private key ({key_version}): ")
    pw2 = getpass.getpass("Confirm private key passphrase: ")
    if len(pw1) < 12 or pw1 != pw2:
        print("Error: Passphrases must match and be at least 12 characters.", file=sys.stderr)
        return 1

    private_key = rsa.generate_private_key(public_exponent=65537, key_size=args.bits)
    priv_pem = private_key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=serialization.BestAvailableEncryption(pw1.encode("utf-8")),
    )
    pub_der = private_key.public_key().public_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    pub_pem = private_key.public_key().public_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    pub_spki_b64 = base64.b64encode(pub_der).decode("ascii")

    _write_private_file(priv_path, priv_pem)
    pub_path.parent.mkdir(parents=True, exist_ok=True)
    pub_path.write_bytes(pub_pem)

    print(f"\nGenerated RSA-{args.bits} keypair for version '{key_version}':")
    print(f"  PRIVATE KEY (KEEP STRICTLY OFFLINE — NEVER COMMIT OR SHIP): {priv_path}")
    print(f"  PUBLIC KEY  (PEM): {pub_path}")
    print("\nPublic key SPKI Base64 for AdminRecoveryKeyRegistry.registerPublicKey(...):")
    print(pub_spki_b64)
    return 0


def cmd_inspect(args: argparse.Namespace) -> int:
    backup_path = Path(args.backup)
    raw = backup_path.read_bytes()
    header, _, cipher_bytes = parse_ffbak2(raw)
    admin_wrap = header.get("adminWrap")
    user_wrap = header["userWrap"]
    print(f"Format:        {header['format']} (v{header['v']})")
    print(f"User ID:       {header['userId']}")
    print(f"Data Alg:      {header['alg']}")
    print(f"Created At:    {header.get('createdAt', 0)}")
    print(f"User KDF:      {user_wrap['kdf']} ({user_wrap['iterations']} iterations)")
    print(f"Admin Escrow:  {'ENABLED' if admin_wrap else 'NOT PRESENT'}")
    if admin_wrap:
        print(f"Admin Alg:     {admin_wrap['alg']}")
        print(f"Key Version:   {admin_wrap['keyVersion']}")
    print(f"Cipher Bytes:  {len(cipher_bytes)} (includes 16-byte GCM tag)")
    print(f"SHA-256:       {hashlib.sha256(raw).hexdigest()}")
    return 0


def cmd_recover(args: argparse.Namespace) -> int:
    backup_path = Path(args.backup)
    if not args.ticket.strip() or not args.reason.strip():
        print("Error: --ticket and --reason are mandatory for authorized admin recovery.", file=sys.stderr)
        return 1

    raw = backup_path.read_bytes()
    backup_sha = hashlib.sha256(raw).hexdigest()
    header, _, _ = parse_ffbak2(raw)
    admin_wrap = header.get("adminWrap")
    if not admin_wrap:
        print("Error: Backup does not contain an admin recovery key envelope.", file=sys.stderr)
        return 1

    user_id = str(header["userId"])
    key_version = str(admin_wrap["keyVersion"])
    operator = args.operator or os.getenv("USER") or "admin"
    audit_path = Path(args.audit_log)

    if not args.yes:
        print(f"Authorization Check:")
        print(f"  User ID:     {user_id}")
        print(f"  Key Version: {key_version}")
        print(f"  Ticket:      {args.ticket}")
        print(f"  Reason:      {args.reason}")
        confirm = input("Confirm user identity & consent verified? Type YES to continue: ").strip()
        if confirm != "YES":
            append_audit_log(
                audit_path, operator=operator, user_id=user_id, key_version=key_version,
                ticket=args.ticket, reason=args.reason, backup_sha256=backup_sha, outcome="CANCELLED",
            )
            print("Recovery cancelled.")
            return 1

    priv_pw_str = getpass.getpass(f"Enter passphrase for admin private key ({key_version}): ")
    priv_pw = priv_pw_str.encode("utf-8") if priv_pw_str else None
    try:
        private_key = load_private_key_for_version(Path(args.keys_dir), key_version, priv_pw)
        _, plaintext = decrypt_with_private_key(raw, private_key, expected_key_version=key_version)
    except Exception as exc:
        append_audit_log(
            audit_path, operator=operator, user_id=user_id, key_version=key_version,
            ticket=args.ticket, reason=args.reason, backup_sha256=backup_sha, outcome=f"FAILED: {type(exc).__name__}",
        )
        print(f"Recovery failed: {exc}", file=sys.stderr)
        return 2

    out_path = Path(args.out) if args.out else backup_path.with_suffix(".recovered.json")
    if out_path.resolve() == backup_path.resolve():
        print("Error: Output path cannot overwrite the original backup file.", file=sys.stderr)
        return 1
    if out_path.exists():
        print(f"Error: Output file already exists: {out_path}. Specify a new --out path.", file=sys.stderr)
        return 1

    _write_private_file(out_path, plaintext.encode("utf-8"))
    append_audit_log(
        audit_path, operator=operator, user_id=user_id, key_version=key_version,
        ticket=args.ticket, reason=args.reason, backup_sha256=backup_sha, outcome="RECOVERED",
    )
    print(f"Recovery succeeded for user '{user_id}' (keyVersion={key_version}).")
    print(f"Saved validated JSON (mode 0600) to: {out_path}")
    print(f"Audit log updated: {audit_path}")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="BATVIO FFBAK2 Offline Admin Recovery Utility")
    sub = parser.add_subparsers(dest="command", required=True)

    gen = sub.add_parser("generate-keypair", help="Generate a versioned offline RSA keypair")
    gen.add_argument("--key-version", required=True, help="Key version label, e.g. v1, v2")
    gen.add_argument("--bits", type=int, default=3072, help="RSA key size in bits (default: 3072)")
    gen.add_argument("--out-dir", default="./offline_keys", help="Directory for key files")
    gen.set_defaults(func=cmd_generate_keypair)

    ins = sub.add_parser("inspect", help="Inspect FFBAK2 metadata without decrypting")
    ins.add_argument("backup", help="Path to .ffbak file")
    ins.set_defaults(func=cmd_inspect)

    rec = sub.add_parser("recover", help="Decrypt an FFBAK2 backup using the matching admin private key")
    rec.add_argument("backup", help="Path to .ffbak file (read-only)")
    rec.add_argument("--keys-dir", default="./offline_keys", help="Directory containing admin_private_<ver>.pem")
    rec.add_argument("--ticket", required=True, help="Support/authorization ticket ID")
    rec.add_argument("--reason", required=True, help="Documented user-verified recovery reason")
    rec.add_argument("--operator", default="", help="Admin operator identifier")
    rec.add_argument("--audit-log", default="./admin_recovery_audit.jsonl", help="Audit log JSONL path")
    rec.add_argument("--out", default="", help="Output path for recovered JSON (never overwrites original)")
    rec.add_argument("--yes", action="store_true", help="Skip interactive confirmation prompt")
    rec.set_defaults(func=cmd_recover)

    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main())
