#!/bin/bash
# tools/titan/build-queue.sh <kind> <command...> — one heavy job of a kind at a time on this host.
#
# Why: parallel work trees each start gradle or xcodebuild; two at once on a
# 16 GB host swap, and any build during a device run slows its captures. The
# queue is a lock folder shared by every tree and session of this user. It holds
# the owner's pid, so a lock whose owner died is taken over, not waited on.
#
#   kind                 lower-case name; jobs of the same kind run one at a time
#   TITAN_QUEUE_DIR      lock folder (default /tmp/titan-build-queue-<uid>)
#   TITAN_GATE_PATTERN   wait while a process matches this (default: the gate driver)
#   TITAN_MIN_FREE_GB    refuse to start below this free space (default 24)
#   TITAN_QUEUE_POLL     seconds between looks (default 3)
#
# Exit: the command's own; 2 usage; 3 too little disk.
usage() { echo "usage: build-queue.sh <kind: gradle|xcode|web|...> <command...>" >&2; exit 2; }
[ $# -ge 2 ] || usage
kind="$1"; shift
# The kind becomes a folder name, so it may not carry a path.
case "$kind" in *[!a-z0-9-]*|'') usage ;; esac
Q="${TITAN_QUEUE_DIR:-/tmp/titan-build-queue-$(id -u)}"
poll="${TITAN_QUEUE_POLL:-3}"
mkdir -p "$Q" || exit 2
L="$Q/lock-$kind"
# Never compile while a device run is on: it would slow the captures.
while pgrep -f "${TITAN_GATE_PATTERN:-bash tools/titan/gate-driver.sh}" >/dev/null; do sleep "$poll"; done
# mkdir is atomic: exactly one waiter gets the lock.
while ! mkdir "$L" 2>/dev/null; do
  p=$(cat "$L/pid" 2>/dev/null)
  # A dead owner's lock is renamed first, so only one waiter removes it.
  if [ -n "$p" ] && ! kill -0 "$p" 2>/dev/null; then mv "$L" "$L.stale.$$" 2>/dev/null && rm -rf "$L.stale.$$"; continue; fi
  sleep "$poll"
done
echo $$ > "$L/pid"
# Release on every way out; a signal becomes an exit so the EXIT trap runs.
trap 'rm -rf "$L"' EXIT; trap 'exit 130' INT TERM HUP
# -P keeps each file system on one line; the 4th field is free KiB (BSD and GNU).
free=$(df -Pk . | awk 'NR==2{print int($4/1048576)}')
if [ "$free" -lt "${TITAN_MIN_FREE_GB:-24}" ]; then echo "build-queue.sh: only ${free} GB free, refusing to build" >&2; exit 3; fi
"$@"
