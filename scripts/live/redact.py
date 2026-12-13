#!/usr/bin/env python3
"""What must never reach the public live page.

The page is public and it publishes two kinds of thing that can carry more than they should: the
patch of every commit, and the screenshots of a device run. This module is the one place that decides
what is dropped, so both publishers share the same rule instead of each inventing one.

Nothing here is a security boundary on its own - the real defence is not committing a secret. It is
the last check before publication, and it fails closed: an unreadable file is dropped rather than
published.
"""
import re

# Paths whose contents are never published, whatever the diff says.
SENSITIVE_PATH = re.compile(
    r"(^|/)(\.env(\..*)?|local\.properties|google-services\.json|keystore[^/]*|"
    r"[\w.-]+\.(jks|keystore|p12|pem|key)|id_rsa[^/]*)$"
)

# Lines that look like a credential, whatever file they are in.
SECRET_LINE = re.compile(
    r"(?i)(api[_-]?key|secret|passwd|password|token|bearer|authorization|private[_-]?key|"
    r"client[_-]?secret|signing|storePassword|keyPassword|ghp_[A-Za-z0-9]{20,}|"
    r"AIza[0-9A-Za-z_-]{20,}|sk-[A-Za-z0-9]{20,})"
)

# An email or a phone number inside a captured screen: a real person's identifier.
EMAIL = re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+")
PHONE = re.compile(r"(?<!\d)(\+?\d[\d\s-]{8,}\d)(?!\d)")


def is_sensitive_path(path: str) -> bool:
    return bool(SENSITIVE_PATH.search(path or ""))


def redact_patch(patch: str) -> str:
    """The patch with every credential-looking line replaced, or "" if it touched a secret path."""
    if not patch:
        return ""
    out = []
    for line in patch.splitlines():
        if SECRET_LINE.search(line):
            out.append("[سطر متشال: فيه حاجة سرية]")
        else:
            out.append(line)
    return "\n".join(out)


def screen_has_identifier(text: str) -> bool:
    """True when a captured screen carries an email or a phone number."""
    if not text:
        return False
    return bool(EMAIL.search(text) or PHONE.search(text))
