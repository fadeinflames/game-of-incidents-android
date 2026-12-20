"""Check signed fdroidserver v2 index, and the downloaded release APK."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import zipfile

root = Path(sys.argv[1])
fingerprint = sys.argv[2].replace(":", "").upper()
expected = sys.argv[3].lower()
if not all(re.fullmatch(r"[a-fA-F0-9]{64}", s) for s in (fingerprint, expected)):
    raise SystemExit("Expected SHA-256 fingerprints")
app = "ru.sresh.gameofincidents"


def signed(archive, entry):
    subprocess.run(["java", str(Path(__file__).with_name("VerifyIndex.java")),
                    str(root / archive), entry, fingerprint], check=True)
    with zipfile.ZipFile(root / archive) as jar:
        return json.loads(jar.read(entry))


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


index = signed("entry.jar", "entry.json")["index"]
v2 = root / "index-v2.json"
if index["sha256"] != sha(v2):
    raise SystemExit("Invalid index-v2 digest")
versions = json.loads(v2.read_bytes())["packages"][app]["versions"]
if expected not in versions or versions[expected]["file"]["sha256"] != expected:
    raise SystemExit("APK missing from index-v2")
name = versions[expected]["file"]["name"].removeprefix("/")
if not name.endswith(".apk") or Path(name).name != name or "\\" in name:
    raise SystemExit("Invalid APK path")
apk = root / name
if apk.is_symlink() or sha(apk) != expected:
    raise SystemExit("APK bytes differ")
print(f"Verified {apk.name} {expected} using repository {fingerprint}")
