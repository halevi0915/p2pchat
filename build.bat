@echo off
rem Build helper for Windows - Usage: build.bat [libs^|compile^|test^|console^|gui^|clean] [args]
rem   Needs a JDK 21 or newer on the PATH (e.g. winget install Microsoft.OpenJDK.21).
rem   First time: build.bat libs   (downloads the two jar files into lib\)
rem   Optional: set JAVA_OPTS=... before build.bat gui   (extra JVM options)
setlocal EnableExtensions
cd /d "%~dp0"

set "GSON=lib\gson-2.11.0.jar"
set "JUNIT=lib\junit-platform-console-standalone-1.11.4.jar"
if not defined JAVA_OPTS set "JAVA_OPTS="

set "CMD=%~1"
if "%CMD%"=="" set "CMD=compile"
set "REST="
shift
:rest
if "%~1"=="" goto dispatch
set "REST=%REST% %1"
shift
goto rest

:dispatch
if /i "%CMD%"=="libs"    goto libs
if /i "%CMD%"=="compile" goto compile
if /i "%CMD%"=="test"    goto test
if /i "%CMD%"=="console" goto console
if /i "%CMD%"=="gui"     goto gui
if /i "%CMD%"=="clean"   goto clean
echo usage: build.bat [libs^|compile^|test^|console^|gui^|clean] [args] 1>&2
exit /b 1

:libs
if not exist lib mkdir lib
curl -fL -o "%GSON%" https://repo1.maven.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar
if errorlevel 1 exit /b 1
curl -fL -o "%JUNIT%" https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar
exit /b %errorlevel%

:compile
call :prepare
if errorlevel 1 exit /b 1
if exist out rmdir /s /q out
call :build
if errorlevel 1 exit /b 1
echo compiled OK
exit /b 0

:test
call :prepare
if errorlevel 1 exit /b 1
if exist out rmdir /s /q out
call :build
if errorlevel 1 exit /b 1
echo compiled OK
java -jar "%JUNIT%" execute --class-path "out;%GSON%" --scan-class-path out --disable-banner --disable-ansi-colors
exit /b %errorlevel%

:console
call :prepare
if errorlevel 1 exit /b 1
if exist out rmdir /s /q out
call :build
if errorlevel 1 exit /b 1
echo compiled OK
java -cp "out;%GSON%" p2pchat.console.ConsoleMain %REST%
exit /b %errorlevel%

rem No rmdir here on purpose: a second instance (build.bat gui bob) must not delete the
rem classes a running first instance still has to load.
:gui
call :prepare
if errorlevel 1 exit /b 1
call :build
if errorlevel 1 exit /b 1
echo compiled OK
java %JAVA_OPTS% -cp "out;%GSON%" p2pchat.gui.GuiMain %REST%
exit /b %errorlevel%

:clean
if exist out rmdir /s /q out
exit /b 0

rem ---- helpers ----------------------------------------------------------

:prepare
where javac >nul 2>nul
if errorlevel 1 (
  echo javac not found. Install a JDK 21 or newer ^(winget install Microsoft.OpenJDK.21^), reopen this window and try again. 1>&2
  exit /b 1
)
if not exist "%GSON%" goto missinglibs
if not exist "%JUNIT%" goto missinglibs
exit /b 0
:missinglibs
echo Libraries missing in lib\. Run: build.bat libs 1>&2
exit /b 1

rem Compiles everything under src and test into out without deleting anything first.
:build
if not exist out mkdir out
if exist "out\sources.txt" del "out\sources.txt"
setlocal EnableDelayedExpansion
for /r "src" %%f in (*.java) do (
  set "p=%%f"
  echo "!p:\=/!">>"out\sources.txt"
)
for /r "test" %%f in (*.java) do (
  set "p=%%f"
  echo "!p:\=/!">>"out\sources.txt"
)
endlocal
javac -encoding UTF-8 -cp "%GSON%;%JUNIT%" -d out @out\sources.txt
exit /b %errorlevel%
