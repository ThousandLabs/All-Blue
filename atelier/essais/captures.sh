#!/bin/bash
P=com.thousandlabs.allblue; mkdir -p captures
(cd /tmp && python3 -m http.server 8000 > /tmp/visites.txt 2>&1 &) 
adb install -r -g app/build/outputs/apk/release/app-release.apk || exit 1
adb shell appops set $P MANAGE_EXTERNAL_STORAGE allow; adb shell mkdir -p /sdcard/Documents/Cours; adb push atelier/essais/docs/essai.epub /sdcard/Documents/Cours/
adb shell settings put global window_animation_scale 0; adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 5
adb shell am start -W -n $P/.MainActivity -a android.intent.action.VIEW -d "file:///sdcard/Documents/Cours/essai.epub"; sleep 9; adb exec-out screencap -p > captures/1.png
adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml u.xml
xy=$(python3 -c "
import re;t=open('u.xml',encoding='utf8').read()
for n in re.findall(r'<node[^>]*>',t):
    if 'Chapitre suivant' in n:
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds=\"([^\"]*)\"',n)[1])));print((a[0]+a[2])//2,(a[1]+a[3])//2);break")
adb shell input tap $xy; sleep 4; adb exec-out screencap -p > captures/2.png
cat /tmp/visites.txt > captures/visites.txt; adb logcat -d -s AndroidRuntime:E > captures/journal.txt; true
