#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_HOME:?Falta ANDROID_HOME para localizar o apksigner}"
apksigner=$(for tool in "$ANDROID_HOME"/build-tools/*/apksigner; do
  if [[ -f "$tool" && -x "$tool" ]]; then
    echo "$tool"
  fi
done | sort -V | tail -n 1)
if [[ -z "$apksigner" ]]; then
  echo "::error::Nenhum apksigner executável em $ANDROID_HOME/build-tools/*/apksigner."
  exit 1
fi
echo "Verificando assinatura com $apksigner"
if ! certs=$("$apksigner" verify --print-certs "$1" 2>&1); then
  printf '%s\n' "$certs"
  echo "::error::Falha na verificação da assinatura do APK."
  exit 1
fi

normalize_sha256() {
  tr -d '[:space:]:' | tr '[:upper:]' '[:lower:]'
}
actual=$(awk '/certificate SHA-256 digest/ {print $NF; exit}' <<< "$certs" | normalize_sha256)
if [[ -z "$actual" ]]; then
  echo "::error::Não foi possível extrair o SHA-256 do certificado. Saída do apksigner:"
  printf '%s\n' "$certs"
fi
expected=$(normalize_sha256 <<< "$RELEASE_CERT_SHA256")
if [[ ! "$actual" =~ ^[0-9a-f]{64}$ || "$actual" != "$expected" ]]; then
  echo "::error::O certificado de assinatura do APK não corresponde a RELEASE_CERT_SHA256."
  echo "SHA-256 encontrado no APK: ${actual:-<ausente>}"
  echo "SHA-256 esperado: ${expected:-<ausente>}"
  exit 1
fi
