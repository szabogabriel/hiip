#!/usr/bin/env bash
set -euo pipefail

ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
TEMP=$(mktemp -d)
trap 'rm -rf -- "$TEMP"' EXIT
mkdir -p "$TEMP/project" "$TEMP/bin"
cp "$ROOT/start.sh" "$TEMP/project/start.sh"

cat > "$TEMP/bin/mvn" <<'EOF'
#!/usr/bin/env bash
set -e
[[ ${FAIL_BUILD:-} != true ]] || exit 1
mkdir -p target
touch target/data-storage-1.0.0.jar
EOF
cat > "$TEMP/bin/java" <<'EOF'
#!/usr/bin/env bash
set -e
printf '%s\n' "$HIIP_DATASOURCE_URL" > "$RESULT_DIR/datasource"
printf '%s\n' "$HIIP_JWT_SECRET" > "$RESULT_DIR/secret"
printf '%s\n' "$@" > "$RESULT_DIR/args"
EOF
chmod +x "$TEMP/bin/mvn" "$TEMP/bin/java"
export PATH="$TEMP/bin:$PATH" RESULT_DIR="$TEMP"
export HIIP_ADMIN_USERNAME=test-admin HIIP_ADMIN_PASSWORD='Test-Password!42-Long' HIIP_ADMIN_EMAIL=test@example.invalid
unset HIIP_JWT_SECRET HIIP_DATASOURCE_URL SPRING_DATASOURCE_URL SPRING_APPLICATION_JSON

cd "$TEMP/project"
./start.sh -- --server.port=9090 > "$TEMP/output"
[[ -f .hiip/jwt-secret && $(stat -c '%a' .hiip/jwt-secret) == 600 ]]
[[ $(stat -c '%a' .hiip) == 700 ]]
[[ $(wc -c < .hiip/jwt-secret) -ge 64 ]]
[[ $(cat "$TEMP/datasource") == "jdbc:h2:file:$TEMP/project/.hiip/data/hiipdb;DB_CLOSE_ON_EXIT=FALSE" ]]
grep -qx -- '--server.port=9090' "$TEMP/args"
[[ $(cat .hiip/jwt-secret) == "$(cat "$TEMP/secret")" ]]
cp .hiip/jwt-secret "$TEMP/original-key"
./start.sh > "$TEMP/output"
cmp .hiip/jwt-secret "$TEMP/original-key"

cat > .env <<'EOF'
HIIP_DATASOURCE_URL='jdbc:postgresql://db:5432/hiip?ssl=true&foo=bar'
HIIP_JWT_SECRET='explicit-test-key-for-launcher-configuration-only'
EOF
./start.sh > "$TEMP/output"
[[ $(cat "$TEMP/datasource") == 'jdbc:postgresql://db:5432/hiip?ssl=true&foo=bar' ]]
[[ $(cat "$TEMP/secret") == 'explicit-test-key-for-launcher-configuration-only' ]]
cmp .hiip/jwt-secret "$TEMP/original-key"

rm .env
unset HIIP_ADMIN_USERNAME HIIP_ADMIN_PASSWORD HIIP_ADMIN_EMAIL
if ./start.sh > "$TEMP/output" 2>&1; then
    echo 'Expected non-interactive first-run provisioning to fail' >&2
    exit 1
fi
grep -q 'Administrator credentials are required' "$TEMP/output"

export HIIP_ADMIN_USERNAME=test-admin HIIP_ADMIN_PASSWORD='Test-Password!42-Long' HIIP_ADMIN_EMAIL=test@example.invalid FAIL_BUILD=true
rm -f "$TEMP/args"
if ./start.sh > "$TEMP/output" 2>&1; then
    echo 'Expected a failed build to stop the launcher' >&2
    exit 1
fi
[[ ! -e $TEMP/args ]]
echo 'Root launcher tests passed.'