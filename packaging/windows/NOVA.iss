#ifndef NovaVersion
  #define NovaVersion "0.3.0-beta.6"
#endif
#ifndef PublishDirectory
  #error PublishDirectory is required
#endif
#ifndef OutputDirectory
  #error OutputDirectory is required
#endif

[Setup]
AppId={{5FE95E68-099D-4644-A684-A075ECFCBF13}
AppName=NOVA Windows Companion
AppVersion={#NovaVersion}
AppVerName=NOVA Windows Companion {#NovaVersion}
AppPublisher=NOVA
DefaultDirName={localappdata}\Programs\NOVA
DefaultGroupName=NOVA
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible and not arm64
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.22000
OutputDir={#OutputDirectory}
OutputBaseFilename=NOVA-Windows-{#NovaVersion}-x64-Setup
SetupIconFile=..\..\assets\nova-controller.ico
UninstallDisplayIcon={app}\Nova.Desktop.exe
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
CloseApplicationsFilter=Nova.Desktop.exe
RestartApplications=no
SetupLogging=yes
DisableWelcomePage=no
InfoBeforeFile=WINDOWS_README.txt
#ifdef NovaSign
SignTool=NovaPublisher
SignedUninstaller=yes
SignToolRetryCount=2
SignToolMinimumTimeBetween=1000
#endif

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Shortcuts:"; Flags: unchecked

[Files]
Source: "{#PublishDirectory}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\NOVA"; Filename: "{app}\Nova.Desktop.exe"; WorkingDir: "{app}"
Name: "{autodesktop}\NOVA"; Filename: "{app}\Nova.Desktop.exe"; WorkingDir: "{app}"; Tasks: desktopicon

[Run]
Filename: "{app}\Nova.Desktop.exe"; Description: "Open NOVA"; Flags: nowait postinstall skipifsilent
