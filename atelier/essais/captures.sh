#!/bin/bash
# Parcours de contrôle dans un téléphone virtuel : chaque étape laisse une capture dans captures/.
P=com.thousandlabs.allblue
mkdir -p captures
adb install -r -g app/build/outputs/apk/release/app-release.apk || exit 1
adb shell appops set $P MANAGE_EXTERNAL_STORAGE allow
adb shell mkdir -p /sdcard/Documents/Cours
for f in atelier/essais/docs/*; do adb push "$f" /sdcard/Documents/Cours/ >/dev/null; done
adb shell settings put global window_animation_scale 0
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell dumpsys package com.google.android.webview | grep -m1 versionName
adb logcat -c
n=0
cap() { n=$((n+1)); adb exec-out screencap -p > "captures/$(printf %02d $n)_$1.png"; }
tap() { # tap "texte ou description" [rang]
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  local xy=$(python3 - "$1" "${2:-0}" <<'PY'
import re,sys,html
s=open('/tmp/u.xml',encoding='utf8').read(); r=[]
for m in re.finditer(r'<node [^>]*>',s):
    t=html.unescape(m.group(0))
    a=re.search(r' text="([^"]*)"',t); d=re.search(r'content-desc="([^"]*)"',t); b=re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"',t)
    if b and sys.argv[1] in ((a and a.group(1)) or '',(d and d.group(1)) or ''):
        x=list(map(int,b.groups())); r.append(((x[0]+x[2])//2,(x[1]+x[3])//2))
print(*r[int(sys.argv[2])] if len(r)>int(sys.argv[2]) else '')
PY
)
  if [ -z "$xy" ]; then echo "INTROUVABLE : $1"; return 1; fi
  adb shell input tap $xy; sleep 1.2
}
ouvrir() { adb shell am start -W -n $P/.MainActivity -a android.intent.action.VIEW -d "file:///sdcard/Documents/Cours/$1" >/dev/null; sleep "${2:-7}"; }
retour() { adb shell input keyevent 4; sleep 1.5; }

adb shell am start -W -n $P/.MainActivity; sleep 5; cap accueil_vide
ouvrir rapport.docx 9; cap docx_lecture
tap "Modifier"; sleep 3; adb shell input tap 500 1100; sleep 1; adb shell input text "Bonjour"; sleep 2; cap docx_edition
tap "Enregistrer"; cap docx_enregistrer; tap "Enregistrer dans ce fichier"; sleep 4; cap docx_enregistre; tap "Terminer"; sleep 3; cap docx_apres; retour
ouvrir budget.xlsx 8; cap xlsx_lecture
tap "Modifier"; sleep 2; adb shell input tap 800 700; sleep 1; tap "Saisir dans la cellule"; adb shell input keyevent --longpress 67; for k in 1 2 3 4 5 6 7 8; do adb shell input keyevent 67; done; adb shell input text "12,5"; sleep 1; cap xlsx_edition; adb shell input keyevent 66; sleep 1
tap "Tous les outils"; sleep 2; cap xlsx_ruban; retour; tap "Quitter"; sleep 2; retour
ouvrir complet.pptx 10; tap "Présenter"; sleep 3; cap pptx_presentation; retour; sleep 2; cap pptx_retour
tap "Modifier"; sleep 12; cap pptx_edition; adb shell input tap 300 1210; sleep 1; cap pptx_selection; tap "Insérer"; sleep 2; cap pptx_inserer; tap "Zone de texte"; sleep 2; cap pptx_zone; tap "Enregistrer"; tap "Enregistrer dans ce fichier"; sleep 5; cap pptx_enregistre; tap "Terminer"; sleep 6; cap pptx_relu
tap "Plus"; cap pptx_menu; tap "Convertir en PDF"; sleep 14; cap pptx_pdf; retour; retour
ouvrir complet.ppt 10; cap ppt_ancien; retour
ouvrir rapport.doc 8; cap doc_ancien; retour
ouvrir lettre.pdf 5; cap pdf
tap "Plus"; sleep 1; cap pdf_outils; retour
tap "Rechercher"; sleep 2; adb shell input text "comptable"; sleep 3; cap pdf_recherche; tap "Page 1"; sleep 3; cap pdf_surligne; retour
tap "Modifier"; sleep 3; cap pdf_edition; tap "Corriger"; sleep 3; adb shell input tap 330 678; sleep 2; cap pdf_corriger; adb shell input text "2"; tap "Corriger"; sleep 1; cap pdf_corrige; tap "Formes"; sleep 1; adb shell input swipe 300 900 700 1100 400; sleep 1; cap pdf_formes
adb shell input swipe 950 2230 200 2230 300; sleep 1; tap "Masquer"; adb shell input swipe 200 640 600 760 400; sleep 1; tap "Enregistrer"; tap "Enregistrer une copie"; sleep 5; cap pdf_masque; retour; retour; retour
adb shell am start -W -n $P/.MainActivity; sleep 3; cap accueil
tap "Actions"; sleep 1; cap actions; retour
tap "Fichiers"; sleep 1; cap fichiers; tap "Outils"; sleep 1; cap outils; tap "Réglages"; sleep 1; cap reglages
tap "Accueil"; tap "Diapos"; sleep 1; adb shell input text "Essai"; tap "Créer"; sleep 14; cap nouveau_pptx
adb pull /sdcard/Documents captures/fichiers >/dev/null
adb logcat -d -v brief -s Atelier:* AndroidRuntime:E | grep -v PARTIAL_OLE | tail -400 > captures/journal.txt
adb shell pidof $P >> captures/journal.txt
true
