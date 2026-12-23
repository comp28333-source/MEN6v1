#!/bin/bash
set -e
MODE="${1:-patch}"
source version.properties
case "$MODE" in
  major)
    VERSION_MAJOR=$((VERSION_MAJOR + 1))
    VERSION_MINOR=0
    VERSION_PATCH=0
    ;;
  minor)
    VERSION_MINOR=$((VERSION_MINOR + 1))
    VERSION_PATCH=0
    ;;
  *)
    VERSION_PATCH=$((VERSION_PATCH + 1))
    ;;
esac
cat << EOV > version.properties
VERSION_MAJOR=$VERSION_MAJOR
VERSION_MINOR=$VERSION_MINOR
VERSION_PATCH=$VERSION_PATCH
EOV
NEW_VER="${VERSION_MAJOR}.${VERSION_MINOR}.${VERSION_PATCH}"
echo "Версия повышена до $NEW_VER"
git add -A
git commit -m "Release v$NEW_VER"
git push
