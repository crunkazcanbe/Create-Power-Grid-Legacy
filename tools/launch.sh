#!/bin/bash
# (re)launch "PowerGrid Test" with the freshly built jar. ClaudeCraft port 25631 (~/bin/mc-gamewrap); port.sh finds it by cwd.
I="$HOME/.local/share/PrismLauncher/instances/PowerGrid Test/minecraft"
D="$(dirname "$0")"
P=$("$D/port.sh" pid)
if [ -n "$P" ]; then CCRAFT_PORT=$("$D/port.sh") timeout 20 python3 ~/bin/ccraft quit >/dev/null 2>&1; sleep 6; kill -9 $P; sleep 3; fi
for q in $(pgrep -x java); do readlink /proc/$q/cwd | grep -q "PowerGrid Test" && kill -9 $q; done
cp ~/mc-mods/powergrid-1122/build/libs/powergrid-*[0-9].jar "$I/mods/" 2>/dev/null
rm -f "$I/mods/"*-dev.jar "$I/mods/"*-uberdev.jar
A=$(free -g | awk '/Mem/{print $7}'); [ "$A" -lt 9 ] && echo "LOW MEM ($A GB available)" && exit 1
: > "$I/logs/latest.log" 2>/dev/null
systemd-run --user --collect --setenv=MC_KEEP_AI=1 prismlauncher --launch "PowerGrid Test" >/dev/null 2>&1
sleep 10
L="$I/logs/latest.log"
timeout 600 bash -c "until grep -qE 'command server bound|Minecraft Crash|ClaudeCraft.*listening' \"$L\"; do sleep 3; done"
grep -E "command server bound|Minecraft Crash|listening" "$L" | head -3
echo "port=$("$D/port.sh") pid=$("$D/port.sh" pid)"
