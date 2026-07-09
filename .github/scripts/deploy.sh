#!/usr/bin/env bash
set -euo pipefail
service=ptmanager
jar=/opt/ptmanager/ptmanager.jar
incoming="$HOME/ptmanager-incoming.jar"
test -s "$incoming"
sudo install -o ptmanager -g ptmanager -m 0644 "$incoming" "$jar.new"
previous=false
if sudo test -s "$jar"; then
    sudo cp -p "$jar" "$jar.previous"
    previous=true
fi

healthy() {
    for attempt in {1..30}; do
        if curl -fsS --max-time 3 http://127.0.0.1:8080/actuator/health | python3 -c 'import json, sys; sys.exit(json.load(sys.stdin).get("status") != "UP")'; then
            return 0
        fi
        sleep 2
    done
    return 1
}

sudo mv "$jar.new" "$jar"
if sudo systemctl restart "$service" && healthy; then
    exit 0
fi
echo "Deployment failed" >&2
if "$previous"; then
    sudo mv "$jar.previous" "$jar"
    sudo systemctl restart "$service"
    healthy || echo "Rollback health check failed" >&2
else
    sudo systemctl stop "$service"
fi
exit 1
