@echo off
chcp 65001 >nul

set /p commit=Commit message: 
set /p https=Repository URL: 

git init
git add .
git commit -m "%commit%"
git branch -M main

git remote remove origin 2>nul
git remote add origin "%https%"

git push -u origin main

pause