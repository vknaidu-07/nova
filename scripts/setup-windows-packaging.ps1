$ErrorActionPreference='Stop'
$novaRepo=Split-Path $PSScriptRoot -Parent
$novaToolDirectory=Join-Path $novaRepo '.tools/innosetup-7'
if(Test-Path -LiteralPath "$novaToolDirectory/ISCC.exe"){Write-Output "$novaToolDirectory/ISCC.exe";return}
$novaDownload=Join-Path $novaRepo '.tools/innosetup-7.1.1-x64.exe'
Invoke-WebRequest -Uri 'https://github.com/jrsoftware/issrc/releases/download/is-7_1_1/innosetup-7.1.1-x64.exe' -OutFile $novaDownload
$novaSignature=Get-AuthenticodeSignature -LiteralPath $novaDownload
if($novaSignature.Status -ne 'Valid' -or $novaSignature.SignerCertificate.Subject -notmatch 'Pyrsys'){throw 'The installer compiler download did not pass its publisher-signature check.'}
$novaExtraction=Start-Process -FilePath $novaDownload -ArgumentList @('/PORTABLE=1','/CURRENTUSER','/VERYSILENT','/SUPPRESSMSGBOXES','/NORESTART','/SP-',('/DIR="'+$novaToolDirectory+'"')) -WindowStyle Hidden -PassThru -Wait
if($novaExtraction.ExitCode -ne 0 -or !(Test-Path -LiteralPath "$novaToolDirectory/ISCC.exe")){throw 'Portable compiler extraction failed.'}
Write-Output "$novaToolDirectory/ISCC.exe"
