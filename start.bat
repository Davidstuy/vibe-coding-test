@echo off
cd /d %~dp0
javac -d out src/PomodoroTimer.java 2>nul
start javaw -cp out PomodoroTimer
