#!/usr/bin/env bash
set -euo pipefail

usage() {
    cat <<'HELP'
Usage: ./scripts/manage.sh create-user [--base-url URL] [--admin]

Create a user through hiip's administrator-only API. The script prompts for
the administrator login and the new user's username, email, and password.

  --base-url URL  hiip server URL (default: HIIP_BASE_URL or http://localhost:8080)
  --admin         Create the new user as an administrator
  --help          Show this help

Credentials are prompted without echo and are not accepted as command-line
arguments. Remote servers must use HTTPS.
HELP
}

fail() {
    echo "Error: $*" >&2
    exit 1
}

if (($# == 0)); then
    usage >&2
    exit 2
fi

command_name=$1
shift
if [[ $command_name == -h || $command_name == --help ]]; then
    usage
    exit 0
fi
[[ $command_name == create-user ]] || fail "unsupported command '$command_name' (use create-user)"

base_url=${HIIP_BASE_URL:-http://localhost:8080}
is_admin=false
while (($#)); do
    case "$1" in
        --base-url)
            (($# >= 2)) || fail "--base-url requires a URL"
            base_url=$2
            shift 2
            ;;
        --admin)
            is_admin=true
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *) fail "unknown option '$1'" ;;
    esac
done

for command in curl python3; do
    command -v "$command" >/dev/null 2>&1 || fail "required command not found: $command"
done
[[ -r /dev/tty && -w /dev/tty ]] || fail "an interactive terminal is required to enter credentials"

if ! base_url=$(python3 -c '
import sys
from urllib.parse import urlsplit

try:
    parsed = urlsplit(sys.argv[1])
    host = parsed.hostname
    _ = parsed.port
    valid = (
        parsed.scheme in ("http", "https")
        and host
        and not parsed.username
        and not parsed.password
        and not parsed.query
        and not parsed.fragment
    )
except ValueError:
    valid = False
    host = None

if not valid:
    sys.exit(1)
if parsed.scheme != "https" and host.lower() not in ("localhost", "127.0.0.1", "::1"):
    sys.exit(2)

path = parsed.path.rstrip("/")
print("{}://{}{}".format(parsed.scheme, parsed.netloc, path))
' "$base_url"); then
    fail "provide a valid server URL; use HTTPS for non-local servers"
fi

umask 077
temp_dir=$(mktemp -d "${TMPDIR:-/tmp}/hiip-manage.XXXXXXXX")
trap 'rm -rf -- "$temp_dir"' EXIT
login_payload=$temp_dir/login.json
create_payload=$temp_dir/create-user.json
response_file=$temp_dir/response.json
auth_config=$temp_dir/auth.curl

make_json_payload() {
    local destination=$1
    shift
    local -a keys=() values=()
    while (($#)); do
        (($# >= 2)) || fail "invalid JSON payload fields"
        keys+=("$1")
        values+=("$2")
        shift 2
    done

    printf '%s\0' "${values[@]}" | python3 -c '
import json
import sys

keys = sys.argv[1:]
raw_values = sys.stdin.buffer.read().split(b"\0")
if raw_values and raw_values[-1] == b"":
    raw_values.pop()
if len(raw_values) != len(keys):
    sys.exit("Could not prepare request payload")

payload = {}
for key, raw_value in zip(keys, raw_values):
    value = raw_value.decode("utf-8")
    payload[key] = value == "true" if key in ("isAdmin", "isActive") else value
json.dump(payload, sys.stdout, ensure_ascii=False)
' "${keys[@]}" > "$destination"
}

read -r -p 'Administrator username: ' admin_username </dev/tty
[[ -n $admin_username ]] || fail "administrator username cannot be empty"
read -r -s -p 'Administrator password: ' admin_password </dev/tty
printf '\n' >/dev/tty
[[ -n $admin_password ]] || fail "administrator password cannot be empty"

make_json_payload "$login_payload" username "$admin_username" password "$admin_password"
unset admin_password

echo "Authenticating with hiip at $base_url..."
if ! http_code=$(curl --silent --show-error --connect-timeout 10 --max-time 30 \
    --output "$response_file" --write-out '%{http_code}' \
    -H 'Content-Type: application/json' --data-binary "@$login_payload" \
    "$base_url/api/v1/auth/login"); then
    fail "could not reach hiip at $base_url"
fi
if [[ $http_code != 200 ]]; then
    echo "Administrator login failed (HTTP $http_code):" >&2
    cat "$response_file" >&2
    echo >&2
    exit 1
fi

if ! access_token=$(python3 -c '
import json
import sys

try:
    token = json.load(sys.stdin).get("accessToken")
except (json.JSONDecodeError, AttributeError):
    token = None
if not isinstance(token, str) or not token:
    sys.exit("Login response did not contain an access token")
print(token)
' < "$response_file"); then
    fail "hiip returned an invalid login response"
fi
[[ $access_token =~ ^[A-Za-z0-9._-]+$ ]] || fail "hiip returned an invalid access token"
printf 'header = "Authorization: Bearer %s"\n' "$access_token" > "$auth_config"
unset access_token admin_username

read -r -p 'New username: ' new_username </dev/tty
[[ -n $new_username ]] || fail "new username cannot be empty"
read -r -p 'New user email: ' new_email </dev/tty
[[ -n $new_email ]] || fail "new user email cannot be empty"
read -r -s -p 'New user password: ' new_password </dev/tty
printf '\n' >/dev/tty
[[ -n $new_password ]] || fail "new user password cannot be empty"
read -r -s -p 'Confirm new user password: ' password_confirmation </dev/tty
printf '\n' >/dev/tty
[[ $new_password == "$password_confirmation" ]] || fail "passwords do not match"
unset password_confirmation

make_json_payload "$create_payload" \
    username "$new_username" password "$new_password" email "$new_email" \
    isAdmin "$is_admin" isActive true
unset new_password

echo "Creating user '$new_username'..."
if ! http_code=$(curl --silent --show-error --connect-timeout 10 --max-time 30 \
    --output "$response_file" --write-out '%{http_code}' \
    --config "$auth_config" -H 'Content-Type: application/json' \
    --data-binary "@$create_payload" "$base_url/api/v1/users"); then
    fail "could not reach hiip at $base_url"
fi
if [[ $http_code != 201 ]]; then
    echo "User creation failed (HTTP $http_code):" >&2
    cat "$response_file" >&2
    echo >&2
    exit 1
fi

if $is_admin; then
    echo "Created user '$new_username' with administrator privileges."
else
    echo "Created user '$new_username'."
fi