#!/bin/sh
set -eu

# Fly Postgres / Managed Postgres attach sets DATABASE_URL as postgres://user:pass@host:port/db
# Spring JDBC needs jdbc:postgresql://host:port/db (+ user/password).
if [ -n "${DATABASE_URL:-}" ]; then
  case "$DATABASE_URL" in
    postgres://*|postgresql://*)
      rest="${DATABASE_URL#*://}"
      userinfo="${rest%%@*}"
      hostpath="${rest#*@}"
      user="${userinfo%%:*}"
      pass="${userinfo#*:}"
      hostport_and_db="${hostpath%%\?*}"
      hostport="${hostport_and_db%%/*}"
      dbpath="${hostport_and_db#*/}"
      db="${dbpath%%\?*}"
      # Keep query string as-is (Managed Postgres may include sslmode=require;
      # classic Fly Postgres on .internal usually has none and works without SSL).
      query=""
      case "$hostpath" in
        *\?*) query="?${hostpath#*\?}" ;;
      esac
      export DATABASE_URL="jdbc:postgresql://${hostport}/${db}${query}"
      export DATABASE_USER="${DATABASE_USER:-$user}"
      export DATABASE_PASSWORD="${DATABASE_PASSWORD:-$pass}"
      ;;
  esac
fi

# Fly sets PORT; Spring reads server.port
export SERVER_PORT="${PORT:-${SERVER_PORT:-8080}}"

exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=75.0} -jar /app/app.jar
