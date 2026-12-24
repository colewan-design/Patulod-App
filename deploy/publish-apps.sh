#!/usr/bin/env bash
# Puts new versions of the apps on komyuter.com/download. Run from Git Bash:
#
#   deploy/publish-apps.sh [ssh-host]      # default host: the "omaykan" entry in ~/.ssh/config
#
# Raise versionCode and versionName in both android/app-*/build.gradle.kts first.
# This builds the website's APKs (-Ppatulod.website=true), checks that they're
# signed with Komyuter's key and use production, uploads them, and writes
# website/src/apps.json. The page changes with the next commit and
# deploy/deploy.sh; earlier versions stay on the server until deleted there.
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

echo "== Building $VERSION"
(cd android && ./gradlew.bat -q -Ppatulod.website=true :app-customer:assembleRelease :app-rider:assembleRelease)

STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT
JSON="{\n  \"version\": \"$VERSION\""
for app in customer rider; do
    apk="$STAGE/komyuter-$app-$VERSION.apk"
    cp "android/app-$app/build/outputs/apk/release/app-$app-release.apk" "$apk"
    "$JAVA" -jar "$(cygpath -w "$BUILD_TOOLS/lib/apksigner.jar")" verify --print-certs "$(cygpath -w "$apk")" | grep "SHA-256 digest: $CERTIFICATE" >/dev/null \
        || { echo "$app isn't signed with Komyuter's key." >&2; exit 1; }
    unzip -p "$apk" 'classes*.dex' | grep -a 'https://komyuter.com/api/v1/' >/dev/null || { echo "$app doesn't use production." >&2; exit 1; }
    JSON="$JSON,\n  \"$app\": { \"file\": \"$(basename "$apk")\", \"bytes\": $(stat -c %s "$apk"), \"sha256\": \"$(sha256sum "$apk" | cut -d' ' -f1)\" }"
done

echo "== Uploading"
ssh "$HOST" "install -d -m 755 /var/www/patulod/shared/downloads"
for apk in "$STAGE"/*.apk; do
    # Another name until it's whole, so nobody downloads half a file.
    ssh "$HOST" "cat > /var/www/patulod/shared/downloads/.incoming && chmod 644 /var/www/patulod/shared/downloads/.incoming && mv -f /var/www/patulod/shared/downloads/.incoming /var/www/patulod/shared/downloads/$(basename "$apk")" < "$apk"
done

printf "$JSON\n}\n" > website/src/apps.json
echo "Uploaded $VERSION. Commit website/src/apps.json and run deploy/deploy.sh to show it."
