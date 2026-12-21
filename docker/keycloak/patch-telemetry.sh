#!/bin/sh
set -eu

workdir=/tmp/keycloak-otel
mkdir -p "$workdir/src" "$workdir/classes" /otel
cd "$workdir"

while read -r checksum artifact filename; do
    case "$checksum" in
        ''|'#'*) continue ;;
    esac
    wget -q -O "$filename" "https://repo.maven.apache.org/maven2/$artifact"
    printf '%s  %s\n' "$checksum" "$filename" | sha256sum -c -
    if [ "$filename" != sources.jar ]; then
        test -f "/upstream/lib/main/$filename"
        mv "$filename" /otel/
    fi
done < /build/otel-artifacts.txt

# Port the Quarkus 4.0.2.1 exporter API changes onto the shipped Quarkus 3.40.2.
cd src
jar --extract --file ../sources.jar
patch --batch --forward --fuzz=0 -p1 < /build/quarkus-otel-exporters.patch
exporters=io/quarkus/opentelemetry/runtime/exporter/otlp
javac --release 17 -proc:none -classpath '/otel/*:/upstream/lib/main/*:/upstream/lib/boot/*' \
    -d ../classes "$exporters/OTelExporterRecorder.java" \
    "$exporters"/logs/Vertx*Exporter.java "$exporters"/metrics/Vertx*Exporter.java \
    "$exporters"/tracing/Vertx*Exporter.java
quarkus_otel=io.quarkus.quarkus-opentelemetry-3.40.2.jar
cp "/upstream/lib/main/$quarkus_otel" /otel/
jar --update --date=1980-01-01T00:00:02Z --file "/otel/$quarkus_otel" -C ../classes .
