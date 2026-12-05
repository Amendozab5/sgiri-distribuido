# syntax=docker/dockerfile:1
FROM alpine:3.20
RUN apk add --no-cache openssl
COPY scripts/generar-claves.sh /usr/local/bin/generar-claves.sh
RUN chmod +x /usr/local/bin/generar-claves.sh
ENTRYPOINT ["/usr/local/bin/generar-claves.sh"]
