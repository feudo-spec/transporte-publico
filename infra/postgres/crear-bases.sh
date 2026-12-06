#!/bin/bash
# corre una sola vez, cuando el volumen de postgres esta vacio
# cada servicio tiene su base y su usuario, y ese usuario solo puede entrar a su base
set -e

for servicio in auth usuarios tarjetas recargas transacciones beneficios familia; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-SQL
    CREATE USER ${servicio}_user WITH PASSWORD '${SERVICIOS_DB_PASSWORD}';
    CREATE DATABASE ${servicio}_db OWNER ${servicio}_user;
    REVOKE ALL ON DATABASE ${servicio}_db FROM PUBLIC;
SQL
done
