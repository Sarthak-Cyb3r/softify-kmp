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

rm -rf "$DEST"
mkdir -p "$DEST" "$BIN_DIR" "$APP_DIR"
cp -r "$SRC"/* "$DEST"/
chmod +x "$DEST/softify-kmp"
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
