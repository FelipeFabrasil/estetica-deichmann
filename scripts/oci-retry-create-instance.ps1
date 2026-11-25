<#
.SYNOPSIS
  Retries OCI Always Free instance creation until capacity is available.

.DESCRIPTION
  Calls oci compute instance launch every 60 seconds while Sao Paulo
  (sa-saopaulo-1) returns Out of capacity / Too many requests / related 429/500.
  Stops with exit 0 on success. Exits non-zero on auth/config/permanent errors.

  Prefer Ampere A1.Flex (1 OCPU / 6 GB). Pass -FallbackToE2Micro to try
  VM.Standard.E2.1.Micro after A1 failures that look like capacity/shape limits.

  Compatible with Windows PowerShell 5.1 and PowerShell 7+.

  Tenancy OCID (often usable as root compartment): after "oci setup config",
  read tenancy= from ~/.oci/config, e.g.:
    Select-String -Path "$env:USERPROFILE\.oci\config" -Pattern '^tenancy\s*='
  Or: oci iam compartment get --compartment-id <tenancy-ocid> --query data.id --raw-output

.PARAMETER CompartmentId
  Compartment OCID (required). Env: OCI_COMPARTMENT_ID
  Tip: root tenancy OCID from ~/.oci/config (tenancy=) works as compartment.

.PARAMETER SubnetId
  Subnet OCID with public IP allowed (required). Env: OCI_SUBNET_ID

.PARAMETER ImageId
  Ubuntu image OCID for sa-saopaulo-1 (required). Env: OCI_IMAGE_ID
  Find with: oci compute image list --compartment-id ... --operating-system "Canonical Ubuntu" --shape VM.Standard.A1.Flex --region sa-saopaulo-1

.PARAMETER SshPublicKeyFile
  Path to SSH public key (.pub). Env: OCI_SSH_PUBLIC_KEY_FILE

.PARAMETER AvailabilityDomain
  AD name. Default: first AD for the compartment in the region. Env: OCI_AVAILABILITY_DOMAIN

.PARAMETER DisplayName
  Instance display name. Default: estetica-deichmann. Env: OCI_DISPLAY_NAME

.PARAMETER Shape
  Compute shape. Default: VM.Standard.A1.Flex. Env: OCI_SHAPE

.PARAMETER Ocpus
  OCPUs for Flex shapes. Default: 1. Env: OCI_OCPUS

.PARAMETER MemoryInGBs
  Memory for Flex shapes. Default: 6. Env: OCI_MEMORY_IN_GBS

.PARAMETER Region
  Region. Default: sa-saopaulo-1. Env: OCI_REGION

.PARAMETER AssignPublicIp
  Assign public IPv4. Default: true. Env: OCI_ASSIGN_PUBLIC_IP

.PARAMETER RetrySeconds
  Seconds between attempts. Default: 60.

.PARAMETER FallbackToE2Micro
  After capacity errors on A1.Flex, also try VM.Standard.E2.1.Micro each cycle.

.PARAMETER MaxAttempts
  Optional safety cap (0 = unlimited). Default: 0.

.EXAMPLE
  .\scripts\oci-retry-create-instance.ps1 `
    -CompartmentId 'ocid1.compartment.oc1..aaaa...' `
    -SubnetId 'ocid1.subnet.oc1.sa-saopaulo-1.aaaa...' `
    -ImageId 'ocid1.image.oc1.sa-saopaulo-1.aaaa...' `
    -SshPublicKeyFile "$env:USERPROFILE\.ssh\id_rsa.pub"

.EXAMPLE
  .\scripts\oci-retry-create-instance.ps1 -FallbackToE2Micro ...
#>
[CmdletBinding()]
param(
    [string]$CompartmentId = $env:OCI_COMPARTMENT_ID,
    [string]$SubnetId = $env:OCI_SUBNET_ID,
    [string]$ImageId = $env:OCI_IMAGE_ID,
    [string]$SshPublicKeyFile = $env:OCI_SSH_PUBLIC_KEY_FILE,
    [string]$AvailabilityDomain = $env:OCI_AVAILABILITY_DOMAIN,
    [string]$DisplayName = $(if ($env:OCI_DISPLAY_NAME) { $env:OCI_DISPLAY_NAME } else { 'estetica-deichmann' }),
    [string]$Shape = $(if ($env:OCI_SHAPE) { $env:OCI_SHAPE } else { 'VM.Standard.A1.Flex' }),
    [double]$Ocpus = $(if ($env:OCI_OCPUS) { [double]$env:OCI_OCPUS } else { 1 }),
    [double]$MemoryInGBs = $(if ($env:OCI_MEMORY_IN_GBS) { [double]$env:OCI_MEMORY_IN_GBS } else { 6 }),
    [string]$Region = $(if ($env:OCI_REGION) { $env:OCI_REGION } else { 'sa-saopaulo-1' }),
    [string]$AssignPublicIp = $(if ($env:OCI_ASSIGN_PUBLIC_IP) { $env:OCI_ASSIGN_PUBLIC_IP } else { 'true' }),
    [int]$RetrySeconds = 60,
    [switch]$FallbackToE2Micro,
    [int]$MaxAttempts = 0
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Continue'

function Write-Log {
    param(
        [string]$Message,
        [string]$Level = 'INFO'
    )
    $ts = Get-Date -Format 'yyyy-MM-dd HH:mm:ss'
    Write-Host ("[{0}] [{1}] {2}" -f $ts, $Level, $Message)
}

function Test-OciCli {
    $cmd = Get-Command oci -ErrorAction SilentlyContinue
    if (-not $cmd) {
        Write-Log "OCI CLI not found on PATH. Install: https://docs.oracle.com/en-us/iaas/Content/API/SDKDocs/cliinstall.htm" 'ERROR'
        Write-Log "Windows (PowerShell as Admin): winget install Oracle.OCI.CLI  - or pip install oci-cli" 'ERROR'
        Write-Log "Then run: oci setup config" 'ERROR'
        exit 2
    }
}

function Get-ShortError {
    param([string]$Text)
    if ([string]::IsNullOrWhiteSpace($Text)) {
        return '(no error output)'
    }
    $one = ($Text -replace '\s+', ' ').Trim()
    if ($one.Length -gt 240) {
        return $one.Substring(0, 240) + '...'
    }
    return $one
}

function Test-RetryableError {
    param(
        [string]$Text,
        [int]$ExitCode
    )
    $t = $Text.ToLowerInvariant()
    $patterns = @(
        'out of capacity',
        'out of host capacity',
        'internalerror',
        'too many requests',
        'too manyrequest',
        'rate limit',
        'throttl',
        'status: 429',
        'status 429',
        'http 429',
        'status: 500',
        'status 500',
        'http 500',
        'serviceunavailable',
        'temporarily unavailable',
        'capacity'
    )
    foreach ($p in $patterns) {
        if ($t -like ("*{0}*" -f $p)) {
            return $true
        }
    }
    # Some CLI wrappers only put a code on stderr with empty body
    if ($ExitCode -eq 429 -or $ExitCode -eq 500) {
        return $true
    }
    return $false
}

function Test-PermanentError {
    param([string]$Text)
    $t = $Text.ToLowerInvariant()
    $patterns = @(
        'notauthenticated',
        'notauthorizedornotfound',
        'unauthorized',
        'authentication',
        'invalidparameter',
        'invalid parameter',
        'missingparameter',
        'cannot parse',
        'must be in json format',
        'must be in json',
        'not in json format',
        'no such file',
        'does not exist',
        '404',
        '401',
        '403',
        'config file',
        'key file',
        'fingerprint',
        'tenancy',
        'user ocid',
        'shapeconfig',
        'shape_config',
        'is not supported',
        'not supported for shape',
        'invalid image',
        'incompatible shape'
    )
    foreach ($p in $patterns) {
        if ($t -like ("*{0}*" -f $p)) {
            # Capacity messages sometimes include InternalError + capacity - prefer retry
            if (Test-RetryableError -Text $Text -ExitCode 0) {
                return $false
            }
            return $true
        }
    }
    return $false
}

function Resolve-AvailabilityDomain {
    param(
        [string]$CompId,
        [string]$Reg
    )
    if ($AvailabilityDomain) {
        return $AvailabilityDomain
    }
    Write-Log ("Resolving availability domain for compartment in {0}..." -f $Reg)
    $raw = & oci iam availability-domain list --compartment-id $CompId --region $Reg --all --output json 2>&1
    $code = $LASTEXITCODE
    $text = ($raw | Out-String)
    if ($code -ne 0) {
        Write-Log ("Failed to list ADs: {0}" -f (Get-ShortError $text)) 'ERROR'
        exit 3
    }
    try {
        $json = $text | ConvertFrom-Json
        $name = $json.data[0].name
        if (-not $name) {
            throw 'empty AD list'
        }
        Write-Log ("Using availability domain: {0}" -f $name)
        return $name
    }
    catch {
        Write-Log ("Could not parse AD list. Set -AvailabilityDomain or OCI_AVAILABILITY_DOMAIN. {0}" -f (Get-ShortError $text)) 'ERROR'
        exit 3
    }
}

function New-ShapeConfigJson {
    param(
        [object]$Ocpus,
        [object]$MemoryInGBs
    )
    # Manual JSON (ASCII). Avoid ConvertTo-Json + inline CLI argv on WinPS 5.1,
    # which mangles quotes so OCI reports "must be in JSON format".
    $o = [int][math]::Round([double]$Ocpus)
    $m = [int][math]::Round([double]$MemoryInGBs)
    return ('{{"ocpus":{0},"memoryInGBs":{1}}}' -f $o, $m)
}

function Invoke-InstanceLaunch {
    param(
        [string]$LaunchShape,
        [string]$Ad,
        [object]$ShapeOcpus,
        [object]$ShapeMemory
    )

    # Do not use $args (automatic variable). Build CLI argv explicitly.
    $ociArgs = @(
        'compute', 'instance', 'launch',
        '--compartment-id', $CompartmentId,
        '--availability-domain', $Ad,
        '--display-name', $DisplayName,
        '--shape', $LaunchShape,
        '--subnet-id', $SubnetId,
        '--image-id', $ImageId,
        '--assign-public-ip', $AssignPublicIp,
        '--ssh-authorized-keys-file', $SshPublicKeyFile,
        '--region', $Region,
        '--wait-for-state', 'RUNNING',
        '--wait-interval-seconds', '15',
        '--max-wait-seconds', '1200'
    )

    $shapeConfigFile = $null
    if ($LaunchShape -like '*.Flex' -and $null -ne $ShapeOcpus -and $null -ne $ShapeMemory) {
        $shapeJson = New-ShapeConfigJson -Ocpus $ShapeOcpus -MemoryInGBs $ShapeMemory
        $tempRoot = [System.IO.Path]::GetTempPath()
        $shapeConfigFile = Join-Path $tempRoot ('oci-shape-config-{0}.json' -f ([guid]::NewGuid().ToString('N')))
        # UTF-8 without BOM; OCI reads file:// complex types reliably on Windows.
        $utf8NoBom = New-Object System.Text.UTF8Encoding $false
        [System.IO.File]::WriteAllText($shapeConfigFile, $shapeJson, $utf8NoBom)
        $shapeFileUri = 'file://' + ($shapeConfigFile -replace '\\', '/')
        Write-Log ("shape-config JSON={0} via {1}" -f $shapeJson, $shapeFileUri)
        $ociArgs += @('--shape-config', $shapeFileUri)
    }

    Write-Log ("Launching shape={0} displayName={1} region={2} ad={3}" -f $LaunchShape, $DisplayName, $Region, $Ad)
    try {
        $output = & oci @ociArgs 2>&1
        $code = $LASTEXITCODE
        $text = ($output | Out-String)
        return @{ ExitCode = $code; Text = $text }
    }
    finally {
        if ($shapeConfigFile -and (Test-Path -LiteralPath $shapeConfigFile)) {
            Remove-Item -LiteralPath $shapeConfigFile -Force -ErrorAction SilentlyContinue
        }
    }
}

# ---- validate ----
Test-OciCli

$missing = @()
if ([string]::IsNullOrWhiteSpace($CompartmentId)) { $missing += 'CompartmentId / OCI_COMPARTMENT_ID' }
if ([string]::IsNullOrWhiteSpace($SubnetId)) { $missing += 'SubnetId / OCI_SUBNET_ID' }
if ([string]::IsNullOrWhiteSpace($ImageId)) { $missing += 'ImageId / OCI_IMAGE_ID' }
if ([string]::IsNullOrWhiteSpace($SshPublicKeyFile)) { $missing += 'SshPublicKeyFile / OCI_SSH_PUBLIC_KEY_FILE' }

if ($missing.Count -gt 0) {
    Write-Log ("Missing required values: {0}" -f ($missing -join ', ')) 'ERROR'
    Write-Log "Tip: compartment can be tenancy OCID from ~/.oci/config (tenancy=). See docs/deploy-oracle-cloud.md." 'ERROR'
    Write-Log "See docs/deploy-oracle-cloud.md (section OCI CLI retry)." 'ERROR'
    exit 2
}

if (-not (Test-Path -LiteralPath $SshPublicKeyFile)) {
    Write-Log ("SSH public key file not found: {0}" -f $SshPublicKeyFile) 'ERROR'
    exit 2
}

$ad = Resolve-AvailabilityDomain -CompId $CompartmentId -Reg $Region

$maxLabel = if ($MaxAttempts -eq 0) { 'unlimited' } else { "$MaxAttempts" }
Write-Log ("Starting capacity retry (interval={0}s, shape={1}, fallbackE2={2}, maxAttempts={3})" -f $RetrySeconds, $Shape, $FallbackToE2Micro, $maxLabel)
Write-Log "Leave this window open overnight if needed. Ctrl+C to stop."

$attempt = 0
while ($true) {
    $attempt++
    if ($MaxAttempts -gt 0 -and $attempt -gt $MaxAttempts) {
        Write-Log ("Reached MaxAttempts={0} without success." -f $MaxAttempts) 'ERROR'
        exit 1
    }

    $shapesToTry = @(
        @{ Shape = $Shape; Ocpus = $Ocpus; Memory = $MemoryInGBs }
    )
    if ($FallbackToE2Micro -and $Shape -ne 'VM.Standard.E2.1.Micro') {
        $shapesToTry += @{ Shape = 'VM.Standard.E2.1.Micro'; Ocpus = $null; Memory = $null }
    }

    $retryThisCycle = $false
    foreach ($s in $shapesToTry) {
        $result = Invoke-InstanceLaunch -LaunchShape $s.Shape -Ad $ad -ShapeOcpus $s.Ocpus -ShapeMemory $s.Memory
        if ($result.ExitCode -eq 0) {
            Write-Log ("SUCCESS - instance launched (shape={0})." -f $s.Shape) 'OK'
            try {
                $json = $result.Text | ConvertFrom-Json
                $id = $json.data.id
                if ($id) {
                    Write-Log ("Instance OCID: {0}" -f $id) 'OK'
                }
            }
            catch {
                # ignore JSON parse for success path; OCI already returned 0
            }
            Write-Host $result.Text
            exit 0
        }

        $short = Get-ShortError $result.Text
        Write-Log ("Attempt {0} shape={1} failed (exit={2}): {3}" -f $attempt, $s.Shape, $result.ExitCode, $short) 'WARN'

        if (Test-PermanentError -Text $result.Text) {
            Write-Log "Permanent / config error - not retrying. Fix params or OCI CLI config and re-run." 'ERROR'
            Write-Host $result.Text
            exit 4
        }

        if (Test-RetryableError -Text $result.Text -ExitCode $result.ExitCode) {
            $retryThisCycle = $true
            continue
        }

        # Unknown failure: treat as permanent to avoid burning the night on bad args
        Write-Log "Unrecognized error - treating as permanent (exit non-zero). Re-run with fixed params if this was capacity-related." 'ERROR'
        Write-Host $result.Text
        exit 5
    }

    if (-not $retryThisCycle) {
        Write-Log "No retryable shape left this cycle." 'ERROR'
        exit 5
    }

    Write-Log ("Capacity/rate-limit - sleeping {0}s before attempt {1}..." -f $RetrySeconds, ($attempt + 1))
    Start-Sleep -Seconds $RetrySeconds
}
