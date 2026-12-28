#!/bin/bash
# webprobe.sh <tree> <run id> <list> — extract, convert, render (hidden browser) and score the listed tests for web.
exec bash <scratch>/heavy.sh web env TITAN_MIN_FREE_GB=14 bash <repo>/tools/titan/web-probe.sh "$@"
