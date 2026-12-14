# All Blue

Lecteur de documents pour Android, rapide, sans publicité et sans compte. Tout reste sur le téléphone.

Une appli **Thousand Labs** · Page officielle : https://github.com/ThousandLabs/All-Blue

## Ce qu'elle lit

PDF, Word (.docx), Excel (.xlsx), PowerPoint (.pptx), EPUB, fichiers texte (.txt, .csv…) et images.
Les anciens formats Office (.doc, .xls, .ppt) ne sont pas pris en charge : All Blue propose alors de les ouvrir avec une autre appli.

## Fonctions

**Lecture**
- Pages calculées à la demande : ouverture quasi instantanée, même pour un gros PDF.
- Zoom à deux doigts ou double appui, reprise à la dernière page, barre pour sauter à une page.
- Couleurs de lecture : normal, nuit, sépia.
- Mode texte adaptatif : le texte du PDF se remet à la largeur de l'écran, taille réglable.
- Lecture à voix haute hors ligne, avec la voix française du téléphone (vitesse réglable).
- Recherche dans le document, sommaire cliquable, favoris.
- PowerPoint fidèles à l'original (couleurs, fonds, formes, tableaux, polices aux mêmes dimensions qu'Office : le texte reste dans ses cadres), onglets de feuilles pour les Excel, chapitres pour les EPUB.
- Mode présentation plein écran pour les PowerPoint : une diapo à la fois, glisser ou toucher les bords pour avancer.

**Retouche des PDF**
- Stylo, surligneur, texte, signature (dessinée une fois, réutilisable).
- Masquage définitif d'une information (numéro, adresse…) avant envoi.
- Pages : pivoter, supprimer, réorganiser, extraire.
- Scanner de documents : bords détectés, recadrage et netteté automatiques, plusieurs pages, PDF prêt à envoyer.
- Fusion de plusieurs PDF, photos en PDF, compression pour WhatsApp.
- Remplir les formulaires PDF (champs texte et cases à cocher).
- Numéroter les pages, ajouter un filigrane (COPIE, CONFIDENTIEL…).
- Ajouter ou retirer un mot de passe.
- Copie de secours automatique de l'original avant chaque modification.

**Modification des fichiers Office**
- Word : corriger, ajouter ou supprimer des paragraphes, mise en forme conservée.
- Excel : modifier ou ajouter des cellules, formules à la française (=SOMME(A1:A5)), recalcul automatique.
- PowerPoint : corriger les textes diapo par diapo.

**Documents scannés (OCR, hors ligne)**
- Reconnaissance du texte des PDF scannés : recherche, mode texte, voix et conversion en Word deviennent possibles.
- Création d'un PDF « cherchable » (texte invisible sous l'image).
- Extraction du texte d'une photo.

**Conversion et partage**
- PDF vers Word (.docx modifiable).
- Word, Excel, PowerPoint et EPUB vers PDF (menu > Exporter en PDF).
- Envoyer seulement certaines pages, ou une page en image.
- Impression.

**Retrouver ses fichiers**
- Récents sans doublons (un document ouvert souvent n'apparaît qu'une fois et remonte en haut), favoris, raccourci Documents WhatsApp, Téléchargements, tout le stockage.
- « Tous mes documents » : tous les PDF, Word, Excel… du téléphone, filtrables par type.
- Recherche par nom, et dans le contenu des documents.
- Détection des doublons.

**Apparence**
- Thème clair (par défaut), sombre ou comme le téléphone, et six couleurs principales au choix.
- Quatre icônes inspirées de la mer : la bouteille le matin, la barre du navire l'après-midi, le voilier le soir, le poisson la nuit (ou une icône fixe au choix).

Chaque fonction peut être activée ou désactivée dans Réglages. Un guide « Comment faire » est intégré dans Réglages.

## Installation

1. Ouvrez la page **Releases** du dépôt et téléchargez `AllBlue.apk` de la dernière version.
2. Installez-le (autorisez l'installation hors Play Store la première fois).
3. Au premier lancement, touchez **Autoriser** pour donner l'accès aux fichiers.
4. Pour en faire le lecteur par défaut : ouvrez un PDF depuis WhatsApp ou vos fichiers, choisissez **All Blue**, puis **Toujours**. Faites de même une fois pour Word, Excel et PowerPoint.

Les mises à jour suivantes s'installent depuis l'appli (Réglages > Mises à jour).

## Nouveautés

- **Version 7** : icône changeante fiable : elle change toute seule à l'heure de chaque tranche (réveil Android, même après un redémarrage ou un changement d'heure, et à l'extinction de l'écran) ; bouton « Autoriser en arrière-plan » dans Réglages > Apparence, indispensable sur les téléphones Tecno.
- **Version 6** : scanner de documents (Outils > Scanner un document) : la feuille est détectée et recadrée toute seule, plusieurs pages, PDF rangé dans Documents/All Blue. Formulaires PDF remplissables, numéros de page et filigrane (menu d'un PDF).
- **Version 5** : PowerPoint affichés fidèlement : couleurs du thème, fonds de diapo, formes rondes et arrondies, transparence, textes des modèles bien placés, puces, tableaux en couleur ; plus aucun texte qui se superpose.
- **Version 4** : liste des récents sans doublons ; un document rouvert, même depuis WhatsApp ou un autre dossier, remonte en haut au lieu d'être ajouté une nouvelle fois, et les doublons déjà présents sont retirés.
- **Version 3** : thème clair par défaut, thème sombre et couleur principale au choix ; quatre icônes qui changent selon le moment de la journée.
- **Version 2** : modification directe des Word, Excel et PowerPoint ; reconnaissance du texte des documents scannés (OCR) et PDF cherchables ; texte des photos ; PDF vers Word.
- **Version 1** : lecteur PDF, Word, Excel, PowerPoint, EPUB ; annotations, signature, outils de pages, fusion, compression ; recherche, doublons, copies de secours.

## Technique

Kotlin + Jetpack Compose. Affichage des PDF par le moteur intégré à Android (PDFium) ; modifications par PDFBox (licence Apache 2.0) ; reconnaissance du texte par ML Kit (hors ligne).
L'APK est compilé et publié automatiquement par GitHub Actions à chaque envoi sur `main`.
