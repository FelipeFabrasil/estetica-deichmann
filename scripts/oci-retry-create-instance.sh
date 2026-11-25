#!/usr/bin/env bash
# Retries OCI Always Free instance creation until capacity is available.
# Primary script for Felipe is the PowerShell version; this is an optional Unix helper.
#
# Required (flag or env):
#   --compartment-id / OCI_COMPARTMENT_ID
#   --subnet-id      / OCI_SUBNET_ID
#   --image-id       / OCI_IMAGE_ID
#   --ssh-public-key / OCI_SSH_PUBLIC_KEY_FILE
#
# Defaults: region=sa-saopaulo-1, shape=VM.Standard.A1.Flex (1 OCPU / 6 GB),
# display-name=estetica-deichmann, retry every 60s.
# Pass --fallback-e2-micro to also try VM.Standard.E2.1.Micro each cycle.

set -u

COMPARTMENT_ID="${OCI_COMPARTMENT_ID:-}"
SUBNET_ID="${OCI_SUBNET_ID:-}"
IMAGE_ID="${OCI_IMAGE_ID:-}"
SSH_PUBLIC_KEY_FILE="${OCI_SSH_PUBLIC_KEY_FILE:-}"
AVAILABILITY_DOMAIN="${OCI_AVAILABILITY_DOMAIN:-}"
DISPLAY_NAME="${OCI_DISPLAY_NAME:-estetica-deichmann}"
SHAPE="${OCI_SHAPE:-VM.Standard.A1.Flex}"
OCPUS="${OCI_OCPUS:-1}"
MEMORY_IN_GBS="${OCI_MEMORY_IN_GBS:-6}"
REGION="${OCI_REGION:-sa-saopaulo-1}"
ASSIGN_PUBLIC_IP="${OCI_ASSIGN_PUBLIC_IP:-true}"
RETRY_SECONDS=60
FALLBACK_E2=0
MAX_ATTEMPTS=0

usage() {
  cat <<'EOF'
Usage: oci-retry-create-instance.sh [options]

  --compartment-id OCID     (or OCI_COMPARTMENT_ID)
  --subnet-id OCID          (or OCI_SUBNET_ID)
  --image-id OCID           (or OCI_IMAGE_ID)
  --ssh-public-key PATH     (or OCI_SSH_PUBLIC_KEY_FILE)
  --availability-domain AD  (or OCI_AVAILABILITY_DOMAIN; auto-detected if omitted)
  --display-name NAME       default: estetica-deichmann
  --shape SHAPE             default: VM.Standard.A1.Flex
  --ocpus N                 default: 1 (Flex only)
  --memory-in-gbs N         default: 6 (Flex only)
  --region REGION           default: sa-saopaulo-1
  --assign-public-ip true|false
  --retry-seconds N         default: 60
  --fallback-e2-micro       also try VM.Standard.E2.1.Micro on capacity errors
  --max-attempts N          0 = unlimited (default)
  -h, --help
EOF
}

log() {
  local level="$1"; shift
  printf '[%s] [%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$level" "$*"
}

short_err() {
  local t
  t=$(echo "$1" | tr '\n' ' ' | sed 's/  */ /g' | cut -c1-240)
  echo "$t"
}

is_retryable() {
  local t
  t=$(echo "$1" | tr '[:upper:]' '[:lower:]')
  case "$t" in
    *'out of capacity'*|*'out of host capacity'*|*'internalerror'*|*'too many requests'*|*'rate limit'*|*'throttl'*|*'status: 429'*|*'status 429'*|*'http 429'*|*'status: 500'*|*'status 500'*|*'http 500'*|*'serviceunavailable'*|*'temporarily unavailable'*|*'capacity'*)
      return 0 ;;
  esac
  return 1
}

is_permanent() {
  local t
  t=$(echo "$1" | tr '[:upper:]' '[:lower:]')
  if is_retryable "$1"; then
    return 1
  fi
  case "$t" in
    *'notauthenticated'*|*'notauthorizedornotfound'*|*'unauthorized'*|*'authentication'*|*'invalidparameter'*|*'invalid parameter'*|*'missingparameter'*|*'cannot parse'*|*'no such file'*|*'does not exist'*|*' 404'*|*' 401'*|*' 403'*|*'config file'*|*'key file'*|*'fingerprint'*|*'tenancy'*|*'user ocid'*|*'shapeconfig'*|*'is not supported'*|*'not supported for shape'*|*'invalid image'*|*'incompatible shape'*)
      return 0 ;;
  esac
  return 1
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --compartment-id) COMPARTMENT_ID="$2"; shift 2 ;;
    --subnet-id) SUBNET_ID="$2"; shift 2 ;;
    --image-id) IMAGE_ID="$2"; shift 2 ;;
    --ssh-public-key) SSH_PUBLIC_KEY_FILE="$2"; shift 2 ;;
    --availability-domain) AVAILABILITY_DOMAIN="$2"; shift 2 ;;
    --display-name) DISPLAY_NAME="$2"; shift 2 ;;
    --shape) SHAPE="$2"; shift 2 ;;
    --ocpus) OCPUS="$2"; shift 2 ;;
    --memory-in-gbs) MEMORY_IN_GBS="$2"; shift 2 ;;
    --region) REGION="$2"; shift 2 ;;
    --assign-public-ip) ASSIGN_PUBLIC_IP="$2"; shift 2 ;;
    --retry-seconds) RETRY_SECONDS="$2"; shift 2 ;;
    --fallback-e2-micro) FALLBACK_E2=1; shift ;;
    --max-attempts) MAX_ATTEMPTS="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) log ERROR "Unknown arg: $1"; usage; exit 2 ;;
  esac
done

if ! command -v oci >/dev/null 2>&1; then
  log ERROR "OCI CLI not found. Install: https://docs.oracle.com/en-us/iaas/Content/API/SDKDocs/cliinstall.htm"
  log ERROR "Then: oci setup config"
  exit 2
fi

missing=()
[[ -z "$COMPARTMENT_ID" ]] && missing+=("compartment-id / OCI_COMPARTMENT_ID")
[[ -z "$SUBNET_ID" ]] && missing+=("subnet-id / OCI_SUBNET_ID")
[[ -z "$IMAGE_ID" ]] && missing+=("image-id / OCI_IMAGE_ID")
[[ -z "$SSH_PUBLIC_KEY_FILE" ]] && missing+=("ssh-public-key / OCI_SSH_PUBLIC_KEY_FILE")
if ((${#missing[@]})); then
  log ERROR "Missing required values: ${missing[*]}"
  exit 2
fi
if [[ ! -f "$SSH_PUBLIC_KEY_FILE" ]]; then
  log ERROR "SSH public key file not found: $SSH_PUBLIC_KEY_FILE"
  exit 2
fi

if [[ -z "$AVAILABILITY_DOMAIN" ]]; then
  log INFO "Resolving availability domain for compartment in $REGION..."
  ad_json=$(oci iam availability-domain list --compartment-id "$COMPARTMENT_ID" --region "$REGION" --all --output json 2>&1) || {
    log ERROR "Failed to list ADs: $(short_err "$ad_json")"
    exit 3
  }
  AVAILABILITY_DOMAIN=$(echo "$ad_json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"][0]["name"])' 2>/dev/null) || true
  if [[ -z "$AVAILABILITY_DOMAIN" ]]; then
    log ERROR "Could not parse AD list. Set --availability-domain or OCI_AVAILABILITY_DOMAIN."
    exit 3
  fi
  log INFO "Using availability domain: $AVAILABILITY_DOMAIN"
fi

launch_one() {
  local launch_shape="$1"
  local shape_args=()
  if [[ "$launch_shape" == *.Flex ]]; then
    shape_args=(--shape-config "{\"ocpus\":${OCPUS},\"memoryInGBs\":${MEMORY_IN_GBS}}")
  fi
  log INFO "Launching shape=$launch_shape displayName=$DISPLAY_NAME region=$REGION ad=$AVAILABILITY_DOMAIN"
  # shellcheck disable=SC2068
  out=$(oci compute instance launch \
    --compartment-id "$COMPARTMENT_ID" \
    --availability-domain "$AVAILABILITY_DOMAIN" \
    --display-name "$DISPLAY_NAME" \
    --shape "$launch_shape" \
    --subnet-id "$SUBNET_ID" \
    --image-id "$IMAGE_ID" \
    --assign-public-ip "$ASSIGN_PUBLIC_IP" \
    --ssh-authorized-keys-file "$SSH_PUBLIC_KEY_FILE" \
    --region "$REGION" \
    ${shape_args[@]+"${shape_args[@]}"} \
    --wait-for-state RUNNING \
    --wait-interval-seconds 15 \
    --max-wait-seconds 1200 2>&1)
  code=$?
  printf '%s\n' "$out"
  return "$code"
}

log INFO "Starting capacity retry (interval=${RETRY_SECONDS}s, shape=$SHAPE, fallbackE2=$FALLBACK_E2, maxAttempts=${MAX_ATTEMPTS:-unlimited})"
log INFO "Leave this terminal open overnight if needed. Ctrl+C to stop."

attempt=0
while true; do
  attempt=$((attempt + 1))
  if [[ "$MAX_ATTEMPTS" -gt 0 && "$attempt" -gt "$MAX_ATTEMPTS" ]]; then
    log ERROR "Reached MaxAttempts=$MAX_ATTEMPTS without success."
    exit 1
  fi

  shapes=("$SHAPE")
  if [[ "$FALLBACK_E2" -eq 1 && "$SHAPE" != "VM.Standard.E2.1.Micro" ]]; then
    shapes+=("VM.Standard.E2.1.Micro")
  fi

  retry_cycle=0
  for s in "${shapes[@]}"; do
    set +e
    result=$(launch_one "$s")
    code=$?
    set -e
    if [[ "$code" -eq 0 ]]; then
      log OK "SUCCESS — instance launched (shape=$s)."
      echo "$result"
      exit 0
    fi
    short=$(short_err "$result")
    log WARN "Attempt $attempt shape=$s failed (exit=$code): $short"
    if is_permanent "$result"; then
      log ERROR "Permanent / config error — not retrying."
      echo "$result"
      exit 4
    fi
    if is_retryable "$result"; then
      retry_cycle=1
      continue
    fi
    log ERROR "Unrecognized error — treating as permanent."
    echo "$result"
    exit 5
  done

  if [[ "$retry_cycle" -ne 1 ]]; then
    log ERROR "No retryable shape left this cycle."
    exit 5
  fi

  log INFO "Capacity/rate-limit — sleeping ${RETRY_SECONDS}s before attempt $((attempt + 1))..."
  sleep "$RETRY_SECONDS"
done
