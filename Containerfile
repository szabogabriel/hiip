# Use an official Maven image to build the application
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace

# Copy pom.xml and src directory to the container
COPY pom.xml ./
COPY src ./src

# Package the application, skipping tests
RUN mvn -q -DskipTests package

# Use a smaller base image for the final image
FROM eclipse-temurin:21-jre-jammy

# Install curl and openssl, create hiip user and group, and clean up
RUN apt-get update \
    && apt-get install --no-install-recommends -y curl openssl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system hiip \
    && useradd --system --gid hiip --home-dir /app --shell /usr/sbin/nologin hiip

WORKDIR /app

# Copy the packaged JAR and startup scripts from the build stage
COPY --from=build --chown=hiip:hiip /workspace/target/data-storage-1.0.0.jar /app/app.jar
COPY --chown=hiip:hiip scripts/ /app/scripts/

# Make the startup scripts executable
RUN chmod 0755 /app/scripts/*.sh

# Expose the application port
EXPOSE 8080

# Switch to the hiip user
USER hiip

# Health check for the application
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD curl --fail --silent --show-error http://localhost:8080/actuator/health >/dev/null || exit 1

# Use SIGTERM as the stop signal
STOPSIGNAL SIGTERM

# Default command uses the startup script
CMD ["/app/scripts/start.sh"]