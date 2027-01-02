#!/usr/bin/env bash
set -euo pipefail

DEST="${HOME}/.local/share/softify-kmp"
BIN_DIR="${HOME}/.local/bin"
APP_DIR="${HOME}/.local/share/applications"
SRC="${1:-dist}"

if [ ! -f "$SRC/softify-kmp" ]; then
  echo "Usage: $0 <path-to-extracted-softify-kmp-dir>"
  exit 1
fi

mkdir -p "$(dirname "$DEST")" "$BIN_DIR" "$APP_DIR"
STAGE="${DEST}.tmp.$$"
BACKUP="${DEST}.bak.$$"
rm -rf "$STAGE" "$BACKUP"
mkdir -p "$STAGE"
cp -r "$SRC"/* "$STAGE"/
chmod +x "$STAGE/softify-kmp"
if [ -e "$DEST" ]; then
  mv "$DEST" "$BACKUP"
fi
if mv "$STAGE" "$DEST"; then
  rm -rf "$BACKUP"
else
  if [ -e "$BACKUP" ]; then mv "$BACKUP" "$DEST"; fi
  rm -rf "$STAGE"
  exit 1
fi
ln -sf "$DEST/softify-kmp" "$BIN_DIR/softify-kmp"

cat > "$APP_DIR/softify-kmp.desktop" <<EOF
[Desktop Entry]
Name=Softify (KMP)
Comment=Pure Kotlin + Compose + Rust music player
Exec=$DEST/softify-kmp
Terminal=false
Type=Application
Categories=Audio;Music;Player;
EOF

echo "Installed Softify KMP to $DEST (launcher: $BIN_DIR/softify-kmp)"
