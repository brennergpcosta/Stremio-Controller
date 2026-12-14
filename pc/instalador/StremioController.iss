; Instalador do Stremio Controller (Inno Setup 6). Montado no GitHub Actions a cada versão
; (.github/workflows/release.yml), que passa /DAppVersion=X.Y.Z e /DFileVersion=X.Y.Z
; (só números). O .exe do programa vem de dist\ na raiz do repositório (ou /DExeDir=<pasta>).
;
; - Instala só para o usuário, sem pedir administrador, em %LOCALAPPDATA%\Programs\Stremio Controller.
;   A pasta é do usuário, então a atualização automática do programa continua trocando o .exe sozinha.
; - Atalho no menu Iniciar, "Iniciar com o Windows" (marcado) e desinstalador em "Aplicativos instalados".
; - Fecha o programa aberto antes de instalar e abre de novo no fim.
; - Se o programa já rodava de outra pasta (versões sem instalador), o "Iniciar com o Windows" passa a
;   apontar para a pasta nova e o .exe velho é apagado. Configurações e pareamento ficam em
;   %APPDATA%\Stremio-Controller e não mudam.

#ifndef AppVersion
  #define AppVersion "0.0.0"
#endif
#ifndef FileVersion
  #define FileVersion "0.0.0"
#endif
#ifndef ExeDir
  #define ExeDir "..\..\dist"
#endif

#define AppName "Stremio Controller"
#define ExeName "StremioController.exe"
#define RunKey "Software\Microsoft\Windows\CurrentVersion\Run"
#define RunName "StremioController"
#define PortKey "Software\Policies\Microsoft\Edge\WebView2\AdditionalBrowserArguments"

[Setup]
; O AppId nunca muda: é por ele que o Windows reconhece a instalação (o programa usa o mesmo, em system.go)
AppId={{7ECCEC3A-CB2F-4C6F-AD48-9CC04FADEA26}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=Stremio Controller
AppPublisherURL=https://github.com/brennergpcosta/Stremio-Controller
AppSupportURL=https://github.com/brennergpcosta/Stremio-Controller/issues
AppUpdatesURL=https://github.com/brennergpcosta/Stremio-Controller/releases/latest
VersionInfoVersion={#FileVersion}
VersionInfoProductName={#AppName}
VersionInfoDescription=Instalador do {#AppName}
PrivilegesRequired=lowest
DefaultDirName={userpf}\{#AppName}
DisableDirPage=yes
DisableProgramGroupPage=yes
DisableReadyPage=yes
UsePreviousTasks=yes
SetupIconFile=..\assets\icon.ico
UninstallDisplayIcon={app}\{#ExeName}
UninstallDisplayName={#AppName}
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
OutputDir={#ExeDir}
OutputBaseFilename=StremioController-Setup
; O programa é fechado à força pelo [Code]; o Gerenciador de Reinicialização não precisa perguntar
CloseApplications=no
RestartApplications=no

[Languages]
Name: "ptbr"; MessagesFile: "compiler:Languages\BrazilianPortuguese.isl"

[CustomMessages]
ptbr.TaskAutostart=Iniciar com o Windows
ptbr.TaskDesktop=Criar um atalho na área de trabalho
ptbr.TaskPort=Ligar a porta de controle do Stremio (o Windows pede permissão uma vez)
ptbr.GroupExtras=Atalhos:
ptbr.RunNow=Abrir o Stremio Controller
ptbr.AskDeleteData=Apagar também o pareamento dos celulares e as contas salvas neste PC?%n%nSe for instalar de novo depois, escolha Não para não precisar parear outra vez.

[Tasks]
Name: "autostart"; Description: "{cm:TaskAutostart}"
Name: "port"; Description: "{cm:TaskPort}"; Check: PortOff
Name: "desktopicon"; Description: "{cm:TaskDesktop}"; GroupDescription: "{cm:GroupExtras}"; Flags: unchecked

[Files]
Source: "{#ExeDir}\{#ExeName}"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\porta-ligar.reg"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\porta-desligar.reg"; DestDir: "{app}"; Flags: ignoreversion

[InstallDelete]
; Restos de uma atualização automática interrompida
Type: files; Name: "{app}\{#ExeName}.new"
Type: files; Name: "{app}\{#ExeName}.old"
; Atalhos antigos na pasta Inicializar (o "Iniciar com o Windows" agora é só o do registro)
Type: files; Name: "{userstartup}\StremioController*.lnk"
Type: files; Name: "{userstartup}\Stremio Controller*.lnk"

[Icons]
Name: "{userprograms}\{#AppName}"; Filename: "{app}\{#ExeName}"
Name: "{userdesktop}\{#AppName}"; Filename: "{app}\{#ExeName}"; Tasks: desktopicon

[Registry]
Root: HKCU; Subkey: "{#RunKey}"; ValueType: string; ValueName: "{#RunName}"; ValueData: """{app}\{#ExeName}"""; Tasks: autostart

[Run]
Filename: "{app}\{#ExeName}"; Description: "{cm:RunNow}"; Flags: nowait postinstall

[UninstallDelete]
Type: filesandordirs; Name: "{app}"

[Code]
var
  OldExe: String; { .exe que o "Iniciar com o Windows" abria antes desta instalação }

procedure CloseProgram();
var
  Code: Integer;
begin
  { Fecha o Stremio Controller aberto, de qualquer pasta. O celular reconecta sozinho quando ele volta. }
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM {#ExeName}', '', SW_HIDE, ewWaitUntilTerminated, Code);
  Sleep(700);
end;

function Unquote(S: String): String;
begin
  Result := Trim(S);
  if (Length(Result) >= 2) and (Result[1] = '"') then begin
    Delete(Result, 1, 1);
    if Pos('"', Result) > 0 then
      Result := Copy(Result, 1, Pos('"', Result) - 1);
  end;
end;

function PortOff(): Boolean;
var
  V: String;
begin
  Result := not (RegQueryStringValue(HKCU, '{#PortKey}', 'stremio-shell-ng.exe', V) and (Pos('--remote-debugging-port', V) > 0));
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  V: String;
begin
  OldExe := '';
  if RegQueryStringValue(HKCU, '{#RunKey}', '{#RunName}', V) then
    OldExe := Unquote(V);
  CloseProgram();
  Result := '';
end;

procedure TurnPortOn();
var
  Code: Integer;
begin
  { HKCU\Software\Policies só aceita escrita com permissão de administrador: o Windows pergunta uma vez }
  if not ShellExec('runas', ExpandConstant('{sys}\reg.exe'), 'import "' + ExpandConstant('{app}\porta-ligar.reg') + '"', '', SW_HIDE, ewWaitUntilTerminated, Code) then
    Log('porta de controle: não ligada (' + IntToStr(Code) + ')');
end;

procedure RemoveOldExe();
var
  Dir: String;
begin
  { Só apaga um StremioController.exe de outra pasta, que era o que o "Iniciar com o Windows" abria }
  if (OldExe = '') or (CompareText(ExtractFileName(OldExe), '{#ExeName}') <> 0) then
    exit;
  if CompareText(OldExe, ExpandConstant('{app}\{#ExeName}')) = 0 then
    exit;
  if not FileExists(OldExe) then
    exit;
  Dir := ExtractFileDir(OldExe);
  DeleteFile(OldExe);
  DeleteFile(OldExe + '.old');
  DeleteFile(OldExe + '.new');
  RemoveDir(Dir); { só sai se ficou vazia }
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssPostInstall then begin
    if not WizardIsTaskSelected('autostart') then
      RegDeleteValue(HKCU, '{#RunKey}', '{#RunName}');
    if WizardIsTaskSelected('port') then
      TurnPortOn();
    RemoveOldExe();
  end;
end;

function InitializeUninstall(): Boolean;
begin
  CloseProgram();
  Result := True;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  V: String;
begin
  if CurUninstallStep = usPostUninstall then begin
    { O menu do programa também liga o "Iniciar com o Windows": tira se apontar para esta pasta }
    if RegQueryStringValue(HKCU, '{#RunKey}', '{#RunName}', V) and (Pos(Lowercase(ExpandConstant('{app}')), Lowercase(V)) > 0) then
      RegDeleteValue(HKCU, '{#RunKey}', '{#RunName}');
    if (not UninstallSilent) and (MsgBox(CustomMessage('AskDeleteData'), mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES) then
      DelTree(ExpandConstant('{userappdata}\Stremio-Controller'), True, True, True);
  end;
end;
