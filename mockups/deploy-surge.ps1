# Deploy ReFind mockup ke Surge.sh
# Pemakaian:
#   .\deploy-surge.ps1 refind-pemmob.surge.sh
# Login sekali di terminal (interaktif):
#   npx --yes surge login
param(
    [string]$Domain = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$build = Join-Path $root ".surge-build"

New-Item -ItemType Directory -Force -Path $build | Out-Null
Copy-Item (Join-Path $root "refind-mockup.html") (Join-Path $build "index.html") -Force

Push-Location $root
try {
    if ($Domain -eq "") {
        npx --yes surge $build
    } else {
        npx --yes surge $build $Domain
    }
} finally {
    Pop-Location
}
