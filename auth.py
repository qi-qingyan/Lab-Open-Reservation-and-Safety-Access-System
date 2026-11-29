#!/usr/bin/env python3
"""认证与会话：PBKDF2 密码哈希 + HMAC 签名 Cookie。"""

from __future__ import annotations

import base64
import hashlib
import hmac
import os
import secrets
import time
from pathlib import Path

SECRET_FILE = Path(__file__).resolve().parent / "data" / ".secret"
PBKDF2_ROUNDS = 120_000
SESSION_TTL = 8 * 3600


def _secret() -> bytes:
    SECRET_FILE.parent.mkdir(parents=True, exist_ok=True)
    if SECRET_FILE.exists():
        return SECRET_FILE.read_bytes()
    val = secrets.token_bytes(32)
    SECRET_FILE.write_bytes(val)
    try:
        os.chmod(SECRET_FILE, 0o600)
    except OSError:
        pass
    return val


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(16)
    dk = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, PBKDF2_ROUNDS)
    return f"pbkdf2${PBKDF2_ROUNDS}${salt.hex()}${dk.hex()}"


def verify_password(password: str, stored: str) -> bool:
    try:
        algo, rounds, salt_hex, hash_hex = stored.split("$")
        if algo != "pbkdf2":
            return False
        dk = hashlib.pbkdf2_hmac("sha256", password.encode(), bytes.fromhex(salt_hex), int(rounds))
        return hmac.compare_digest(dk.hex(), hash_hex)
    except (ValueError, AttributeError):
        return False


def _sign(payload: str) -> str:
    mac = hmac.new(_secret(), payload.encode(), hashlib.sha256).digest()
    return base64.urlsafe_b64encode(mac).decode().rstrip("=")


def make_session(user_id: int) -> str:
    exp = int(time.time()) + SESSION_TTL
    payload = f"{user_id}.{exp}"
    return f"{payload}.{_sign(payload)}"


def parse_session(cookie: str | None) -> int | None:
    if not cookie:
        return None
    parts = cookie.split(".")
    if len(parts) != 3:
        return None
    uid, exp, sig = parts
    payload = f"{uid}.{exp}"
    if not hmac.compare_digest(_sign(payload), sig):
        return None
    try:
        if int(exp) < time.time():
            return None
        return int(uid)
    except ValueError:
        return None
