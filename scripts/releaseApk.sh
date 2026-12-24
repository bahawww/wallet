#!/bin/bash

# Builds the signed release APK and adds the baseline profile in the place where new versions of ART
# look for it, so that Android compiles the app while it installs it. An APK from outside a store
# otherwise runs uncompiled until ProfileInstaller and the nightly optimization did their work.
#
# Needs ANDROID_HOME, sign.jks in the root directory, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS
# and SIGNING_KEY_PASSWORD.

# -------------------
# 0. ROOT DIRECTORY CHECK
# -------------------

# Check if the script is being run from the root directory of the repo
if [ ! -f "settings.gradle.kts" ]; then
    echo "ERROR:"
    echo "Please run this script from the root directory of the repo."
    exit 1
fi

set -euo pipefail
BUILD_TOOLS=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
APK=app/build/outputs/apk/release/app-release.apk
OUT=${1:-app/build/outputs/apk/release/Wallet.apk}
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

${GRADLE:-./gradlew} :app:assembleRelease

# The profile holds a checksum of the code, so it can only be made from the finished APK
"$ANDROID_HOME/cmdline-tools/latest/bin/profgen" extractProfile \
    --apk "$APK" --output-dex-metadata "$WORK/profile.dm" --profile-format v0_1_5_s
python3 - "$APK" "$WORK/profile.dm" "$WORK/unaligned.apk" <<'EOF'
import shutil, sys, zipfile
apk, metadata, out = sys.argv[1:]
shutil.copy(apk, out)
with zipfile.ZipFile(metadata) as source, zipfile.ZipFile(out, "a") as target:
    target.writestr("assets/art-profile/baseline.prof", source.read("primary.prof"), zipfile.ZIP_STORED)
EOF
"$BUILD_TOOLS/zipalign" -P 16 -f 4 "$WORK/unaligned.apk" "$WORK/aligned.apk"
"$BUILD_TOOLS/apksigner" sign --ks sign.jks --ks-key-alias "$SIGNING_KEY_ALIAS" \
    --ks-pass env:SIGNING_STORE_PASSWORD --key-pass env:SIGNING_KEY_PASSWORD \
    --v4-signing-enabled false --out "$OUT" "$WORK/aligned.apk"
"$BUILD_TOOLS/apksigner" verify "$OUT"
echo "[SUCCESS] $OUT"
