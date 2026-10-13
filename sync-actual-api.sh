#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BRIDGE_DIR="$ROOT_DIR/actual-bridge"

cd "$BRIDGE_DIR"

echo "======================================"
echo " Comprobando Actual Budget API"
echo "======================================"

# Cargar variables de entorno del proyecto
set -a
source "$ROOT_DIR/.env"
set +a

# Comprobar URL configurada
: "${ACTUAL_SERVER_URL:?Falta ACTUAL_SERVER_URL}"

# Obtener la version real del servidor
SERVER_VERSION=$(
  curl --fail --silent --show-error \
    --max-time 15 \
    "$ACTUAL_SERVER_URL/info" |
    node -e "
      let data = '';
      process.stdin.on('data', c => data += c);
      process.stdin.on('end', () => {
        const version = JSON.parse(data).build?.version;
        if (!/^[0-9]+\.[0-9]+\.[0-9]+$/.test(version || '')) {
          process.exit(1);
        }
        console.log(version);
      });
    "
)

# Obtener la version instalada de la API
API_VERSION=$(
  node -p "require('./node_modules/@actual-app/api/package.json').version"
)

echo "Actual Server: $SERVER_VERSION"
echo "Actual API:    $API_VERSION"

if [[ "$SERVER_VERSION" == "$API_VERSION" ]]; then
  echo "Versiones correctas. No es necesario actualizar."
else
  echo "Versiones diferentes. Actualizando API..."

  # Verificar disponibilidad de la version
  npm view "@actual-app/api@$SERVER_VERSION" version >/dev/null

  # Guardar configuracion anterior
  cp package.json package.json.bak
  cp package-lock.json package-lock.json.bak

  # Instalar version exacta
  npm install "@actual-app/api@$SERVER_VERSION" --save-exact

  echo "API actualizada a $SERVER_VERSION."
fi

# Comprobar siempre la conexion y sincronizacion
echo
echo "Comprobando conexion con Actual Budget..."

node index.js get-accounts >/dev/null

echo "Conexion y sincronizacion correctas."
echo "Portfolio Sync puede continuar."
