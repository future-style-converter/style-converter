#!/bin/bash
# drawgallery.sh <lane tree with the code to test> <run id> — the property gallery on all three platforms, then the measurements.
S=$(cd "$(dirname "$0")" && pwd -P); T=$1; RUN=$2; export JAVA_HOME=$(/usr/libexec/java_home -v 21); O=$S/$RUN
LIST=gallery bash $S/addpages.sh $T $S/gallery/pages || exit 1
bash $S/webpages.sh $T $RUN $S/gallery-tests.txt > $O.web.log 2>&1; echo "web rc=$? $(date +%T)"
I=$T/tools/titan/runs/$RUN/sections/ordinary-pages/per-test-ir
bash $S/mac.sh $T $O-ios $S/gallery-stems.txt $I > $O.ios.log 2>&1; echo "ios rc=$? $(ls $O-ios/cap | wc -l) $(date +%T)"
bash $S/droid.sh $T $O-droid $S/gallery-stems.txt $I > $O.droid.log 2>&1; echo "droid rc=$? $(ls $O-droid/cap | wc -l) $(date +%T)"
/opt/homebrew/bin/python3.12 -B $S/gallery.py judge $T $RUN $O-ios/cap $O-droid/cap $O.json
