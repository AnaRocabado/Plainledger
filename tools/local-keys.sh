#!/bin/sh
# Makes sure .env holds the local encryption keys for personal data (ADR-0012).
#
# A key is generated only when it is missing. An existing key is never replaced: the emails
# already stored can only be read with the key that encrypted them. .env is ignored by git.
set -eu
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env
# Append on a new line even if .env does not end with one.
[ -z "$(tail -c 1 .env)" ] || echo >> .env

for name in PLAINLEDGER_EMAIL_KEY PLAINLEDGER_LOOKUP_KEY; do
  if ! grep -q "^${name}=." .env; then
    printf '%s=%s\n' "$name" "$(openssl rand -base64 32)" >> .env
    echo "Generated $name in .env (local only, ignored by git). Keep it: stored emails need it."
  fi
done
