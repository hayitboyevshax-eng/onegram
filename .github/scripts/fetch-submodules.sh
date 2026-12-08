#!/bin/bash
# The repository was uploaded without its git submodules (empty folders), so GitHub's
# "submodules: recursive" checkout does nothing. This script fills every path listed in
# .gitmodules: commits are taken from the submodule pins of upstream TGX-Android/Telegram-X
# at the FIXED commit below (the one matching this source tree, version.app=1827).
# Do NOT use upstream HEAD: it moved to WebRTC M159 (jni_zero, generated *Jni.java classes),
# which does not compile with this older source tree ("cannot find symbol ...Jni").
# Paths it doesn't pin use the default branch (libressl uses the tag of version.libressl).
set -euo pipefail

UPSTREAM="https://github.com/TGX-Android/Telegram-X"
# Upstream "Version bump to `1827`" (2026-11-09), WebRTC 51b8a449 (pre-M159, plain native methods)
UPSTREAM_COMMIT="${UPSTREAM_COMMIT:-a4f0729ccf367cc5f1868ab02b47d00b49408270}"
WORK="$(mktemp -d)"

mkdir -p "$WORK/upstream"
git -C "$WORK/upstream" init -q
git -C "$WORK/upstream" remote add origin "$UPSTREAM"
git -C "$WORK/upstream" fetch -q --depth 1 --filter=blob:none origin "$UPSTREAM_COMMIT"
git -C "$WORK/upstream" ls-tree -r FETCH_HEAD | awk '$1=="160000"{print $3" "$4}' > "$WORK/pins.txt"
echo "Upstream pins @ ${UPSTREAM_COMMIT}: $(wc -l < "$WORK/pins.txt")"

LIBRESSL_VERSION="$(bash scripts/read-property.sh version.properties version.libressl)"

: > "$WORK/subs.txt"
while read -r key path; do
  name="${key#submodule.}"
  name="${name%.path}"
  url="$(git config -f .gitmodules --get "submodule.${name}.url")"
  ref="$(awk -v p="$path" '$2==p{print $1}' "$WORK/pins.txt")"
  if [ "$path" = "libressl" ]; then
    ref="v${LIBRESSL_VERSION}"
  fi
  case "$path" in
    app/jni/tgvoip/third_party/webrtc|app/jni/tgvoip/third_party/tgcalls)
      if [ -z "$ref" ]; then
        echo "FATAL: no upstream pin for $path (refusing to fall back to the default branch)" >&2
        exit 1
      fi
      ;;
  esac
  printf '%s|%s|%s\0' "$path" "$url" "$ref" >> "$WORK/subs.txt"
done < <(git config -f .gitmodules --get-regexp '^submodule\..*\.path$')

init_nested() {
  # Nested submodules (e.g. vkryl/leveldb -> jni/leveldb, jni/jni-utils)
  local path="$1" attempt
  if [ -f "$path/.gitmodules" ]; then
    for attempt in 1 2 3; do
      if git -C "$path" submodule update --init --recursive --depth 1 -q; then
        return 0
      fi
      sleep $((attempt * 3))
    done
    echo "FAILED nested submodules: $path" >&2
    return 1
  fi
}

fetch_one() {
  local path url ref attempt
  IFS='|' read -r path url ref <<< "$1"
  if [ -n "$(ls -A "$path" 2>/dev/null)" ]; then
    echo "Skip (not empty): $path"
    return 0
  fi
  for attempt in 1 2 3; do
    rm -rf "$path"
    mkdir -p "$path"
    git -C "$path" init -q
    git -C "$path" remote add origin "$url"
    if [ -n "$ref" ] && git -C "$path" fetch -q --depth 1 origin "$ref" 2> /dev/null; then
      git -C "$path" checkout -q FETCH_HEAD
      init_nested "$path"
      echo "OK  $path @ $ref"
      return 0
    fi
    case "$path" in
      app/jni/tgvoip/third_party/webrtc|app/jni/tgvoip/third_party/tgcalls)
        sleep $((attempt * 3)); continue ;;
    esac
    if git -C "$path" fetch -q --depth 1 origin 2> /dev/null; then
      git -C "$path" checkout -q FETCH_HEAD
      init_nested "$path"
      echo "OK  $path @ default branch (pin: ${ref:-none})"
      return 0
    fi
    sleep $((attempt * 3))
  done
  echo "FAILED: $path ($url)" >&2
  return 1
}
export -f init_nested fetch_one

xargs -0 -n1 -P 8 bash -c 'fetch_one "$1"' _ < "$WORK/subs.txt"
rm -rf "$WORK"
echo "All submodules fetched."
