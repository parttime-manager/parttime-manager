#!/usr/bin/env bash
set -euo pipefail
export HOME
HOME=$(mktemp -d)
trap 'rm -rf "$HOME"' EXIT
# Isolate production paths and service operations, including first install.
sed 's|^jar=/opt/.*|jar="$HOME/app.jar"|' .github/scripts/deploy.sh > "$HOME/run"
sudo() {
    case "$1" in
        install) cp "$8" "$9" ;;
        systemctl) echo "$2" >> "$HOME/events" ;;
        mv|cp|test) "$@" ;;
        *) return 2 ;;
    esac
}
curl() {
    if grep -q broken "$HOME/app.jar"; then
        echo '{"status":"DOWN","components":{"db":{"status":"UP"}}}'
    else
        echo '{"status":"UP"}'
    fi
}
sleep() { :; }
export -f sudo curl sleep
incoming="$HOME/$(sed -n 's/^service=//p' "$HOME/run")-incoming.jar"
echo good > "$incoming"
bash "$HOME/run"
grep -qx good "$HOME/app.jar"
echo broken > "$incoming"
if bash "$HOME/run"; then exit 1; fi
grep -qx good "$HOME/app.jar"
test "$(grep -c restart "$HOME/events")" = 3
