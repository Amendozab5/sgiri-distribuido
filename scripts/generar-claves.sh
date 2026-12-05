#!/bin/sh
set -e
mkdir -p /run/claves /run/privadas
if [ ! -f /run/privadas/jwt_private.pem ]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out /run/privadas/jwt_private.pem
  openssl rsa -pubout -in /run/privadas/jwt_private.pem -out /run/claves/jwt_public.pem
  echo "claves generadas"
else
  echo "claves existentes"
fi
chmod 644 /run/privadas/jwt_private.pem /run/claves/jwt_public.pem
