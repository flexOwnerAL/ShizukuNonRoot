#!/usr/bin/env bash
# Host test: exercise the exact exported shell logic with simulated Termux/ADB.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
assets="$root/manager/src/main/assets"
temp=$(mktemp -d)
trap 'rm -rf -- "$temp"' EXIT
export HOME="$temp/home" PREFIX="$temp/prefix" PATH="$temp/prefix/bin:$PATH"
mkdir -p "$HOME" "$PREFIX/bin"
export ADB_LOG="$temp/adb.log"
setup="$temp/nroot-setup.sh"
if [[ $# -ge 1 ]]; then
  dex=$1
else
  dex="$temp/synthetic.dex"
  printf 'dex\n035\0synthetic payload for host testing\n' > "$dex"
fi
bash -n "$assets/nroot"
{
  # Only replace the expected Termux prefix in this test, not the setup logic.
  sed "s|/data/data/com.termux/files/usr|$PREFIX|g" "$assets/nroot-setup.template"
  printf '\n__NROOT_COMMAND__\n'; base64 "$assets/nroot"
  printf '\n__NROOT_DEX__\n'; base64 "$dex"
  printf '\n__NROOT_END__\n'
} > "$setup"
bash -n "$setup"
bash "$setup"
wrapper="$PREFIX/bin/nroot"
[[ -x $wrapper ]]
old=$(sed -n 's/^# Files: //p' "$wrapper")
cmp "$assets/nroot" "$old/nroot"
cmp "$dex" "$old/nroot.dex"
[[ $(stat -c '%a' "$old/nroot.dex") == 400 ]]
bash "$setup" >/dev/null
[[ ! -e $old ]]
cp "$wrapper" "$temp/our-wrapper"
printf '# different command\n' > "$wrapper"
if bash "$setup" >/dev/null 2>&1; then echo 'Overwrote an unrelated nroot' >&2; exit 1; fi
grep -Fxq '# different command' "$wrapper"
cp "$temp/our-wrapper" "$wrapper"
cat > "$PREFIX/bin/adb" <<'MOCK'
#!/bin/bash
printf '%s\n' "$*" >> "$ADB_LOG"
case "$*" in
  'pair 127.0.0.1:39101'|'connect 127.0.0.1:39102') ;;
  '-s 127.0.0.1:39102 shell id -u') printf '%s\r\n' "${MOCK_UID:-2000}" ;;
  '-s 127.0.0.1:39102 shell am get-current-user') printf '0\r\n' ;;
  '-s 127.0.0.1:39102 shell pm path --user 0 io.github.flexowneral.nonrootbridge') printf 'package:/data/app/~~abc/io.github.flexowneral.nonrootbridge-abc==/base.apk\r\n' ;;
  '-s 127.0.0.1:39102 shell getprop ro.product.cpu.abi') printf 'arm64-v8a\r\n' ;;
  '-s 127.0.0.1:39102 shell /data/app/~~abc/io.github.flexowneral.nonrootbridge-abc==/lib/arm64/libshizuku.so --apk=/data/app/~~abc/io.github.flexowneral.nonrootbridge-abc==/base.apk') ;;
  *) printf 'Unexpected call: %s\n' "$*" >&2; exit 3 ;;
esac
MOCK
chmod +x "$PREFIX/bin/adb"
printf 'y\n39101\n39102\n' | bash "$setup" --adb
[[ $(wc -l < "$ADB_LOG") == 7 ]]
: > "$ADB_LOG"
if printf 'n\n39102\n' | MOCK_UID=0 bash "$setup" --adb >/dev/null 2>&1; then echo 'Accepted wrong UID' >&2; exit 1; fi
[[ $(wc -l < "$ADB_LOG") == 2 ]]
: > "$ADB_LOG"
if printf 'n\n65536\n' | bash "$setup" --adb >/dev/null 2>&1; then echo 'Accepted bad port' >&2; exit 1; fi
[[ ! -s $ADB_LOG ]]
printf 'PASS: offline install, byte-for-byte export, read-only DEX, repeat install, filename collision, ADB arguments, UID and port guards.\n'
