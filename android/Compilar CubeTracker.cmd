@echo off
title CubeTracker - compilador
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\build-loop.ps1" %*
pause
