#!/usr/bin/env bash
# Puts new versions of the apps on komyuter.com/download. Run from Git Bash:
#
#   deploy/publish-apps.sh [ssh-host]      # default host: the "omaykan" entry in ~/.ssh/config
#
# Raise versionCode and versionName in both android/app-*/build.gradle.kts first.
# This builds the website's APKs (-Ppatulod.website=true), checks that they're
# signed with Komyuter's key and use production, uploads them, and writes
# website/src/apps.json and website/public/app-version.json. With the next commit
# and deploy/deploy.sh, the page changes and installed customer apps offer the
# update. Earlier versions stay on the server until deleted there.
set -euo pipefail

HOST=${1:-omaykan}
cd "$(git rev-parse --show-toplevel)"
BUILD_TOOLS=$(ls -d "$LOCALAPPDATA"/Android/Sdk/build-tools/* | sort -V | tail -1)
JAVA=${JAVA_HOME:+$JAVA_HOME/bin/}java
# SHA-256 of the upload certificate. Another key would make phones refuse the update.
CERTIFICATE=33e0ffe1b63e845b309135a553d0801d2a7182bf3dcef0554824dc124e35c4fe

version_of() { sed -n 's/^ *versionName = "\(.*\)"/\1/p' "android/app-$1/build.gradle.kts"; }
VERSION=$(version_of customer)
[ "$VERSION" = "$(version_of rider)" ] || { echo "The two apps have different versions." >&2; exit 1; }

code_of() { sed -n 's/^ *versionCode = \([0-9][0-9]*\).*/\1/p' "android/app-$1/build.gradle.kts"; }
CODE=$(code_of customer)
[ "$CODE" = "$(code_of rider)" ] || { echo "The two apps have different version codes." >&2; exit 1; }
# Phones only take an update with a higher code.
PUBLISHED=$(sed -n 's/.*"customer": { "versionCode": \([0-9]*\),.*/\1/p' website/public/app-version.json 2>/dev/null || true)
[ "$CODE" -gt "${PUBLISHED:-0}" ] || { echo "Version code $CODE is already published. Raise versionCode and versionName in both apps." >&2; exit 1; }

echo "== Building $VERSION"
(cd android && ./gradlew.bat -q -Ppatulod.website=true :app-customer:assembleRelease :app-rider:assembleRelease)

STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT
JSON="{\n  \"version\": \"$VERSION\""
UPDATE=
for app in customer rider; do
    apk="$STAGE/komyuter-$app-$VERSION.apk"
    cp "android/app-$app/build/outputs/apk/release/app-$app-release.apk" "$apk"
    "$JAVA" -jar "$(cygpath -w "$BUILD_TOOLS/lib/apksigner.jar")" verify --print-certs "$(cygpath -w "$apk")" | grep "SHA-256 digest: $CERTIFICATE" >/dev/null \
        || { echo "$app isn't signed with Komyuter's key." >&2; exit 1; }
    unzip -p "$apk" 'classes*.dex' | grep -a 'https://komyuter.com/api/v1/' >/dev/null || { echo "$app doesn't use production." >&2; exit 1; }
    JSON="$JSON,\n  \"$app\": { \"file\": \"$(basename "$apk")\", \"bytes\": $(stat -c %s "$apk"), \"sha256\": \"$(sha256sum "$apk" | cut -d' ' -f1)\" }"
    if [ "$app" = customer ]; then
        UPDATE="{\n  \"customer\": { \"versionCode\": $CODE, \"version\": \"$VERSION\", \"file\": \"$(basename "$apk")\", \"bytes\": $(stat -c %s "$apk"), \"sha256\": \"$(sha256sum "$apk" | cut -d' ' -f1)\" }"
    fi
done

echo "== Uploading"
ssh "$HOST" "install -d -m 755 /var/www/patulod/shared/downloads"
for apk in "$STAGE"/*.apk; do
    # Another name until it's whole, so nobody downloads half a file.
    ssh "$HOST" "cat > /var/www/patulod/shared/downloads/.incoming && chmod 644 /var/www/patulod/shared/downloads/.incoming && mv -f /var/www/patulod/shared/downloads/.incoming /var/www/patulod/shared/downloads/$(basename "$apk")" < "$apk"
done

printf "$JSON\n}\n" > website/src/apps.json
printf "$UPDATE\n}\n" > website/public/app-version.json
echo "Uploaded $VERSION. Commit website/ and run deploy/deploy.sh to show it and offer it to installed apps."
