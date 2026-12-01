# Dot-source from packaging. Uses a certificate already owned by the current user.
# Never imports a certificate, exports a key or changes Windows certificate trust.
function Get-NovaSigningConfiguration {
    param([Parameter(Mandatory)][string]$Thumbprint,[string]$SignToolPath)
    if($Thumbprint -notmatch '^[A-Fa-f0-9]{40}$'){throw 'Provide the 40-hex thumbprint of your code-signing certificate in CurrentUser\My'}
    $novaCertificate=Get-Item -LiteralPath "Cert:\CurrentUser\My\$Thumbprint" -ErrorAction Stop
    if(!$novaCertificate.HasPrivateKey -or $novaCertificate.NotAfter -le (Get-Date) -or $novaCertificate.NotBefore -gt (Get-Date)){throw 'Signing certificate is expired, not yet valid, or has no private key'}
    if(!($novaCertificate.Extensions | Where-Object {$_ -is [System.Security.Cryptography.X509Certificates.X509EnhancedKeyUsageExtension]} | ForEach-Object {$_.EnhancedKeyUsages} | Where-Object {$_.Value -eq '1.3.6.1.5.5.7.3.3'})){throw 'Certificate is not valid for code signing'}
    $novaChain=[System.Security.Cryptography.X509Certificates.X509Chain]::new()
    try {
        $novaChain.ChainPolicy.RevocationMode=[System.Security.Cryptography.X509Certificates.X509RevocationMode]::Online
        if(!$novaChain.Build($novaCertificate)){throw 'Signing certificate does not have a valid, trusted certificate chain'}
    } finally {$novaChain.Dispose()}
    if(!$SignToolPath){
        $novaSdkRoot=Join-Path ${env:ProgramFiles(x86)} 'Windows Kits/10/bin'
        if(Test-Path -LiteralPath $novaSdkRoot){
            $SignToolPath=Get-ChildItem -LiteralPath $novaSdkRoot -Directory | Where-Object {$_.Name -match '^10\.0\.\d+\.\d+$'} | Sort-Object {[version]$_.Name} -Descending | ForEach-Object {Join-Path $_.FullName 'x64/signtool.exe'} | Where-Object {Test-Path -LiteralPath $_} | Select-Object -First 1
        }
    }
    if(!$SignToolPath -or !(Test-Path -LiteralPath $SignToolPath -PathType Leaf)){throw 'Microsoft SignTool is required. Install the Windows SDK signing tools or pass -SignToolPath.'}
    $novaResolved=(Resolve-Path -LiteralPath $SignToolPath).Path
    $novaToolSignature=Get-AuthenticodeSignature -LiteralPath $novaResolved
    if($novaToolSignature.Status -ne 'Valid' -or $novaToolSignature.SignerCertificate.Subject -notmatch 'O=Microsoft Corporation'){throw 'SignTool must have a valid Microsoft Authenticode signature'}
    [pscustomobject]@{Tool=$novaResolved;Thumbprint=$novaCertificate.Thumbprint;Timestamp='https://timestamp.digicert.com'}
}

function Assert-NovaWindowsSignature {
    param([Parameter(Mandatory)][string]$Path,[Parameter(Mandatory)]$Configuration)
    $novaSignature=Get-AuthenticodeSignature -LiteralPath $Path
    if($novaSignature.Status -ne 'Valid' -or $novaSignature.SignerCertificate.Thumbprint -ne $Configuration.Thumbprint -or !$novaSignature.TimeStamperCertificate){throw "Windows signature or timestamp verification failed: $Path"}
    & $Configuration.Tool verify /pa /all /tw $Path | Out-Host
    if($LASTEXITCODE -ne 0){throw "SignTool verification failed: $Path"}
}

function Set-NovaWindowsSignature {
    param([Parameter(Mandatory)][string]$Path,[Parameter(Mandatory)]$Configuration)
    & $Configuration.Tool sign /sha1 $Configuration.Thumbprint /s My /fd SHA256 /tr $Configuration.Timestamp /td SHA256 $Path | Out-Host
    if($LASTEXITCODE -ne 0){throw "Windows signing failed: $Path"}
    Assert-NovaWindowsSignature -Path $Path -Configuration $Configuration
}
