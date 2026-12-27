#!/usr/bin/env bash
# Kurar ya da günceller: bash install.sh [firebase-anahtarı.json]
# Yalnızca /opt/widifriend, /etc/widifriend ve widifriend servisine dokunur. Port açmaz.
set -euo pipefail

NODE_VERSION=v24.24.0
NODE_SHA256=dde10a3a9dc4b3a942ecd0aef322dd9ed3ad869eebe7988cfba8101efd6ea937
HOME_DIR=/opt/widifriend
KEY=/etc/widifriend/firebase-key.json
SOURCE=$(cd "$(dirname "$0")" && pwd)

[ "$(id -u)" = 0 ] || { echo "root olarak çalıştır."; exit 1; }
[ "$(uname -m)" = x86_64 ] || { echo "Bu betik x86_64 sunucular için."; exit 1; }
[ "$(df --output=avail -m /opt | tail -1)" -gt 1000 ] || { echo "/opt için en az 1 GB boş yer gerekiyor."; exit 1; }
if [ $# -gt 0 ]; then
  grep -q '"private_key"' "$1" || { echo "$1 bir Firebase anahtarı değil."; exit 1; }
elif [ ! -f "$KEY" ]; then
  echo "İlk kurulumda anahtar dosyasını da yaz: bash install.sh /root/firebase-key.json"; exit 1
fi

# Kendi Node'u: sunucudaki başka bir Node sürümü değişmez
if [ "$("$HOME_DIR/node/bin/node" --version 2>/dev/null || true)" != "$NODE_VERSION" ]; then
  echo "Node $NODE_VERSION indiriliyor..."
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  curl -fsSL -o "$TMP/node.tar.gz" "https://nodejs.org/dist/$NODE_VERSION/node-$NODE_VERSION-linux-x64.tar.gz"
  echo "$NODE_SHA256  $TMP/node.tar.gz" | sha256sum --check --quiet
  rm -rf "$HOME_DIR/node"
  mkdir -p "$HOME_DIR/node"
  tar -xzf "$TMP/node.tar.gz" -C "$HOME_DIR/node" --strip-components=1
fi

mkdir -p "$HOME_DIR/app"
install -m 644 "$SOURCE"/{index.js,listen.js,push.js,package.json,package-lock.json} "$HOME_DIR/app/"
(cd "$HOME_DIR/app" && PATH="$HOME_DIR/node/bin:$PATH" npm ci --omit=dev --no-audit --no-fund --loglevel=error)

if [ $# -gt 0 ]; then
  install -d -m 700 "$(dirname "$KEY")"
  install -m 600 "$1" "$KEY"
fi

install -m 644 "$SOURCE/widifriend.service" /etc/systemd/system/widifriend.service
systemctl daemon-reload
systemctl enable --quiet widifriend
systemctl restart widifriend
sleep 8
systemctl --no-pager --lines=0 status widifriend || true
journalctl -u widifriend --no-pager -n 5 -o cat
