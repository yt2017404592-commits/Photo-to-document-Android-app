#!/usr/bin/env bash
# Downloads the Tesseract "fast" language models (English + Tamil) into the app's assets so
# that Tamil OCR works fully offline right after installation.
#
# This step is optional: if it is skipped or fails, the app still builds and offers a
# one-time in-app download of the Tamil language pack instead.
#
# Usage:  bash scripts/fetch-tessdata.sh
set -u

DEST="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/tessdata"
BASE_URL="https://github.com/tesseract-ocr/tessdata_fast/raw/main"
mkdir -p "$DEST"

status=0
for lang in eng tam; do
  target="$DEST/${lang}.traineddata"
  if [ -s "$target" ]; then
    echo "already present: $target"
    continue
  fi
  echo "downloading ${lang}.traineddata ..."
  if curl -fL --retry 3 --retry-delay 2 -o "$target" "$BASE_URL/${lang}.traineddata"; then
    echo "  ok ($(wc -c < "$target") bytes)"
  else
    echo "  FAILED to download ${lang}.traineddata" >&2
    rm -f "$target"
    status=1
  fi
done

ls -la "$DEST"
exit $status
