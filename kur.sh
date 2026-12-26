#!/bin/bash
P=com.tarikbulbul.cinar; S=sonuc/kur.txt
adb shell getprop ro.product.cpu.abilist >> $S
adb install cinar-2.0.apk >> $S 2>&1; adb install -r cinar-2.0.apk >> $S 2>&1
adb shell pm grant $P android.permission.CAMERA; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -c; adb shell am start -W -n $P/.AnaEkran -a $P.BASLA >> $S 2>&1; sleep 40
adb exec-out screencap -p > sonuc/ekran.png
adb shell dumpsys activity services $P | grep -E "ServiceRecord|isForeground" >> $S
adb logcat -d -v time | grep -E "/Cinar|FATAL|E/AndroidRuntime|F/DEBUG" | cut -c1-300 | tail -40 >> $S
exit 0
