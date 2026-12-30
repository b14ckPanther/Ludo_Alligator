@echo off
rem Builds dist\Ludo_Alligator.jar on Windows. Needs JDK 17+ on the PATH or JAVA_HOME set.
setlocal
cd /d "%~dp0"

set BIN=
if defined JAVA_HOME set "BIN=%JAVA_HOME%\bin\"

rem Oracle's installer puts java and javac on the PATH but not jar: then ask java where its JDK is
if not defined BIN (
  where jar >nul 2>nul || for /f "tokens=1,* delims==" %%a in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.home ="') do for /f "tokens=*" %%h in ("%%b") do set "BIN=%%h\bin\"
)

if exist build rmdir /s /q build
mkdir build\classes
if not exist dist mkdir dist

rem JavaFX (intro video only) for Windows, Linux and Apple Silicon Macs, all in the one jar
echo Adding JavaFX...
set CP=
for %%j in (lib\javafx\*.jar) do call set "CP=%%CP%%%%j;"
pushd build\classes
for %%j in (..\..\lib\javafx\*.jar) do "%BIN%jar" xf "%%j" || (popd & exit /b 1)
popd
if exist build\classes\module-info.class del /q build\classes\module-info.class
if exist build\classes\javafx-swt.jar del /q build\classes\javafx-swt.jar
if exist build\classes\META-INF\MANIFEST.MF del /q build\classes\META-INF\MANIFEST.MF

rem SQLite driver for the question database, with its native part for Linux, macOS and Windows
rem (64-bit Intel and ARM); the other systems it supports are left out to keep the jar small
echo Adding SQLite...
pushd build\classes
for %%j in (..\..\lib\sqlite\*.jar) do "%BIN%jar" xf "%%j" || (popd & exit /b 1)
popd
set "N=build\classes\org\sqlite\native"
for %%d in (FreeBSD Linux-Musl Linux-Android Linux\arm Linux\armv6 Linux\armv7 Linux\ppc64 Linux\riscv64 Linux\x86 Windows\armv7 Windows\x86) do if exist "%N%\%%d" rmdir /s /q "%N%\%%d"
if exist build\classes\META-INF\MANIFEST.MF del /q build\classes\META-INF\MANIFEST.MF

echo Compiling...
dir /s /b src\main\java\*.java > build\sources.txt
"%BIN%javac" --release 17 -encoding UTF-8 -cp "%CP%" -d build\classes @build\sources.txt || exit /b 1
if exist src\main\resources xcopy /e /i /y /q src\main\resources build\classes >nul

echo Packaging dist\Ludo_Alligator.jar...
"%BIN%jar" --create --file dist\Ludo_Alligator.jar --manifest src\main\jar\manifest.txt -C build\classes . || exit /b 1

echo Done. Start the game with run.bat or: java -jar dist\Ludo_Alligator.jar
