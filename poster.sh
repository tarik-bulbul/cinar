#!/bin/bash
# Sanal kameranın önüne yapay yüz fotoğrafı koyar
D=$ANDROID_HOME/emulator/resources
cp yuzler/kapali.png $D/yuz.png
printf 'poster wall\nsize 1.64 2.0\nposition 0.0 0.0 -1.6\nrotation 0 0 0\ndefault yuz.png\n' > $D/Toren1BD.posters
