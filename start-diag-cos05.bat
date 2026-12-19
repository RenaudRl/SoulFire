@echo off
setlocal
title SoulFire Dedicated Server
cd /d "%~dp0"

:: JDK 25
set "JAVA_HOME=C:\Program Files\Java\jdk-25.0.2"
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

:: JAR path: 2.11.0, the 2.9.2 snapshot is refused by 26.3 servers
set "JAR=dedicated-launcher\build\libs\SoulFireDedicated-2.11.0.jar"

if not exist "%JAVA_EXE%" (
    echo [ERREUR] Java 25 introuvable : %JAVA_EXE%
    pause
    exit /b 1
)

if not exist "%JAR%" (
    echo [ERREUR] JAR introuvable : %JAR%
    echo Lance un build d'abord : gradlew.bat build --no-daemon
    pause
    exit /b 1
)

echo.
echo ============================================
echo   SoulFire Dedicated Server
echo   API : http://127.0.0.1:38765
echo ============================================
echo.

:: API locale : aucun navigateur n'est lanc? automatiquement.

:: Lancer le serveur
"%JAVA_EXE%" --enable-native-access=ALL-UNNAMED -Xmx4G -XX:ErrorFile=D:\HermesVault\Dev\Projects\BORNTOCRAFT-Typewriter\kit-grand-banc-2026-11-29\bots\sortie\nb-cos-05-detail-20261206\hs_err_soulfire.log -Dsf.flags.v2=true -jar "%JAR%"

set "EXIT_CODE=%ERRORLEVEL%"
echo SoulFire arrete (code %EXIT_CODE%).
pause
endlocal & exit /b %EXIT_CODE%

