# Local Keycloak CVE remediation

The `local-hardened` target builds Keycloak 26.8.4 on Alpine Java 21. It includes OpenTelemetry 1.67.0, React Router 7.18.5, and a Quarkus dependency model rebuilt without LatencyUtils. Keycloak 26.8.4 ships the fix for CVE-2026-133536. [Keycloak release](https://github.com/keycloak/keycloak/releases/tag/26.8.4)

Build either platform with the existing Keycloak Dockerfile. The wrapper uses the checked local build inputs in the ignored `bin/keycloak-hardening` directory. It uses `bin/keycloak-build-ca.pem` as a build-only trust bundle when that file is present.

```sh
bash docker/keycloak/local/build.sh arm64
bash docker/keycloak/local/build.sh amd64
```

The wrapper selects the published release archive as the application source. Place the official `keycloak-26.8.4.tar.gz` in `bin/keycloak-hardening`. The Dockerfile verifies its release checksum before extraction. The default Dockerfile source is the digest-pinned Quay image. [Official release archive](https://github.com/keycloak/keycloak/releases/download/26.8.4/keycloak-26.8.4.tar.gz)

- The Maven build excludes LatencyUtils and regenerates the Quarkus model. The other 350 main and 18 boot dependency JARs matched the 26.8.4 release archive byte for byte. [LatencyUtils advisory](https://access.redhat.com/security/cve/cve-2026-82596)
- Both architectures install BusyBox and its split packages through Alpine's signed v3.25 repositories.
- The account and administration consoles use React Router 7.18.5. The build copies the rebuilt console JARs from `bin/keycloak-hardening/consoles` after checking their SHA-256 hashes. [React Router 7.18.5 security release](https://github.com/remix-run/react-router/blob/v7/CHANGELOG.md#v7185)

To regenerate the Quarkus input, apply `latencyutils-exclusion.patch` to the [Keycloak 26.8.4 source](https://github.com/keycloak/keycloak/tree/26.8.4). The release source archive used here had SHA-256 `b2202ddbad1474ac65ffdbc37a6101f7468b53174849874c708e9d0ae27a83e7`. Build its server with `./mvnw -B -ntp -C -Dmaven.test.skip=true -Dquarkus.class-loading.removed-artifacts=org.latencyutils:LatencyUtils -f quarkus/server/pom.xml package`. Copy `app`, `quarkus`, `quarkus-run.jar`, and the two `lib/deployment/*.dat` outputs from `quarkus/server/target/lib/` to `bin/keycloak-hardening/model`. The `SHA256SUMS` file records the inputs verified in this checkout.

To regenerate the console resources, apply `react-router.patch` to the same Keycloak source and run these commands from its `js` directory.

```sh
HUSKY=0 corepack pnpm install --frozen-lockfile
corepack pnpm --filter @keycloak/keycloak-account-ui --filter @keycloak/keycloak-admin-ui run build
```

Run `python3 build-console-jars.py KEYCLOAK_SOURCE_DIRECTORY ORIGINAL_JAR_DIRECTORY` with the two console JARs from the official release archive. The script writes files prefixed with `rebuilt-` next to the original JARs. Copy those outputs to `bin/keycloak-hardening/consoles` under their original filenames and record their checksums in `SHA256SUMS`.

Run the disposable REMS Compose smoke test, including normal logout and refresh-token invalidation, against either built image.

```sh
python3 docker/keycloak/local/smoke.py linux/arm64 rems-local/keycloak-hardened:arm64
python3 docker/keycloak/local/smoke.py linux/amd64 rems-local/keycloak-hardened:amd64
```

[Local scans, evidence, and all 65 finding outcomes](../../../bin/keycloak-hardening-reports/README.md)
