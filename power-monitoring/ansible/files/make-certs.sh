#!/bin/bash
set -euo pipefail
umask 077
dir=$1 names=$2; shift 2
openssl=/usr/bin/openssl
mkdir -p "$dir/server" "$dir/clients"
cd "$dir"

sign() {
    $openssl ecparam -name prime256v1 -genkey -noout -out "$1.ec"
    $openssl pkcs8 -topk8 -nocrypt -in "$1.ec" -out "$1.key"
    rm "$1.ec"
    $openssl req -new -key "$1.key" -subj "/CN=$2" -out "$1.csr"
    printf 'basicConstraints=critical,CA:FALSE\nkeyUsage=critical,digitalSignature\nsubjectKeyIdentifier=hash\nauthorityKeyIdentifier=keyid\n%s\n' "$3" > "$1.ext"
    $openssl x509 -req -in "$1.csr" -CA ca.crt -CAkey ca.key -set_serial "0x$($openssl rand -hex 8)" \
        -days 3650 -sha256 -extfile "$1.ext" -out "$1.crt" 2>/dev/null
    rm "$1.csr" "$1.ext"
    echo changed
}

if [ ! -f ca.crt ]; then
    $openssl ecparam -name prime256v1 -genkey -noout -out ca.key
    printf '[req]\ndistinguished_name=dn\nx509_extensions=ca\nprompt=no\n[dn]\nCN=power-monitoring CA\n[ca]\nbasicConstraints=critical,CA:TRUE,pathlen:0\nkeyUsage=critical,keyCertSign,cRLSign\nsubjectKeyIdentifier=hash\n' > ca.cnf
    $openssl req -x509 -new -key ca.key -days 3650 -sha256 -config ca.cnf -out ca.crt
    rm ca.cnf
    echo changed
fi

if [ "$(cat server.names 2>/dev/null || true)" != "$names" ]; then
    sign server/server power-monitoring "$(printf 'extendedKeyUsage=serverAuth\nsubjectAltName=%s' "$names")"
    echo "$names" > server.names
fi

for name in "$@"; do
    [ -f "clients/$name.crt" ] || sign "clients/$name" "$name" "extendedKeyUsage=clientAuth"
done

mkdir -p dashboard
[ ! -f clients/dashboard.crt ] || { cp clients/dashboard.crt dashboard/client.crt; cp clients/dashboard.key dashboard/client.key; }
cp ca.crt server/ca.crt; cp ca.crt dashboard/ca.crt
chmod 755 server dashboard; chmod 644 server/* dashboard/*
