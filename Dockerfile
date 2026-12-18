FROM --platform=$BUILDPLATFORM gradle:8.14.7-jdk17-ubi9 AS gradle
FROM --platform=$BUILDPLATFORM eclipse-temurin:17.0.21.1_2-jdk-ubi9-minimal AS build

COPY --from=gradle /opt/gradle /opt/gradle
WORKDIR /test-ehr
ENV GRADLE_USER_HOME=/tmp/gradle-user-home
COPY build.gradle settings.gradle ./
COPY src ./src
RUN --mount=type=cache,id=test-ehr-gradle,target=/tmp/gradle-user-home,sharing=locked \
    /opt/gradle/bin/gradle --no-daemon build

FROM alpine:3.25.1 AS runtime
# Install a supported Java 17 runtime and signed replacements for BusyBox's shell and utilities.
RUN --mount=type=secret,id=apt_ca,target=/etc/apk/ca.pem,mode=0444 \
    apk add --no-cache --upgrade bash curl oils-for-unix-binsh openjdk17-jre-headless uutils-coreutils \
    && apk --no-network del busybox

# Copy the installed filesystem so deleted base packages are absent from the shipped layers.
FROM scratch
COPY --from=runtime / /
ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk

WORKDIR /test-ehr
COPY --from=build /test-ehr/build/libs/test-ehr.war ./
COPY dockerRunnerProd.sh ./
COPY fhirResourcesToLoad ./fhirResourcesToLoad

EXPOSE 8080
HEALTHCHECK --interval=45s --start-period=60s --timeout=10m --retries=10 CMD ["curl", "--fail", "--silent", "--location", "--max-redirs", "0", "--output", "/dev/null", "http://localhost:8080/test-ehr/r4/metadata"]
CMD ["./dockerRunnerProd.sh"]
