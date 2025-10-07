# syntax=docker/dockerfile:1.7
## Multi-stage build: build WAR with sbt, then run on Tomcat 11 (Jakarta)

FROM eclipse-temurin:17-jdk AS builder

# Install sbt (Debian/Ubuntu-based)
RUN set -eu \
    && apt-get update \
    && apt-get install -y curl gnupg apt-transport-https \
    && echo "deb https://repo.scala-sbt.org/scalasbt/debian all main" | tee /etc/apt/sources.list.d/sbt.list \
    && curl -fsSL "https://keyserver.ubuntu.com/pks/lookup?op=get&search=0x2EE0EA64E40A89B84B2DF73499E82A75642AC823" \
         | gpg --dearmor > /etc/apt/trusted.gpg.d/scalasbt.gpg \
    && apt-get update \
    && apt-get install -y sbt \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /build

# Reuse dependency caches between builds
ENV COURSIER_CACHE=/root/.cache/coursier
ENV SBT_OPTS="-Dsbt.coursier.home=/root/.cache/coursier -Dsbt.log.noformat=true"

# Pre-copy build definitions for better layer caching
COPY build.sbt ./
COPY project/ ./project/

# Fetch dependencies first (improves caching)
RUN --mount=type=cache,target=/root/.cache/coursier \
    --mount=type=cache,target=/root/.ivy2 \
    --mount=type=cache,target=/root/.sbt \
    sbt -batch update

# Copy sources and webapp
COPY src/ ./src/
COPY src/main/webapp/ ./src/main/webapp/

# Build the WAR
RUN --mount=type=cache,target=/root/.cache/coursier \
    --mount=type=cache,target=/root/.ivy2 \
    --mount=type=cache,target=/root/.sbt \
    sbt -batch clean package

# Runtime image
FROM tomcat:11.0-jre17-temurin

# Remove default ROOT app
RUN rm -rf /usr/local/tomcat/webapps/*

# Copy the built WAR and deploy as ROOT.war
COPY --from=builder /build/target/scala-2.13/*.war /usr/local/tomcat/webapps/ROOT.war

EXPOSE 8080

