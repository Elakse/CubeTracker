@echo off
title CubeTracker sync
where node >nul 2>nul
if errorlevel 1 (
  echo CubeTracker needs Node.js 22 or newer. Install it from https://nodejs.org and run this file again.
  pause
  exit /b 1
)
node "%~dp0tools\bridge.mjs"
pause
