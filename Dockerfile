FROM --platform=$BUILDPLATFORM gradle:8.14.7-jdk17-ubi9 AS gradle
FROM --platform=$BUILDPLATFORM eclipse-temurin:17.0.21.1_2-jdk-ubi9-minimal AS build

COPY --from=gradle /opt/gradle /opt/gradle
WORKDIR /test-ehr
ENV GRADLE_USER_HOME=/tmp/gradle-user-home
COPY build.gradle settings.gradle ./
COPY src ./src
RUN --mount=type=cache,id=test-ehr-gradle,target=/tmp/gradle-user-home,sharing=locked \
    /opt/gradle/bin/gradle --no-daemon build

FROM eclipse-temurin:17.0.21.1_2-jre-noble
RUN --mount=type=secret,id=apt_ca,target=/etc/ssl/certs/ca-certificates.crt,mode=0444 \
    sed -i 's|http://|https://|g' /etc/apt/sources.list.d/ubuntu.sources \
    && apt-get -o APT::Update::Error-Mode=any update \
    && apt-get install -y --no-install-recommends --only-upgrade login passwd dpkg perl-base wget \
    && rm -rf /var/lib/apt/lists/*
# The base uses these tools to verify its Java archive during construction.
# Keep gpgv for APT signature verification.
# Wget handles the runtime metadata probe. Drop curl and its unused libraries.
RUN apt-get purge -y --auto-remove \
    curl libcurl4t64 dirmngr gnupg gnupg-utils gpg gpg-agent gpgconf gpgsm keyboxd

WORKDIR /test-ehr
COPY --from=build /test-ehr/build/libs/test-ehr.war ./
COPY dockerRunnerProd.sh ./
COPY fhirResourcesToLoad ./fhirResourcesToLoad

EXPOSE 8080
HEALTHCHECK --interval=45s --start-period=60s --timeout=10m --retries=10 CMD ["wget", "--quiet", "--tries=1", "--max-redirect=0", "--output-document=/dev/null", "http://localhost:8080/test-ehr/r4/metadata"]
CMD ["./dockerRunnerProd.sh"]
