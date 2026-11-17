@echo off
title MongoDB Replica Set (ESIBuy)
echo ====================================================
echo  Iniciando MongoDB Replica Set para ESIBuy
echo  Puerto: 27017 - Replica Set: rs0
echo  Datos: %USERPROFILE%\mongodb-data
echo ====================================================
"C:\Program Files\MongoDB\Server\9.0\bin\mongod.exe" --dbpath "%USERPROFILE%\mongodb-data" --replSet rs0 --port 27017
pause