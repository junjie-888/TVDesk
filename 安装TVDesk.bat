@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion

set TV=192.168.11.147
set ADB=%~dp0.tools\platform-tools\adb.exe
set FULL=%~dp0TVDesk-v2.5.apk
set TCLVER=%~dp0TVDesk-v2.5-tcl.apk
set LOG=%TEMP%\tvdesk_install.log

if not exist "%ADB%" (
    echo   找不到 adb: %ADB%
    pause
    exit /b 1
)

set DEV=%ADB% -s %TV%:5555

echo.
echo   电视: %TV%
echo.

"%ADB%" connect %TV%:5555
"%ADB%" -s %TV%:5555 shell setprop persist.tcl.debug.installapk 1 >nul 2>&1

echo.
echo   [1/4] 安装 v2.5
"%ADB%" -s %TV%:5555 install -r "%FULL%" > "%LOG%" 2>&1
findstr /C:"Success" "%LOG%" >nul
if not errorlevel 1 (
    echo       已安装：通用版（含主屏幕入口）
    goto :a11y
)

echo       通用版被固件拒绝（这台电视禁止第三方注册成系统桌面）
echo       改用 TCL 专用版：功能相同，靠「桌面键守护」把桌面拉回来
echo.
"%ADB%" -s %TV%:5555 install -r "%TCLVER%" > "%LOG%" 2>&1
findstr /C:"Success" "%LOG%" >nul
if errorlevel 1 (
    echo       安装失败：
    type "%LOG%"
    pause
    exit /b 1
)
echo       已安装：TCL 专用版

:a11y
echo.
echo   [2/4] 开启「桌面键守护」（无障碍服务）
echo       当前已启用的无障碍服务：
%DEV% shell settings get secure enabled_accessibility_services
echo.
rem 刚重装过应用，系统不会自动重新绑定服务，先清空再写一遍触发重连
%DEV% shell settings put secure enabled_accessibility_services ""
ping -n 2 127.0.0.1 >nul
%DEV% shell settings put secure enabled_accessibility_services "com.tvdesk.desk/com.tvdesk.desk.HomeGuardService"
%DEV% shell settings put secure accessibility_enabled 1
ping -n 3 127.0.0.1 >nul

%DEV% shell settings get secure enabled_accessibility_services | findstr /C:"com.tvdesk.desk" >nul
if errorlevel 1 (
    echo       !! 授权失败，按遥控器「桌面」键仍会回到电视自带桌面
) else (
    echo       OK，按遥控器「桌面」键会回到电视桌面
)

echo.
echo   [3/4] 推送测试音乐
%DEV% shell mkdir -p /sdcard/Music >nul 2>&1
if exist "%~dp0tvconfig\test_music.wav" (
    %DEV% push "%~dp0tvconfig\test_music.wav" /sdcard/Music/test_music.wav >nul
    echo       已推送 /sdcard/Music/test_music.wav
) else (
    echo       跳过（没找到 test_music.wav）
)

echo.
echo   [4/4] 启动电视桌面
%DEV% shell am start -n com.tvdesk.desk/.HomeActivity >nul

echo.
echo   完成。
echo   · 想临时回到电视自带桌面：设置里把「桌面键守护」关掉
echo   · 开机自动进入本桌面：靠电视的酒店模式（persist.hotel.userapp）
pause
