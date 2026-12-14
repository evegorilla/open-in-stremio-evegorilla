#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/checks
javac --release 8 -d build/checks \
  app/src/main/java/open/in/stremio/{Detector,ActionRow,PillLogo,Navigation,CaptionBlend,RefreshGate,Match,Lookup,TitleCache,OkPress,Release,ServiceHealth}.java checks/*.java
for check in RowTest BlendCheck ScrollCheck LookupCheck UpdateCheck HealthCheck OkPressCheck; do
  java -cp build/checks "open.in.stremio.$check"
done
