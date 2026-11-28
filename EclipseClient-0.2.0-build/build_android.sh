#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"

echo "==> Flutter pub get"
flutter pub get

if [ ! -d android ]; then
  echo "==> Criando plataforma Android"
  flutter create --platforms=android .
fi

echo "==> Gerando APK release"
flutter build apk --release

echo ""
echo "Pronto!"
echo "APK: build/app/outputs/flutter-apk/app-release.apk"
echo ""
echo "Opcional (APKs por ABI):"
echo "  flutter build apk --release --split-per-abi"
