"""Validate the exact Robolectric Maven runtime files before caching or use."""
import hashlib
from pathlib import Path
import re
import sys


def verify_artifact(directory: Path, artifact_version: str) -> None:
    for extension in ("jar", "pom"):
        file = directory / f"android-all-instrumented-{artifact_version}.{extension}"
        checksum = file.with_suffix(f".{extension}.sha512")
        for candidate in (file, checksum):
            if candidate.is_symlink() or not candidate.is_file():
                raise ValueError(f"Missing or non-regular Maven artifact: {candidate.name}")
        expected = checksum.read_text(encoding="ascii").strip()
        if not re.fullmatch(r"[0-9a-fA-F]{128}", expected):
            raise ValueError(f"Invalid SHA-512 sidecar: {checksum.name}")
        with file.open("rb") as stream:
            actual = hashlib.file_digest(stream, "sha512").hexdigest()
        if actual != expected.lower():
            raise ValueError(f"SHA-512 mismatch: {file.name}")
        print(f"Verified SHA-512: {file.name}")


if __name__ == "__main__":
    version = sys.argv[1]
    root = Path.home() / ".m2/repository/org/robolectric/android-all-instrumented"
    try:
        verify_artifact(root / version, version)
    except (OSError, ValueError) as exc:
        sys.exit(str(exc))
