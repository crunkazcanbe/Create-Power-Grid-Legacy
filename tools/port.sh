#!/bin/bash
# the ClaudeCraft port (or, with "pid", the java pid) of the game running in "PowerGrid Test"; empty = not running
ss -ltnp 2>/dev/null | grep -oE '127.0.0.1\]?:256[0-9][0-9] .*pid=[0-9]+' | while read -r l; do
  port=$(echo "$l" | grep -oE ':256[0-9][0-9]' | tr -d :); pid=$(echo "$l" | grep -oE 'pid=[0-9]+' | cut -d= -f2)
  if readlink /proc/$pid/cwd 2>/dev/null | grep -q "PowerGrid Test"; then [ "$1" = pid ] && echo $pid || echo $port; break; fi
done
