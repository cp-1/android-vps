#!/usr/bin/env python3
"""Validate release metadata before publishing AndroidVPS to the fork channel."""
import argparse
import json
import os
from pathlib import Path
import re

PACKAGE = "com.karuhundeveloper.androidvps"
NAME = re.compile(r"androidvps-update-([1-9][0-9]{0,9})\.apk")
TAG = re.compile(r"v[0-9]+\.[0-9]+\.[0-9]+")
FINGERPRINT = re.compile(r"[0-9a-f]{64}")


def normalize_fingerprint(value):
    digest = value.strip().replace(":", "").lower()
    if not FINGERPRINT.fullmatch(digest):
        raise ValueError("Expected a SHA-256 signing certificate fingerprint (64 hex digits).")
    return digest


def apk_metadata(badging, certs, pin):
    match = re.search(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", badging, re.M)
    if not match or match[1] != PACKAGE or not TAG.fullmatch("v" + match[3]):
        raise ValueError("Wrong application ID or invalid stable versionName.")
    code = int(match[2])
    if not 0 < code <= 2_100_000_000:
        raise ValueError("Invalid Android versionCode.")
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)\s*$", certs, re.M)
    if len(signers) != 1 or normalize_fingerprint(signers[0]) != normalize_fingerprint(pin):
        raise ValueError("Signing certificate differs from the permanent fork fingerprint.")
    return code, "v" + match[3]


def previous_stable(releases):
    valid = []
    for release in releases:
        tag = release.get("tag_name", "")
        if release.get("draft") or release.get("prerelease") or not TAG.fullmatch(tag):
            continue
        for item in release.get("assets", []):
            match = NAME.fullmatch(item.get("name", ""))
            if match:
                valid.append((int(match[1]), tag))
    return max(valid, default=(0, ""))


def check_history(code, tag, releases):
    prior_code, prior_tag = previous_stable(releases)
    if any(release.get("tag_name") == tag for release in releases):
        raise ValueError("A release already exists for this tag. Bump versionName and versionCode.")
    if code <= prior_code:
        raise ValueError("versionCode must be higher than the last published fork APK.")
    return prior_tag


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("badging", type=Path)
    parser.add_argument("certs", type=Path)
    parser.add_argument("releases", type=Path)
    opts = parser.parse_args()
    pin = os.environ.get("EXPECTED_SIGNER", "")
    code, tag = apk_metadata(opts.badging.read_text(), opts.certs.read_text(), pin)
    prior_tag = check_history(code, tag, json.loads(opts.releases.read_text()))
    print(f"code={code}")
    print(f"tag={tag}")
    print(f"prior_tag={prior_tag}")
    print(f"signer={normalize_fingerprint(pin)}")


if __name__ == "__main__":
    main()
