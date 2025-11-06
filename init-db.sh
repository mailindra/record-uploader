#!/bin/bash
set -e

# Run the original PostgreSQL entrypoint script
/usr/local/bin/docker-entrypoint.sh postgres &

# Wait for PostgreSQL to be ready
until pg_isready -U user -d record_uploader; do
  echo "Waiting for PostgreSQL to be ready..."
  sleep 1
done
echo "PostgreSQL is ready. Running schema.sql..."

# Execute the schema.sql
psql -U user -d record_uploader -f /docker-entrypoint-initdb.d/db-migration-scripts/schema.sql

echo "schema.sql executed."

# Wait for the original entrypoint process to finish
wait