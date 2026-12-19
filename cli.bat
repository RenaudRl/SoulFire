@echo off
title SoulFire CLI
cd /d "%~dp0"

:: JDK 25
set JAVA_HOME=C:\Program Files\Java\jdk-25.0.2
set PATH=%JAVA_HOME%\bin;%PATH%

set JAR=client-launcher\build\libs\SoulFireCLI-2.8.4-SNAPSHOT.jar

if not exist "%JAR%" (
    echo [ERREUR] JAR introuvable : %JAR%
    pause
    exit /b 1
)

:: Flags JVM AVANT -jar, arguments du bot APRES
java --enable-native-access=ALL-UNNAMED -Xmx4G -Dsf.flags.v2=true -jar "%JAR%" %*
