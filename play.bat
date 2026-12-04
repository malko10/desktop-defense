@echo off
setlocal
cd /d "%~dp0"
set "GAME_JAR=lib\DesktopDefense.jar"
if not exist "%GAME_JAR%" set "GAME_JAR=build\libs\DesktopDefense.jar"
if not exist "%GAME_JAR%" (
    echo Build the game first with gradlew.bat build.
    pause
    exit /b 1
)
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" (
    set "GAME_JAVA=%JAVA_HOME%\bin\java.exe"
    goto play
)
for %%J in (java.exe) do if not "%%~$PATH:J"=="" (
    set "GAME_JAVA=%%~$PATH:J"
    goto play
)
for /d %%J in ("%USERPROFILE%\.jdks\*") do if exist "%%J\bin\java.exe" (
    set "GAME_JAVA=%%J\bin\java.exe"
    goto play
)
echo Java 21 or later is required. Set JAVA_HOME to your JDK folder.
pause
exit /b 1
:play
for %%J in ("%GAME_JAVA%") do set "GAME_JAVAW=%%~dpJjavaw.exe"
if exist "%GAME_JAVAW%" (
    start "" "%GAME_JAVAW%" -jar "%GAME_JAR%" %*
    exit /b
)
"%GAME_JAVA%" -jar "%GAME_JAR%" %*
if errorlevel 1 (
    echo Desktop Defense requires Java 21 or later and a graphical desktop.
    pause
    exit /b 1
)
