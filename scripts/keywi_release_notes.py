#!/usr/bin/env python3
"""Generate the user-facing notes embedded in each exact Keywi checkout.

No network calls. The release workflow creates keywi-build-N tags at publication.
Local/shallow source archives have an explicit limited-history fallback.
"""
import argparse
import re
import subprocess
from dataclasses import dataclass
from pathlib import Path

RELEASE_TAG = re.compile(r"keywi-build-(\d+)\Z")
REPO = "https://github.com/BirdMachine/Keywi"
INTRO = "Keywi is your colorful keyboard playground, built on Thumb-Key's open-source foundation."
FALLBACK = "Source history is unavailable for this local build. No release changes can be verified."
INTERNAL = re.compile(
    r"^(?:ci|build|chore|test|docs|style|refactor)(?:\([^)]*\))?:|"
    r"^(?:merge\b|revert\b|update readme\b|record\b|document\b|"
    r"normalize legacy\b|bump\b|format\b|fix (?:ci|lint|formatting)\b)",
    re.I,
)
USER_TITLE = re.compile(r"^(?:feat|fix|perf)(?:\([^)]*\))?:\s*", re.I)
TRAILER = re.compile(r"^Release-note:\s*(.+)$", re.I | re.M)


def git(root, *args):
    return subprocess.run(
        ["git", "-C", str(root), *args],
        check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        encoding="utf-8", errors="replace",
    ).stdout.strip()


def attempt(root, *args):
    try:
        return git(root, *args)
    except (OSError, subprocess.CalledProcessError):
        return ""


def ancestor(root, older, newer):
    try:
        git(root, "merge-base", "--is-ancestor", older, newer)
        return True
    except (OSError, subprocess.CalledProcessError):
        return False


def release_baseline(root, head, channel):
    tags = [
        (int(m.group(1)), tag)
        for tag in git(root, "tag", "--list", "keywi-build-*").splitlines()
        if (m := RELEASE_TAG.fullmatch(tag))
    ]
    # Dev can be ahead of a forked main. A published main tag need not be an
    # ancestor of Dev: tag..HEAD excludes shared history in that case too.
    main = attempt(root, "rev-parse", "--verify", "refs/remotes/origin/main") or attempt(
        root, "rev-parse", "--verify", "refs/heads/main"
    )
    for _, tag in sorted(tags, reverse=True):
        commit = attempt(root, "rev-parse", "--verify", tag + "^{commit}")
        if not commit:
            continue
        if channel == "main" and commit == head:
            continue  # Rebuild a released commit against its previous release.
        if ancestor(root, commit, head):
            return tag
        if (
            channel == "dev" and main and ancestor(root, commit, main)
            and attempt(root, "merge-base", commit, head)
        ):
            return tag
    return None


def escape_markdown(value):
    # Render titles as prose, never as Markdown/HTML supplied by a commit.
    value = " ".join(value.split())
    value = re.sub(r"([\\\x60*_{}\[\]()<>#!|~])", r"\\\1", value)
    return value.replace("&", "&amp;")


def title_text(subject):
    subject = USER_TITLE.sub("", subject)
    subject = re.sub(r"\s*\(#\d+\)\s*$", "", subject).strip()
    return subject[:1].upper() + subject[1:]


def relevant_path(path):
    # User-facing app changes; not tests, build infrastructure, or archived
    # upstream release histories. Explicit reviewed notes can override this.
    return path.startswith("app/src/main/") and path not in {
        "app/src/main/assets/KEYWI_RELEASES.md",
        "app/src/main/assets/RELEASES.md",
    }


@dataclass(frozen=True)
class Change:
    sha: str
    text: str


def changes(root, revision, limit=None):
    # Topological traversal, newest first: feature commits from a merged
    # branch are included, while promotion/merge titles aren't duplicated.
    commits = git(root, "rev-list", "--topo-order", "--no-merges", *([f"--max-count={limit}"] if limit else []), revision).splitlines()
    reverted = set()
    seen = set()
    result = []
    for sha in commits:
        subject = git(root, "show", "-s", "--format=%s", sha)
        body = git(root, "show", "-s", "--format=%b", sha)
        if sha in reverted:
            continue
        reverted.update(re.findall(r"(?im)^This reverts commit ([0-9a-f]{40})\.?$", body))
        notes = TRAILER.findall(body)
        if any(note.strip().casefold() == "skip" for note in notes):
            continue
        if not notes:
            if INTERNAL.search(subject):
                continue
            paths = git(root, "diff-tree", "--root", "--no-commit-id", "--name-only", "-r", sha).splitlines()
            if not any(relevant_path(path) for path in paths):
                continue
            notes = [title_text(subject)]
        for note in notes:
            plain = " ".join(note.split())
            if not plain or plain.casefold() in seen:
                continue
            seen.add(plain.casefold())
            result.append(Change(sha, plain))
    return result


def render(root, channel, expected_commit=None):
    head = attempt(root, "rev-parse", "--verify", "HEAD")
    if not re.fullmatch(r"[0-9a-f]{40}", head) or (expected_commit and head != expected_commit):
        return f"{INTRO}\n\n## What's changed\n\n{FALLBACK}\n\n[Keywi release history]({REPO}/releases)\n"
    baseline = release_baseline(root, head, channel)
    if baseline:
        revision = f"{baseline}..{head}"
        span = (
            f"Development changes since published release **{baseline}**."
            if channel == "dev" else f"Changes since published release **{baseline}**."
        )
    else:
        # No usable release tag: inspect only a documented bounded window.
        # HEAD plus its preceding 29 first-parent commits, never all of upstream.
        window = git(root, "rev-list", "--first-parent", "--max-count=30", head).splitlines()
        older = attempt(root, "rev-parse", "--verify", window[-1] + "^") if window else ""
        revision = f"{older}..{head}" if older else head
        span = "No prior Keywi release tag was available in this checkout. Showing up to 30 recent commits."
    entries = changes(root, revision, limit=None if baseline else 30)
    lines = [INTRO, "", "## What's changed", "", span, ""]
    if entries:
        lines += [f"- {escape_markdown(entry.text)}" for entry in entries]
    else:
        lines.append("No user-visible changes identified in this comparison.")
    lines += ["", f"Source: [\x60{head[:8]}\x60]({REPO}/commit/{head})."]
    if baseline:
        lines += [f"[Full comparison]({REPO}/compare/{baseline}...{head})"]
    lines += [f"[Keywi release history]({REPO}/releases)", ""]
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    parser.add_argument("--channel", choices=["dev", "main"], default="dev")
    parser.add_argument("--commit")
    args = parser.parse_args()
    try:
        print(render(args.root, args.channel, args.commit), end="")
    except (OSError, subprocess.CalledProcessError):
        print(f"{INTRO}\n\n## What's changed\n\n{FALLBACK}\n\n[Keywi release history]({REPO}/releases)")


if __name__ == "__main__":
    main()
