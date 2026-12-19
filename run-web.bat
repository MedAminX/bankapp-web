@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 goto :no_jdk
where java >nul 2>nul
if errorlevel 1 goto :no_jdk

if not exist out mkdir out
javac -encoding UTF-8 -sourcepath src\main\java -d out src\main\java\bankapp\BankWebApp.java src\main\java\bankapp\BankApp.java
if errorlevel 1 goto :compile_failed

xcopy /E /I /Y src\main\resources out >nul
if errorlevel 1 goto :copy_failed

echo.
echo BankApp Web : http://localhost:8080
echo Admin : admin / admin
echo Employe : employe / employe
echo Ctrl+C pour arreter.
echo.
start "" powershell -NoProfile -WindowStyle Hidden -Command "Start-Sleep -Seconds 2; Start-Process 'http://localhost:8080'"
java -cp out bankapp.BankWebApp
echo.
echo Le serveur s'est arrete. Verifiez le message ci-dessus.
pause
exit /b 0

:no_jdk
echo Java JDK introuvable. Installez un JDK 17 ou plus recent, puis reessayez.
pause
exit /b 1

:compile_failed
echo Compilation echouee. Copiez le message d'erreur ci-dessus.
pause
exit /b 1

:copy_failed
echo Impossible de copier les fichiers de l'interface web.
pause
exit /b 1
