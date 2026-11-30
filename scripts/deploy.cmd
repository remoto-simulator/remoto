@echo off
rem Releases a version of ReMoto. The work is done by scripts\deploy.sh, run here through the bash
rem that comes with Git for Windows, so that there is a single implementation. See RELEASING.md.
rem
rem   scripts\deploy.cmd              release the current SNAPSHOT, tag it, deploy, open the next
rem   scripts\deploy.cmd -doi         the same, and archive it on Zenodo with a DOI
rem   scripts\deploy.cmd -dry-run     run every check and change nothing
rem   scripts\deploy.cmd -help        every option
setlocal EnableExtensions

rem git --exec-path is ...\Git\mingw64\libexec\git-core; Git's own bash is in ...\Git\bin. That
rem bash, and not whatever "bash" is first on the PATH, which on Windows may be the one of WSL.
for /f "delims=" %%P in ('git --exec-path') do set "EXEC=%%P"
if not defined EXEC (
  echo deploy: git not found.
  exit /b 1
)
set "EXEC=%EXEC:/=\%"
for %%G in ("%EXEC%\..\..\..") do set "GITROOT=%%~fG"
set "BASH=%GITROOT%\bin\bash.exe"
if not exist "%BASH%" (
  echo deploy: Git Bash not found at %BASH%. Install Git for Windows, or run scripts/deploy.sh from a bash.
  exit /b 1
)

"%BASH%" "%~dp0deploy.sh" %*
exit /b %ERRORLEVEL%
