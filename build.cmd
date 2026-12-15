@echo off
setlocal
cd /d "%~dp0"
if exist "%~dp0.tools\jdk17.0.21_1\bin\java.exe" set "JAVA_HOME=%~dp0.tools\jdk17.0.21_1"
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
where java >nul 2>&1 || (echo JDK 17 required & exit /b 1)
if not defined ANDROID_HOME if exist "%LOCALAPPDATA%\Android\Sdk" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not defined ANDROID_HOME if not exist local.properties (echo Set ANDROID_HOME first & exit /b 1)
java scripts\Signing.java || exit /b 1
call "%~dp0gradlew.bat" :app:assembleRelease --console=plain || exit /b 1
if not exist app\build\outputs\apk\release\app-release.apk exit /b 1
echo APK: "%CD%\app\build\outputs\apk\release\app-release.apk"
