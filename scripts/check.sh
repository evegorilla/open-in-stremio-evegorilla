#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/checks
javac --release 8 -d build/checks \
  app/src/main/java/tv/bridge/{Detector,ActionRow,PillLogo,Navigation,CaptionBlend,RefreshGate,Match,Lookup,TitleCache,Release,ServiceHealth}.java checks/*.java
for check in RowTest BlendCheck ScrollCheck LookupCheck UpdateCheck HealthCheck; do
  java -cp build/checks "tv.bridge.$check"
done
