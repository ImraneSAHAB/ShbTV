# ShbTV-PC.exe : un seul fichier, sans installation.
# Le lanceur « portable » d'electron-builder décompresse l'appli à chaque ouverture et l'efface à la fermeture.
# Celui-ci la garde sur le PC : seul le premier lancement de chaque version prend du temps.
# Les ${...} viennent d'electron-builder, comme pour son propre installeur.

!include "common.nsh"
!include "FileFunc.nsh"

CRCCheck off
SilentInstall silent
RequestExecutionLevel user
ManifestDPIAware true
Icon "${MUI_ICON}"

!define VERSIONS "$LOCALAPPDATA\ShbTV\appli"
!define APPLI "${APP_EXECUTABLE_FILENAME}"

Function .onInit
  !insertmacro check64BitAndSetRegView
FunctionEnd

Function preparer
  InitPluginsDir
  Banner::show /set 1030 "Préparation de ShbTV ${VERSION}" "ShbTV"

  SetCompress off
  File /oname=$PLUGINSDIR\appli.7z "${APP_64}"
  SetCompress auto

  RMDir /r "$INSTDIR"
  RMDir /r "$INSTDIR.partiel"
  SetOutPath "$INSTDIR.partiel"
  Nsis7z::Extract "$PLUGINSDIR\appli.7z"
  SetOutPath "${VERSIONS}"
  Delete "$PLUGINSDIR\appli.7z"

  # Disque plein ou fichier retiré par l'antivirus : la taille ne tombe pas juste. Mesures en Ko, arrondies.
  ${GetSize} "$INSTDIR.partiel" "/S=0K" $0 $1 $2
  IntOp $0 $0 + 1
  ${If} $0 >= ${APP_64_UNPACKED_SIZE}
    # L'antivirus peut encore lire les fichiers et bloquer le renommage quelques instants.
    ${For} $1 1 40
      ClearErrors
      Rename "$INSTDIR.partiel" "$INSTDIR"
      ${IfNot} ${Errors}
        ${ExitFor}
      ${EndIf}
      Sleep 250
    ${Next}
  ${EndIf}
  Banner::destroy
FunctionEnd

# Efface les autres versions. Windows refuse d'ouvrir en écriture l'exe d'une appli qui tourne :
# cette version-là reste entière et partira au prochain lancement.
Function nettoyer
  RMDir /r "${VERSIONS}\vieux"
  FindFirst $0 $1 "${VERSIONS}\*"
  ${DoWhile} $1 != ""
    ${If} $1 != "."
    ${AndIf} $1 != ".."
    ${AndIf} "${VERSIONS}\$1" != $INSTDIR
      ClearErrors
      FileOpen $2 "${VERSIONS}\$1\${APPLI}" a
      ${IfNot} ${Errors}
        FileClose $2
        # Renommé d'abord : un effacement interrompu ne laisse pas une version à moitié vide sous son nom.
        Rename "${VERSIONS}\$1" "${VERSIONS}\vieux"
        RMDir /r "${VERSIONS}\vieux"
      ${EndIf}
    ${EndIf}
    FindNext $0 $1
  ${Loop}
  FindClose $0
FunctionEnd

Section
  # Un double-clic répété ouvre plusieurs lanceurs : chacun attend que le précédent ait fini.
  System::Call 'kernel32::CreateMutex(p 0, i 0, t "ShbTV-lanceur") p .r9'
  System::Call 'kernel32::WaitForSingleObject(p r9, i 120000)'

  StrCpy $0 "${APP_64_HASH}" 12
  StrCpy $INSTDIR "${VERSIONS}\${VERSION}-$0"
  ${IfNot} ${FileExists} "$INSTDIR\${APPLI}"
  ${OrIfNot} ${FileExists} "$INSTDIR\resources\app.asar"
    Call preparer
  ${EndIf}
  ${IfNot} ${FileExists} "$INSTDIR\${APPLI}"
    MessageBox MB_OK|MB_ICONEXCLAMATION "ShbTV n'a pas pu se préparer. Vérifie qu'il reste 500 Mo libres sur le disque, puis relance-le."
    SetErrorLevel 1
    Quit
  ${EndIf}

  # L'appli s'en sert pour se remplacer lors d'une mise à jour, voir main.js.
  System::Call 'kernel32::SetEnvironmentVariable(t "PORTABLE_EXECUTABLE_FILE", t "$EXEPATH")'
  ${StdUtils.GetAllParameters} $R0 0
  SetOutPath "$INSTDIR"
  Exec '"$INSTDIR\${APPLI}" $R0'

  SetOutPath "${VERSIONS}"
  Call nettoyer
SectionEnd
