#!/usr/bin/env python3
"""One-time signing provisioning using standard Java + gh, never Android build tools.

Run only with repo Actions-secrets write access. Refuses to replace an existing key.
Keep --backup-dir outside all Git repositories; no secret values are printed.
"""
import argparse
import base64
import json
import os
from pathlib import Path
import secrets
import subprocess

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--repo", default="ConfluxData/kiddo-apps")
parser.add_argument("--backup-dir", required=True, type=Path)
args = parser.parse_args()
backup = args.backup_dir.expanduser().resolve()
existing = subprocess.run(["gh", "secret", "list", "--repo", args.repo, "--json", "name"],
    check=True, capture_output=True, text=True)
names = {row["name"] for row in json.loads(existing.stdout)}
if names & {"STORYSHELF_KEYSTORE_BASE64", "STORYSHELF_KEYSTORE_PASSWORD"}:
    raise SystemExit("Signing secrets already exist or are partially configured. Preserve the existing key; this helper will not rotate it.")
backup.mkdir(parents=True, exist_ok=True, mode=0o700)
if subprocess.run(["git", "-C", str(backup), "rev-parse", "--is-inside-work-tree"], capture_output=True).returncode == 0:
    raise SystemExit("Choose a private backup directory outside every Git repository.")
key = backup / "storyshelf-signing.p12"
password_file = backup / "password.txt"
if key.exists() or password_file.exists():
    raise SystemExit("Backup files already exist. They were preserved; choose a different directory or configure the existing key yourself.")
os.chmod(backup, 0o700)
password = secrets.token_urlsafe(40)
env = os.environ.copy()
env["STORYSHELF_SETUP_PASSWORD"] = password
subprocess.run(["keytool", "-genkeypair", "-alias", "storyshelf", "-keyalg", "RSA", "-keysize", "3072",
    "-storetype", "PKCS12", "-keystore", str(key), "-storepass:env", "STORYSHELF_SETUP_PASSWORD",
    "-keypass:env", "STORYSHELF_SETUP_PASSWORD", "-dname", "CN=StoryShelf CI,O=ConfluxData,C=IN",
    "-validity", "10000", "-noprompt"], env=env, check=True, capture_output=True)
os.chmod(key, 0o600)
descriptor = os.open(password_file, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
with os.fdopen(descriptor, "w") as output:
    output.write(password)
for name, value in [("STORYSHELF_KEYSTORE_BASE64", base64.b64encode(key.read_bytes())),
                    ("STORYSHELF_KEYSTORE_PASSWORD", password.encode())]:
    subprocess.run(["gh", "secret", "set", name, "--repo", args.repo], input=value, check=True, capture_output=True)
print("Signing secrets configured. Protect the private backup files; never commit or upload them. Trigger CI and use its public signing-certificate.txt for OAuth setup.")
