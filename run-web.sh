#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"

if ! command -v javac >/dev/null 2>&1; then
  echo "Java JDK introuvable. Installez un JDK 17 ou plus récent, puis réessayez." >&2
  exit 1
fi

mkdir -p out
javac -encoding UTF-8 -sourcepath src/main/java -d out \
  src/main/java/bankapp/BankWebApp.java \
  src/main/java/bankapp/BankApp.java
cp -R src/main/resources/. out/

echo "BankApp Web : http://localhost:${PORT:-8080}"
echo "Admin : admin / admin"
echo "Employé : employe / employe"
echo "Ctrl+C pour arrêter."
exec java -cp out bankapp.BankWebApp
