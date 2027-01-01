# Carte du code d'All Blue

Sources : `app/src/main/java/com/thousandlabs/allblue/` (abrégé `K/`) et `atelier/`.

| Sujet | Fichier | Repère |
|---|---|---|
| Écrans, navigation, ouverture depuis une autre appli | K/MainActivity.kt | `Screen`, `Nav`, `handleIntent` |
| Porte d'Atlas : chercher, ouvrir, prêter, lecture ; ordres au lecteur PDF | K/Porte.kt ; K/pdf/PdfScreen.kt | `faire`, `chercher`, `Lecteur`, `obeir` ; vérifie le certificat d'Atlas ; réponse JSON dans `r` ; ne rend jamais un contenu |
| Types de fichiers, enregistrement, copies de secours, partage | K/data/Files.kt | `EXT`, `replaceDocument`, `siblingName`, `backup` |
| Réglages, récents, favoris | K/data/Prefs.kt | `Feature`, `addRecent` |
| Aperçus des documents | K/data/Vignettes.kt | `charger`, `capturer` |
| Accueil, actions sur un fichier, création, tri | K/ui/Accueil.kt | `AccueilTab`, `ActionsFichier`, `NouveauDocument` |
| Fichiers, Outils, Réglages, guide intégré | K/ui/HomeScreen.kt | `BrowseTab`, `ToolsTab`, `SettingsTab`, `GUIDE` |
| Couleurs et thème | K/ui/Theme.kt | `palette`, `typeColor` |
| Word, Excel, PowerPoint : écran Android et pont | K/docs/AtelierScreen.kt | `Pont`, `recevoir`, `shouldInterceptRequest` |
| Outils communs de l'atelier (polices, barre, envoi) | atelier/src/commun.js | `POLICES`, `installerBarre`, `envoyer` |
| Word / Excel / PowerPoint (modification) | atelier/src/word.js, excel.js, powerpoint.js | `installerBarre([`, `exposer({` |
| PowerPoint : lecture et présentation | atelier/src/diapos.js | `dessiner`, `presenter` |
| Excel à la française (nombres, dates, formules) | atelier/src/francais.js | `FONCTIONS`, `entree` |
| Assemblage de l'atelier | atelier/build.mjs | `INUTILES`, `francise` |
| Lecture confort, EPUB, affichage de secours | K/docs/OfficeScreen.kt, OfficeHtml.kt | `OfficeScreen` |
| Éditeur de secours | K/docs/EditOfficeScreen.kt, OfficeEdit.kt | |
| PDF : lecture, menus, recherche | K/pdf/PdfScreen.kt | `FeuilleOutils`, `PageView`, `SearchDialog` |
| PDF : annotations et correction | K/pdf/AnnotateScreen.kt | `Tool`, `DrawingLayer` |
| PDF : écriture dans le fichier | K/pdf/PdfTools.kt | `applyMarks`, `aplatir`, `lines` |
| PowerPoint vers PDF sans fenêtre d'impression | app/src/main/java/android/print/PdfDirect.kt | |

## À mettre à jour à chaque changement visible

`GUIDE` dans HomeScreen.kt, README (fonctions et Nouveautés), cette carte si un fichier change de rôle.

## Pièges

- La WebView doit garder `layoutParams` à -1/-1, sinon Word et Excel s'affichent vides.
- `build.mjs` modifie deux fonctions d'ooxml-core pour le français : après une mise à jour des bibliothèques, il s'arrête si les repères ont changé.
- Les versions des bibliothèques sont figées ; les boutons rapides de Word et d'Excel cliquent sur ceux du ruban (repères `data-action`).
- Le masquage d'un PDF doit toujours passer par `aplatir` : un simple rectangle laisserait le texte lisible.
- Aucun accès réseau dans l'atelier : toute adresse autre que `allblue.local` est refusée.

## Compilation et publication

- Atelier seul : `cd atelier && npm ci && node build.mjs`.
- Branche `test/...` : APK de contrôle non publié, et captures dans un téléphone virtuel (`apercu.yml`, `atelier/essais/captures.sh`), déposées sur la branche `captures-36`.
- `main` : APK signé et publié automatiquement (Releases), avec le message du commit comme note.
