# Releases a version of ReMoto. The work is done by scripts/deploy.sh, run here through the bash
# that comes with Git for Windows, so that there is a single implementation. See RELEASING.md.
#
#   .\scripts\deploy.ps1                release the current SNAPSHOT, tag it, deploy, open the next
#   .\scripts\deploy.ps1 -doi           the same, and archive it on Zenodo with a DOI
#   .\scripts\deploy.ps1 -dry-run       run every check and change nothing
#   .\scripts\deploy.ps1 -help          every option
#
# If PowerShell refuses to run scripts:
#   powershell -ExecutionPolicy Bypass -File .\scripts\deploy.ps1 -dry-run

$ErrorActionPreference = 'Stop'

# git --exec-path is ...\Git\mingw64\libexec\git-core; Git's own bash is in ...\Git\bin. That bash,
# and not whatever "bash" is first on the PATH, which on Windows may be the one of WSL.
$exec = (& git --exec-path).Trim()
$gitRoot = (Resolve-Path (Join-Path $exec '..\..\..')).Path
$bash = Join-Path $gitRoot 'bin\bash.exe'
if (-not (Test-Path $bash)) {
    Write-Error "Git Bash not found at $bash. Install Git for Windows, or run scripts/deploy.sh from a bash."
    exit 1
}

& $bash (Join-Path $PSScriptRoot 'deploy.sh') @args
exit $LASTEXITCODE
