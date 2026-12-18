@echo off
rem Double-clic : ouvre la fenetre MyCar CI (controles qualite du projet).
start "" powershell.exe -NoProfile -ExecutionPolicy Bypass -STA -WindowStyle Hidden -File "%~dp0tools\MyCarCI.ps1"
