# The sync server's image. Gradle builds the server first, and its install output is the whole build context, so the
# image is that start script and its jars on a Java runtime:
#   ./gradlew :features:sync:server:installDist
#   docker buildx build --platform linux/amd64,linux/arm64 -f features/sync/server/Dockerfile features/sync/server/build/install/katari-sync-server

FROM eclipse-temurin:25-jre@sha256:9d77fb5aea608a432ba5d27f56955e785b8f7f2f646672f702d1c662d4de556c

COPY . /opt/katari-sync-server

# Uid 1000 is the base image's own unprivileged user. A named volume mounted on /data takes this directory's owner.
RUN mkdir /data && chown 1000:1000 /data

ENV PATH="/opt/katari-sync-server/bin:${PATH}" \
    KATARI_SYNC_DATA_DIR=/data

USER 1000:1000
VOLUME /data
EXPOSE 8080

# /health answers only once the database can be read, and needs no account or protocol header. The start period covers
# the first start's schema setup. The base image has no HTTP client, so Bash's /dev/tcp sends the request.
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s \
    CMD bash -c 'exec 3<>"/dev/tcp/127.0.0.1/${KATARI_SYNC_PORT:-8080}" && printf "GET /health HTTP/1.0\r\n\r\n" >&3 && read -r _ status _ <&3 && [[ $status == 200 ]]'

# The start script execs Java, so `docker stop` reaches the server. Recovery runs beside the serving server:
#   docker exec <container> katari-sync-server reset-password <user>
ENTRYPOINT ["katari-sync-server"]
