#!/bin/sh
set -eu

if [ "${ALLOW_LEGACY_TLS10:-false}" = "true" ]; then
    SECURITY_FILE="${JAVA_HOME}/conf/security/java.security"
    if [ -f "${SECURITY_FILE}" ]; then
        sed -i \
            -e 's/, TLSv1, TLSv1.1//g' \
            -e 's/TLSv1, TLSv1.1, //g' \
            -e 's/TLSv1, TLSv1.1//g' \
            "${SECURITY_FILE}"
    fi
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djdk.tls.client.protocols=TLSv1,TLSv1.1,TLSv1.2,TLSv1.3"
fi

exec java -jar /app/app.jar
