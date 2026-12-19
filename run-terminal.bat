@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 goto :no_jdk
if not exist out mkdir out
javac -encoding UTF-8 -sourcepath src\main\java -d out src\main\java\bankapp\BankWebApp.java src\main\java\bankapp\BankApp.java
if errorlevel 1 goto :compile_failed
xcopy /E /I /Y src\main\resources out >nul
java -cp out bankapp.BankApp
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
