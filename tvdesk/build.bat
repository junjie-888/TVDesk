@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

set SDK=C:\dev\tools\sdk
set BT=%SDK%\build-tools\30.0.3
set PLATFORM=%SDK%\platforms\android-30\android.jar
set JAVA_HOME=C:\dev\tools\jdk-17.0.20.1+1
set JAVA=%JAVA_HOME%\bin\java.exe
set JAR=%JAVA_HOME%\bin\jar.exe
set PYTHON=C:\Users\Administrator\.workbuddy-ai\binaries\python\versions\3.13.12\python.exe
set PATH=%JAVA_HOME%\bin;%PATH%

set OUT=build
set APKNAME=TVDesk-v2.9.apk

if exist %OUT% rmdir /s /q %OUT%
mkdir %OUT%\gen
mkdir %OUT%\classes
mkdir %OUT%\dex

echo [1/7] aapt2 compile
call "%BT%\aapt2.exe" compile --dir res -o %OUT%\res.zip
if errorlevel 1 goto :err

echo [2/7] aapt2 link
call "%BT%\aapt2.exe" link -o %OUT%\base.apk -I "%PLATFORM%" --manifest AndroidManifest.xml -R %OUT%\res.zip --java %OUT%\gen --min-sdk-version 19 --target-sdk-version 19 --version-code 20 --version-name 2.9 --auto-add-overlay
if errorlevel 1 goto :err

echo [3/7] javac
"%JAVA_HOME%\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "%PLATFORM%" -cp "libs\jcifs-tvdesk.jar;libs\bcprov-jdk15on-1.60.jar;libs\zxing-core-3.3.3.jar" -d %OUT%\classes src\com\tvdesk\desk\*.java %OUT%\gen\com\tvdesk\desk\R.java
if errorlevel 1 goto :err

echo [4/7] d8 dex
pushd %OUT%\classes
"%JAR%" cf ..\classes.jar .
popd
"%JAVA%" -cp "%BT%\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 19 --lib "%PLATFORM%" --output %OUT%\dex %OUT%\classes.jar libs\jcifs-tvdesk.jar libs\bcprov-jdk15on-1.60.jar libs\zxing-core-3.3.3.jar
if errorlevel 1 goto :err

echo [5/7] pack dex
copy /y %OUT%\base.apk %OUT%\unsigned.apk >nul
"%PYTHON%" -c "import zipfile;z=zipfile.ZipFile(r'%OUT%\unsigned.apk','a',zipfile.ZIP_DEFLATED);z.write(r'%OUT%\dex\classes.dex','classes.dex');z.close()"
if errorlevel 1 goto :err

echo [6/7] zipalign
call "%BT%\zipalign.exe" -f -p 4 %OUT%\unsigned.apk %OUT%\aligned.apk
if errorlevel 1 goto :err

echo [7/7] sign
if "%TVDESK_KEYPASS%"=="" (
  echo 请先设置环境变量 TVDESK_KEYPASS 后重新运行
  goto :err
)
if not exist keystore.jks (
  "%JAVA_HOME%\bin\keytool.exe" -genkeypair -keystore keystore.jks -alias tvdesk -keyalg RSA -keysize 2048 -validity 10950 -storepass "%TVDESK_KEYPASS%" -keypass "%TVDESK_KEYPASS%" -dname "CN=TV Desk,OU=Dev,O=TVDesk,L=Beijing,S=Beijing,C=CN"
  if errorlevel 1 goto :err
)
"%JAVA%" -jar "%BT%\lib\apksigner.jar" sign --ks keystore.jks --ks-key-alias tvdesk --ks-pass pass:"%TVDESK_KEYPASS%" --key-pass pass:"%TVDESK_KEYPASS%" --min-sdk-version 19 --v1-signing-enabled true --out "..\%APKNAME%" %OUT%\aligned.apk
if errorlevel 1 goto :err

echo.
echo ==== verify ====
"%JAVA%" -jar "%BT%\lib\apksigner.jar" verify --min-sdk-version 19 --print-certs "..\%APKNAME%"
call "%BT%\aapt.exe" dump badging "..\%APKNAME%" | findstr /b "package sdkVersion targetSdkVersion application-label launchable"
echo.
echo BUILD OK: %~dp0..\%APKNAME%
goto :eof

:err
echo.
echo BUILD FAILED
exit /b 1
