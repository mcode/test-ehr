#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../../.."

architecture=${1:?Specify amd64 or arm64}
case "$architecture" in
    amd64|arm64) ;;
    *) printf 'Unsupported Keycloak architecture %s\n' "$architecture" >&2; exit 2 ;;
esac

build_ca=()
if [[ -f bin/keycloak-build-ca.pem ]]; then
    build_ca=(--secret id=build_ca,src=bin/keycloak-build-ca.pem)
fi

docker buildx build --platform "linux/$architecture" --target local-hardened --load \
    --build-arg KEYCLOAK_REGISTRY=quay.io \
    --build-arg KEYCLOAK_SOURCE_STAGE=release-distribution \
    --build-context keycloak-local=bin/keycloak-hardening \
    "${build_ca[@]}" \
    -t "rems-local/keycloak-hardened:$architecture" -f Dockerfile.keycloak .
