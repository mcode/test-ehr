FROM eclipse-temurin:17-jdk-ubi9-minimal

COPY --from=gradle:8.14.7-jdk17-ubi9 /opt/gradle /opt/gradle
ENV GRADLE_HOME=/opt/gradle
ENV PATH="${GRADLE_HOME}/bin:${PATH}"

WORKDIR /test-ehr
ENV GRADLE_USER_HOME=/tmp/gradle-user-home
COPY . .
RUN gradle build
RUN rm -rf /test-ehr/.gradle /tmp/gradle-user-home \
    && mkdir -p /test-ehr/.gradle /tmp/gradle-user-home \
    && chmod 0777 /test-ehr/.gradle /tmp/gradle-user-home
# Expose port to access the app
EXPOSE 8080

#HealthCheck 
HEALTHCHECK --interval=45s --start-period=60s --timeout=10m --retries=10 CMD curl --fail http://localhost:8080/test-ehr/r4/metadata || exit 1

# Command to run our app
CMD ./dockerRunnerProd.sh
