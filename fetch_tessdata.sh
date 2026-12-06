#!/bin/sh
# Скачивает языковые данные OCR в assets
set -e
DIR="app/src/main/assets/tessdata"
mkdir -p "$DIR"
for L in rus eng; do
  curl -L -o "$DIR/$L.traineddata" "https://github.com/tesseract-ocr/tessdata_fast/raw/main/$L.traineddata"
done
