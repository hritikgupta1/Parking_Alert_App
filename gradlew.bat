@echo off
setlocal
set GRADLE_VERSION=8.9
set GRADLE_HOME_DIR=%USERPROFILE%\.gradle\parking-alert-gradle-%GRADLE_VERSION%
set GRADLE_EXE=%GRADLE_HOME_DIR%\gradle-%GRADLE_VERSION%\bin\gradle.bat
if not exist "%GRADLE_EXE%" (
  echo Downloading Gradle %GRADLE_VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$u='https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip'; $z=Join-Path $env:TEMP 'parking-alert-gradle.zip'; Invoke-WebRequest -Uri $u -OutFile $z; New-Item -ItemType Directory -Force -Path '%GRADLE_HOME_DIR%' ^| Out-Null; Expand-Archive -Path $z -DestinationPath '%GRADLE_HOME_DIR%' -Force; Remove-Item $z -Force"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_EXE%" %*
endlocal
