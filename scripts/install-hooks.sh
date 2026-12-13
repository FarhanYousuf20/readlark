#!/usr/bin/env bash
# Points git at the repo's hooks folder so .githooks/pre-commit runs on every commit.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
git config core.hooksPath .githooks
chmod +x .githooks/*
# The maintainer's own Claude Code hooks, if present (not in the public repository)
if [ -d .claude/hooks ]; then chmod +x .claude/hooks/*; fi
echo "Hooks installed: .githooks/pre-commit runs on every commit."
