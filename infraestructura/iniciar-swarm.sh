#!/bin/sh
set -eu
: "${IP_PRIVADA:?Indique la IP privada del manager}"
if [ "$(docker info --format '{{.Swarm.LocalNodeState}}')" = inactive ]; then
  docker swarm init --advertise-addr "$IP_PRIVADA"
fi
docker node ls
