#!/usr/bin/env bash
# Run as the repository owner on a trusted machine, never in a public CI job.
set +x
set -euo pipefail
umask 077
repo=cp-1/android-vps
directory="$HOME/.local/share/androidvps-signing"
keystore="$directory/androidvps.p12"
alias_name=androidvps
for command in gh keytool base64 sha256sum awk tr; do
  command -v "$command" >/dev/null || { echo "Install $command first." >&2; exit 1; }
done

# Reading names and the public certificate pin does not reveal existing secret values.
secret_names="$(gh secret list --repo "$repo" --json name --jq '.[].name')"
pinned="$(gh variable list --repo "$repo" --json name,value --jq '.[] | select(.name=="ANDROIDVPS_SIGNER_SHA256") | .value')"
has_secret() { grep -Fxq -- "$1" <<< "$secret_names"; }
if [ -z "$pinned" ]; then
  for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
    if has_secret "$name"; then
      echo "Existing signing secrets found. Do not replace them; use their original keystore and configure its public fingerprint manually." >&2
      exit 1
    fi
  done
elif [ ! -f "$keystore" ]; then
  echo "A certificate is already pinned. Retrieve the original keystore; do not generate a replacement." >&2
  exit 1
fi
if [ ! -t 0 ]; then echo "Run interactively on your own device." >&2; exit 1; fi

mkdir -p -- "$directory"
chmod 700 -- "$directory"
read -r -s -p "Enter the keystore password (12+ characters): " AVPS_LOCAL_PASSWORD; echo
[ "${#AVPS_LOCAL_PASSWORD}" -ge 12 ] || { echo "Password too short." >&2; exit 1; }
export AVPS_LOCAL_PASSWORD
trap 'unset AVPS_LOCAL_PASSWORD' EXIT
if [ ! -f "$keystore" ]; then
  read -r -s -p "Confirm the password: " confirmation; echo
  [ "$confirmation" = "$AVPS_LOCAL_PASSWORD" ] || { echo "Passwords differ." >&2; exit 1; }
  unset confirmation
  keytool -genkeypair -keystore "$keystore" -alias "$alias_name" \
    -keyalg RSA -keysize 4096 -validity 10000 -storetype PKCS12 \
    -storepass:env AVPS_LOCAL_PASSWORD -keypass:env AVPS_LOCAL_PASSWORD -dname "CN=AndroidVPS cp-1"
fi
fingerprint="$(keytool -exportcert -keystore "$keystore" -alias "$alias_name" \
  -storepass:env AVPS_LOCAL_PASSWORD | sha256sum | awk '{print $1}')"
[[ "$fingerprint" =~ ^[0-9a-f]{64}$ ]] || { echo "Invalid certificate fingerprint." >&2; exit 1; }
if [ -n "$pinned" ]; then
  pinned="$(printf '%s' "$pinned" | tr -d ':' | tr 'A-F' 'a-f')"
  [ "$pinned" = "$fingerprint" ] || { echo "This key differs from the pinned certificate. Nothing uploaded." >&2; exit 1; }
else
  gh variable set ANDROIDVPS_SIGNER_SHA256 --repo "$repo" --body "$fingerprint"
fi

# Resume interrupted setup by adding missing values. Never rotate an existing secret.
if ! has_secret KEYSTORE_BASE64; then
  base64 < "$keystore" | tr -d '\n' | gh secret set KEYSTORE_BASE64 --repo "$repo"
fi
if ! has_secret KEYSTORE_PASSWORD; then
  printf '%s' "$AVPS_LOCAL_PASSWORD" | gh secret set KEYSTORE_PASSWORD --repo "$repo"
fi
if ! has_secret KEY_ALIAS; then
  printf '%s' "$alias_name" | gh secret set KEY_ALIAS --repo "$repo"
fi
if ! has_secret KEY_PASSWORD; then
  printf '%s' "$AVPS_LOCAL_PASSWORD" | gh secret set KEY_PASSWORD --repo "$repo"
fi
echo "Signing settings configured for $repo. No build or release was started."
echo "Keep an encrypted offline copy of $keystore and save its password in your password manager."
