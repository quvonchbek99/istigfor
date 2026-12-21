#!/bin/sh
# bulut.js ni yig‘ish: Firebase kutubxonasini yuklab olib, manba.js bilan bitta faylga jamlaydi.
# Ishlatish: sh bulut/qurish.sh   (Node.js kerak)
set -e
cd "$(dirname "$0")"
npm install --no-audit --no-fund
npm run qurish
echo "Tayyor: bulut.js ($(wc -c < ../bulut.js) bayt)"
