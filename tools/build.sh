#!/usr/bin/env bash
# TimeGrain · 编译入口
# 说明：当前 shell 的 cmd //c 参数转发异常，因此统一用 PowerShell 执行批处理
set -u
cd "$(dirname "$0")" || exit 1
powershell -NoProfile -ExecutionPolicy Bypass -Command "& '.\build.bat' $*"
exit $?
