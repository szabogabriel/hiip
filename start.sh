#!/usr/bin/env bash
set -euo pipefail

ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
cd "$ROOT"

usage() {
    cat <<'HELP'
Usage: ./start.sh [--init-admin] [-- Spring Boot arguments...]

Build and start hiip. On first local startup, prompts for an administrator and
creates a persistent JWT secret. Existing environment variables are supported.
If present, .env is loaded as a trusted shell file before startup.

  --init-admin  Prompt for administrator credentials, even with an existing DB
  --help        Show this help

Without a configured datasource, data is stored in .hiip/data/. The signing key
is stored in .hiip/jwt-secret unless HIIP_JWT_SECRET is already configured.
Keep the key and database backed up securely; replacing the key invalidates tokens.
HELP
}

init_admin=false
while (($#)); do
    case "$1" in
        --init-admin) init_admin=true; shift ;;
        -h|--help) usage; exit 0 ;;
        --) shift; break ;;
        *) echo "Unknown option: $1 (use -- before Spring Boot arguments)" >&2; exit 2 ;;
    esac
done

if [[ -f .env ]]; then
    # This file is intentionally sourced: only use configuration you trust.
    set -a
    # shellcheck source=/dev/null
    source .env
    set +a
fi

for command in java openssl; do
    if ! command -v "$command" >/dev/null 2>&1; then
        echo "Required command not found: $command" >&2
        exit 1
    fi
done
if [[ -x ./mvnw ]]; then
    maven=(./mvnw)
elif command -v mvn >/dev/null 2>&1; then
    maven=(mvn)
else
    echo "Maven is required (or provide an executable Maven wrapper)." >&2
    exit 1
fi

umask 077
mkdir -p .hiip
chmod 700 .hiip

if [[ -z ${HIIP_JWT_SECRET:-} ]]; then
    secret_file=.hiip/jwt-secret
    if [[ ! -e $secret_file ]]; then
        temp_file=$(mktemp .hiip/jwt-secret.XXXXXXXX)
        trap 'rm -f -- "$temp_file"' EXIT
        openssl rand -base64 64 | tr -d '\n' > "$temp_file"
        # A concurrent launcher may have created the key first; never replace it.
        if ln "$temp_file" "$secret_file" 2>/dev/null; then
            echo "Generated a persistent JWT signing secret in $secret_file."
        elif [[ ! -f $secret_file ]]; then
            echo "Could not create $secret_file." >&2
            exit 1
        fi
        rm -f -- "$temp_file"
        trap - EXIT
    fi
    if [[ ! -f $secret_file || -L $secret_file ]]; then
        echo "JWT secret must be a regular file: $secret_file" >&2
        exit 1
    fi
    chmod 600 "$secret_file"
    HIIP_JWT_SECRET=$(<"$secret_file")
    export HIIP_JWT_SECRET
fi

new_database=false
if [[ -z ${HIIP_DATASOURCE_URL:-} && -z ${SPRING_DATASOURCE_URL:-} && -z ${SPRING_APPLICATION_JSON:-} ]]; then
    mkdir -p .hiip/data
    [[ -f .hiip/data/hiipdb.mv.db ]] || new_database=true
    export HIIP_DATASOURCE_URL="jdbc:h2:file:$ROOT/.hiip/data/hiipdb;DB_CLOSE_ON_EXIT=FALSE"
elif [[ ${HIIP_DATASOURCE_URL:-${SPRING_DATASOURCE_URL:-}} == jdbc:h2:mem:* ]]; then
    new_database=true
fi

if $init_admin || { $new_database && [[ -z ${HIIP_ADMIN_USERNAME:-} || -z ${HIIP_ADMIN_PASSWORD:-} || -z ${HIIP_ADMIN_EMAIL:-} ]]; }; then
    if [[ ! -t 0 ]]; then
        echo "Administrator credentials are required for a new local database; set HIIP_ADMIN_USERNAME, HIIP_ADMIN_PASSWORD and HIIP_ADMIN_EMAIL." >&2
        exit 1
    fi
    echo "Enter administrator credentials (password: 16–72 UTF-8 bytes and must meet the password policy)."
    read -r -p "Administrator username: " HIIP_ADMIN_USERNAME
    read -r -p "Administrator email: " HIIP_ADMIN_EMAIL
    read -r -s -p "Administrator password: " HIIP_ADMIN_PASSWORD
    echo
    read -r -s -p "Confirm password: " password_confirmation
    echo
    if [[ -z $HIIP_ADMIN_PASSWORD || $HIIP_ADMIN_PASSWORD != "$password_confirmation" ]]; then
        echo "Passwords are empty or do not match." >&2
        exit 1
    fi
    unset password_confirmation
    export HIIP_ADMIN_USERNAME HIIP_ADMIN_EMAIL HIIP_ADMIN_PASSWORD
fi

echo "Building hiip (tests skipped; run 'mvn test' separately)..."
"${maven[@]}" -q -DskipTests package
jar=target/data-storage-1.0.0.jar
if [[ ! -f $jar ]]; then
    echo "Build did not produce $jar." >&2
    exit 1
fi
echo "Starting hiip. Press Ctrl+C to stop."
exec java -jar "$jar" "$@"