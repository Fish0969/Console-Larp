@echo off
rem Starts the program with a double click. It needs Java 17 or newer, Android Studio brings one.
cd /d "%~dp0"
set "JAVA=%ProgramFiles%\Android\Android Studio\jbr\bin\javaw.exe"
if not exist "%JAVA%" set "JAVA=%JAVA_HOME%\bin\javaw.exe"
if not exist "%JAVA%" set "JAVA=javaw"
start "" "%JAVA%" ConsoleLarp.java
