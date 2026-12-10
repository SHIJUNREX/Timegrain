@echo off
rem ============================================================
rem  TimeGrain · 编译脚本
rem  用法: build.bat assembleDebug      （产出调试包）
rem        build.bat clean assembleDebug
rem ============================================================
setlocal
set "JAVA_HOME=D:\AndroidDev\jdk"
set "ANDROID_SDK_ROOT=D:\AndroidDev\sdk"
set "ANDROID_HOME=D:\AndroidDev\sdk"
set "GRADLE_USER_HOME=D:\AndroidDev\cache"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0.."
call "D:\AndroidDev\gradle\gradle-8.9\bin\gradle.bat" --no-daemon %*
