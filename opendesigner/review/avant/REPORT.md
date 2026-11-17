# Review report: this UI

Made 2026-11-17 · app://seamlessshare · 59 probe run(s) · system: none found

## Verdict: FAIL

14 error(s) found in what was checked.

14 errors · 1 warnings · 4 notes · coverage 59/147 cells done

1 finding(s) below are **unverified** (reasoned, not observed).

## What was not checked

**Skipped on purpose** (88)
- `/desktop-envoyer|411x844|dark`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-envoyer|411x844|light`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-recevoir|411x844|dark`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-recevoir|411x844|light`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-portail|411x844|dark`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-portail|411x844|light`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-historique|411x844|dark`: la fenêtre desktop ne descend pas sous 820 px de large
- `/desktop-historique|411x844|light`: la fenêtre desktop ne descend pas sous 820 px de large
- `/mobile-envoyer|820x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-envoyer|820x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-envoyer|1040x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-envoyer|1040x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-envoyer|1440x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-envoyer|1440x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|820x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|820x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|1040x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|1040x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|1440x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-recevoir|1440x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|820x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|820x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|1040x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|1040x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|1440x900|dark`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `/mobile-historique|1440x900|light`: écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi)
- `task:/desktop-envoyer|scroll-walk`: contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress)
- `task:/desktop-envoyer|hover-and-press`: survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait
- `task:/desktop-envoyer|motion`: animations non décomposées image par image
- `task:/desktop-envoyer|reduced-motion`: Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle
- `task:/desktop-envoyer|forced-colors`: contraste élevé de Windows non pris en charge par Compose desktop ; non testé
- `task:/desktop-envoyer|console-and-network`: app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile
- `task:/desktop-envoyer|letter-reveals`: sans objet : aucun texte qui apparaît lettre par lettre
- `task:/desktop-envoyer|floating-bars`: la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures
- `task:/desktop-envoyer|toggles`: pas d'interrupteur sur cet écran
- `task:/desktop-recevoir|scroll-walk`: contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress)
- `task:/desktop-recevoir|hover-and-press`: survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait
- `task:/desktop-recevoir|motion`: animations non décomposées image par image
- `task:/desktop-recevoir|reduced-motion`: Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle
- `task:/desktop-recevoir|forced-colors`: contraste élevé de Windows non pris en charge par Compose desktop ; non testé
- `task:/desktop-recevoir|console-and-network`: app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile
- `task:/desktop-recevoir|letter-reveals`: sans objet : aucun texte qui apparaît lettre par lettre
- `task:/desktop-recevoir|floating-bars`: la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures
- `task:/desktop-recevoir|toggles`: pas d'interrupteur sur cet écran
- `task:/desktop-portail|scroll-walk`: contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress)
- `task:/desktop-portail|hover-and-press`: survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait
- `task:/desktop-portail|motion`: animations non décomposées image par image
- `task:/desktop-portail|reduced-motion`: Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle
- `task:/desktop-portail|forced-colors`: contraste élevé de Windows non pris en charge par Compose desktop ; non testé
- `task:/desktop-portail|console-and-network`: app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile
- `task:/desktop-portail|letter-reveals`: sans objet : aucun texte qui apparaît lettre par lettre
- `task:/desktop-portail|floating-bars`: la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures
- `task:/desktop-historique|scroll-walk`: contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress)
- `task:/desktop-historique|hover-and-press`: survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait
- `task:/desktop-historique|motion`: animations non décomposées image par image
- `task:/desktop-historique|reduced-motion`: Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle
- `task:/desktop-historique|forced-colors`: contraste élevé de Windows non pris en charge par Compose desktop ; non testé
- `task:/desktop-historique|console-and-network`: app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile
- `task:/desktop-historique|letter-reveals`: sans objet : aucun texte qui apparaît lettre par lettre
- `task:/desktop-historique|floating-bars`: la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures

## Errors (14)

### Le focus clavier arrive sur des boutons invisibles (Ouvrir, Afficher dans le dossier, Retirer) dans les listes de fichiers
`H-001` · IN-02 Focus ring removed or too faint · **operated**
- Where: desktop · Historique et Recevoir · 1040x700 · sombre
- Expected: un indicateur de focus visible à chaque arrêt de Tab (WCAG 2.4.7) : ici 0 % des pixels changent autour du bouton focalisé, car les actions ont une opacité de 0 hors survol
- Evidence: `focus/desktop-historique-1040x700-dark.json`, `focus/desktop-recevoir-1040x700-dark.json`
- Fix: DesktopMainScreen.kt, HistoryRow : afficher les actions quand la ligne a le focus (onFocusChanged sur la ligne, ou collectIsFocusedAsState) en plus du survol, ou les laisser visibles en gris

### Le focus clavier est presque invisible partout sur desktop : seul un léger voile Material marque l'élément actif
`H-007` · IN-02 Focus ring removed or too faint · **operated**
- Where: desktop · navigation, boutons, lignes d'appareils, dialogues · sombre et clair (vérificateur)
- Expected: un indicateur visible (WCAG 2.4.7), avec 3:1 de contraste comme repère (1.4.11) ; mesuré : 1,12 à 1,34:1 entre l'état focalisé et non focalisé (Fermer, Annuler, Refuser : 1,12 à 1,13:1)
- Evidence: `verifier/v-envoyer-light-focus.json`, `verifier/v-theme-dialog-dark-focus.json`, `verifier/v-saisie-ip-dark-focus.json`, `verifier/v-demande-entrante-dark-focus.json`
- Fix: DesktopMainScreen.kt : un anneau de focus net (Modifier.border de 2 dp en primary quand l'élément a le focus, via onFocusChanged ou une indication personnalisée) sur les éléments cliquables

### L'interrupteur du portail web n'a pas de nom pour les lecteurs d'écran
`M-IN03-0004` · IN-03 Names, roles and structure · **measured** · WCAG 4.1.2
- Where: desktop · Portail web · toutes tailles et thèmes; mobile · Recevoir (carte Portail web) · 411 dp
- Measured: contrôle de rôle Switch sans texte ni description (desktop) ; android.view.View cochable sans libellé (mobile)
- Expected: chaque contrôle annoncé avec un nom, par exemple « Portail web, désactivé » (WCAG 4.1.2)
- Evidence: `probes/desktop-portail-1040x700-dark.json`, `probes/etat-mobile-portail-ouvert-light.json`
- Fix: SeamlessShareApp.kt et DesktopMainScreen.kt : rendre toute la ligne commutable (Modifier.toggleable avec role = Role.Switch, le Switch avec onCheckedChange = null), ou Modifier.semantics { contentDescription = "Portail web" } sur le Switch

### Libellés blancs sur les boutons bleus du thème sombre : contraste 3,68:1
`M-MS04-0001` · MS-04 Contrast judged by eye · **measured** · WCAG 1.4.3
- Where: desktop · Envoyer, Portail web · 820/1040/1440 · sombre (Deep Ocean); mobile · Envoyer · 411 dp · sombre; desktop · dialogue « Demande de transfert » (Accepter) · sombre
- Measured: #FFFFFF sur #3B82F6 = 3,68:1 (texte 14 sp, graisse 500) : « Choisir des fichiers… », « Ajouter des fichiers… », « Ouvrir le portail », « Rechercher des appareils », « Accepter » ; aussi « Le code correspond » dans le dialogue de code sombre (3,68:1, confirmé par le vérificateur)
- Expected: 4,5:1 minimum pour un texte de 14 sp (WCAG 1.4.3)
- Evidence: `probes/desktop-envoyer-1040x700-dark.json`, `shots/desktop-envoyer-1040x700-dark.png`, `probes/mobile-envoyer-411x914-dark.json`, `shots/mobile-envoyer-411x914-dark.png`, `verifier/v-confirmation-code-820x560-dark.json`
- Fix: Theme.kt, DeepOceanColorScheme : texte foncé sur le bleu (onPrimary = #0F172A : 4,85:1 sur #3B82F6, 7,02:1 sur #60A5FA), ou un bleu plus foncé pour primary (#2563EB : 5,17:1 avec le blanc, comme le thème clair)

### Texte bleu sur les surfaces sombres des cartes et dialogues : contraste de 3,03 à 3,98:1
`M-MS04-0002` · MS-04 Contrast judged by eye · **measured** · WCAG 1.4.3
- Where: mobile · Envoyer, Recevoir · 411 dp · sombre (boutons « Scanner un QR code », « Copier l'adresse »); mobile · dialogues « Adresse IP » et « Thème » · sombre (Annuler, Fermer); desktop · dialogue « Demande de transfert » · sombre (Refuser); desktop · dialogues « Adresse IP » et « Thème » · sombre (Annuler, Fermer : 3,03:1); desktop · dialogue « Vérifiez le code » · sombre (Annuler : 3,42:1)
- Measured: #3B82F6 sur #1E293B = 3,98:1 ; sur #263449 = 3,42:1 ; sur #2E3C52 = 3,03:1
- Expected: 4,5:1 minimum (WCAG 1.4.3). Le même bleu passe sur le fond le plus sombre (#0B1222 : 5,08:1)
- Evidence: `probes/mobile-envoyer-411x914-dark.json`, `probes/etat-mobile-saisie-ip-dark.json`, `probes/etat-demande-entrante-820x560-dark.json`, `shots/etat-demande-entrante-820x560-dark.png`, `verifier/v-theme-dialog-1040x700-dark.json`, `verifier/v-saisie-ip-1040x700-dark.json`
- Fix: Theme.kt, DeepOceanColorScheme : un primary plus clair, #93C5FD, passe sur toutes ces surfaces (6,18:1 sur #2E3C52, 6,97:1 sur #263449, 8,11:1 sur #1E293B) avec onPrimary = #0F172A (9,9:1) ; #60A5FA ne suffit pas sur #2E3C52 (4,38:1)

### Boutons bleus des dialogues du thème clair : contraste de 4,19 à 4,39:1
`M-MS04-0003` · MS-04 Contrast judged by eye · **measured** · WCAG 1.4.3
- Where: desktop · dialogue « Vérifiez le code » · clair (Annuler : 4,39:1); desktop · dialogue « Demande de transfert » · clair (Refuser : 4,39:1); desktop · dialogues « Adresse IP » et « Thème » · clair (Annuler, Fermer : 4,19:1)
- Measured: #2563EB sur #E8EDF3 = 4,39:1 ; sur #E2E8F0 = 4,19:1 (14 sp, graisse 500)
- Expected: 4,5:1 minimum, sans arrondi (WCAG 1.4.3)
- Evidence: `probes/etat-confirmation-code-820x560-light.json`, `shots/etat-confirmation-code-820x560-light.png`, `verifier/v-demande-entrante-820x560-light.json`, `verifier/v-saisie-ip-1040x700-light.json`, `verifier/v-theme-dialog-1040x700-light.json`
- Fix: Fond des dialogues en surfaceContainerLowest (#FFFFFF : 5,17:1), ou primary #1D4ED8 dans PureSnowColorScheme (5,69:1 sur #E8EDF3)

### Thème « Warm Amber » (Android) : le texte ambre est illisible, contraste de 1,53 à 1,79:1
`M-MS04-0007` · MS-04 Contrast judged by eye · **measured** · WCAG 1.4.3
- Where: mobile · Envoyer, Recevoir, dialogue Thème · 411 dp · Warm Amber
- Measured: #FFB300 sur #FFFFFF = 1,79:1 (Copier l'adresse, Scanner un QR code) ; sur #FFF8E1 = 1,69:1 (Adresse IP) ; Fermer 1,53:1 sur #FFEBBD
- Expected: 4,5:1 minimum (WCAG 1.4.3)
- Evidence: `verifier/mobile/verif-amber-recevoir.json`, `verifier/mobile/verif-amber-envoyer.json`, `verifier/mobile/verif-amber-theme-dialog.json`, `verifier/mobile/verif-amber-envoyer.png`
- Fix: Theme.kt, AmberColorScheme : garder l'ambre pour les fonds (le texte #3E2723 y fait 7,7:1) et un ambre foncé pour le texte et les bordures, ou retirer ce thème

### Thème « Sunset Glow » (Android) : orange sous le seuil, en bouton comme en texte
`M-MS04-0008` · MS-04 Contrast judged by eye · **measured** · WCAG 1.4.3
- Where: mobile · Envoyer, Recevoir · 411 dp · Sunset Glow
- Measured: blanc sur #F4511E = 3,48:1 (Rechercher des appareils) ; #F4511E sur #2D2F31 = 3,87:1 (Scanner un QR code, Copier l'adresse) ; calculé, non capturé : 2,81:1 sur le fond des dialogues #424446
- Expected: 4,5:1 minimum (WCAG 1.4.3)
- Evidence: `verifier/mobile/verif-sunset-envoyer.json`, `verifier/mobile/verif-sunset-recevoir.json`
- Fix: Theme.kt, SunsetColorScheme : texte foncé sur l'orange, et un orange plus clair pour le texte sur fond sombre

### Bouton « Copier l'adresse » réduit à 0 × 0 avec le texte à 200 %
`M-ST12-0005` · ST-12 Text runs out of its box or is cut off by the box around it · **measured** · WCAG 1.4.4
- Where: desktop · Portail web (ouvert) · 1040x700 · sombre · texte 200 %; desktop · Portail web (ouvert) · 1440x900 · sombre · texte 200 % (vérificateur)
- Measured: boîte du bouton 0 × 0 dp : l'adresse occupe toute la largeur de la carte (300 dp)
- Expected: le contrôle reste visible et utilisable avec un texte agrandi à 200 % (WCAG 1.4.4)
- Evidence: `probes/stress-texte200-desktop-portail-1040x700-dark.json`, `shots/stress-texte200-desktop-portail-1040x700-dark.png`, `verifier/v-portail-ouvert-texte200-1440x900-dark.json`
- Fix: DesktopMainScreen.kt, PortalAccessCard : passer l'adresse à la ligne (Column, ou weight(1f, fill = false) sur le texte) pour que le bouton garde sa taille

### Avec le texte à 200 %, « Envoyer le texte du presse-papiers » est coupé en bas de la zone de dépôt et « Choisir un dossier… » se casse au milieu des mots
`H-003` · ST-12 Text runs out of its box or is cut off by the box around it · **seen**
- Where: desktop · Envoyer · 1040x700 · sombre · texte 200 %
- Expected: aucun contenu perdu à 200 % (WCAG 1.4.4)
- Evidence: `shots/stress-texte200-desktop-envoyer-1040x700-dark.png`
- Fix: DesktopMainScreen.kt, DropZone : rendre la colonne défilable (verticalScroll) au lieu de la centrer dans une hauteur fixe

### Avec le texte à 200 %, le dialogue Thème perd son bouton « Fermer »
`H-008` · ST-12 Text runs out of its box or is cut off by the box around it · **seen**
- Where: desktop · 820x560 · texte 200 % ; mobile · 411 dp · texte 200 % (vérificateur)
- Expected: aucun contrôle perdu à 200 % (WCAG 1.4.4) ; le dialogue ne défile pas. Retour arrière le ferme encore sur Android ; Échap non testé sur desktop
- Evidence: `verifier/v-theme-dialog-820x560-texte200-dark.png`, `verifier/mobile/verif-texte200-theme-dialog-dark.png`
- Fix: SeamlessShareApp.kt, ThemeSelectionDialog : Column défilable (verticalScroll) pour la liste, avec Fermer hors de la zone qui défile

### Le bouton « Choisir un dossier… » se casse sur 4 lignes dans la fenêtre minimale
`H-002` · ST-13 An ellipsis or line clamp hides words in a heading, button or label · **seen**
- Where: desktop · Envoyer · 820x560 · clair et sombre
- Expected: un libellé de bouton sur une ligne (la sonde mesure 4 lignes pour ce texte)
- Evidence: `shots/desktop-envoyer-820x560-light.png`, `shots/desktop-envoyer-820x560-dark.png`, `probes/desktop-envoyer-820x560-dark.json`
- Fix: DesktopMainScreen.kt, DropZone : empiler les deux boutons en colonne sous une largeur donnée (BoxWithConstraints) ou utiliser FlowRow ; la liste d'appareils (300 dp fixes) peut aussi rétrécir

### Avec le texte à 200 %, l'onglet « Historique » de la barre du bas se coupe au milieu du mot (« Historiqu / e »)
`H-004` · ST-13 An ellipsis or line clamp hides words in a heading, button or label · **seen**
- Where: mobile · barre de navigation · 411 dp · texte 200 % (réglage Android)
- Expected: un libellé d'onglet entier, sur une ligne (WCAG 1.4.4)
- Evidence: `shots/stress-texte200-mobile-envoyer.png`, `shots/stress-texte200-mobile-recevoir-s1.png`
- Fix: SeamlessShareApp.kt, NavigationBarItem : label = { Text(..., maxLines = 1, softWrap = false) } avec une taille plafonnée, ou alwaysShowLabel = false au-delà d'un certain fontScale

### Avec le texte à 200 % dans la fenêtre minimale, le port est coupé dans Recevoir (« 192.168.1.5 •… »)
`H-009` · ST-13 An ellipsis or line clamp hides words in a heading, button or label · **seen**
- Where: desktop · Recevoir · 820x560 · sombre · texte 200 % (vérificateur)
- Expected: l'adresse et le port lisibles en entier (WCAG 1.4.4) : le port sert à l'envoi manuel
- Evidence: `verifier/v-texte200-recevoir-820x560-dark.png`
- Fix: DesktopMainScreen.kt, InfoRow : laisser l'adresse passer à la ligne au lieu de l'ellipse

## Warnings (1)

### Premier scan de QR code : message brut de Google en anglais, en rouge (« Waiting for the Barcode UI module to be downloaded. »)
`H-005` · ST-16 No loading, empty, error or offline state · **operated**
- Where: mobile · Envoyer · 411 dp · clair, premier usage
- Expected: un message en français qui dit quoi faire : « Le lecteur de QR code s'installe. Réessayez dans quelques secondes. »
- Evidence: `shots/etat-mobile-scanner-light.png`
- Fix: Platform.android.kt, rememberQrScanner : traduire les échecs connus (module en cours de téléchargement, caméra refusée) au lieu de transmettre e.message

## Notes (4)

### Les lignes de choix de thème n'exposent ni rôle ni état sélectionné
`H-010` · IN-03 Names, roles and structure · **inferred** · unverified
- Where: desktop et mobile · dialogue Thème (vérificateur)
- Expected: un groupe de boutons radio (Role.RadioButton, selected) pour que le lecteur d'écran annonce le choix
- Evidence: `verifier/v-theme-dialog-1040x700-dark.json`
- Fix: SeamlessShareApp.kt, ThemeSelectionDialog : Modifier.selectable(selected, role = Role.RadioButton) sur chaque ligne

### Quatre graisses de police utilisées (400, 500, 600, 700)
`M-MS02-0006` · MS-02 Type scale drift · **measured**
- Where: desktop · tous les écrans
- Measured: 400 : 191 textes, 500 : 333, 600 : 100, 700 : 6 ; 7 tailles (12, 14, 16, 22, 24, 28, 36 sp)
- Expected: trois graisses au plus, sans deux graisses voisines (500 et 600) : une pratique, pas une règle
- Evidence: `probes/`
- Fix: garder 400 / 600 / 700 et ramener les 500 (boutons, noms) à 600 ou 400

### Sur Android, changer la taille du texte ou de la fenêtre ramène à l'onglet Envoyer
`H-011` · ST-10 A box changes height between states · **seen**
- Where: mobile (vérificateur)
- Expected: l'onglet ouvert est conservé
- Evidence: `verifier/mobile/verif-large-2400x1600-recevoir.png`
- Fix: SeamlessShareApp.kt : rememberSaveable au lieu de remember pour selectedTab

### Chemins et noms de fichiers longs coupés par « … » sans moyen de lire la fin
`H-006` · ST-13 An ellipsis or line clamp hides words in a heading, button or label · **seen**
- Where: desktop · Recevoir (dossier de réception), Portail web (fichiers partagés)
- Expected: le texte complet accessible (infobulle ou passage à la ligne)
- Evidence: `shots/etat-transfert-en-cours-820x560-dark.png`, `shots/stress-texte200-desktop-portail-1040x700-dark.png`
- Fix: DesktopMainScreen.kt : WithTooltip autour du chemin (InfoRow) et des noms de fichiers partagés, comme dans l'historique

## Coverage

| Cell | Status | Evidence |
|---|---|---|
| `/desktop-envoyer|411x844|dark` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-envoyer|411x844|light` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-envoyer|820x900|dark` | done | probes/desktop-envoyer-820x560-dark.json, shots/desktop-envoyer-820x560-dark.png |
| `/desktop-envoyer|820x900|light` | done | probes/desktop-envoyer-820x560-light.json, shots/desktop-envoyer-820x560-light.png |
| `/desktop-envoyer|1040x900|dark` | done | probes/desktop-envoyer-1040x700-dark.json, shots/desktop-envoyer-1040x700-dark.png |
| `/desktop-envoyer|1040x900|light` | done | probes/desktop-envoyer-1040x700-light.json, shots/desktop-envoyer-1040x700-light.png |
| `/desktop-envoyer|1440x900|dark` | done | probes/desktop-envoyer-1440x900-dark.json, shots/desktop-envoyer-1440x900-dark.png |
| `/desktop-envoyer|1440x900|light` | done | probes/desktop-envoyer-1440x900-light.json, shots/desktop-envoyer-1440x900-light.png |
| `/desktop-recevoir|411x844|dark` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-recevoir|411x844|light` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-recevoir|820x900|dark` | done | probes/desktop-recevoir-820x560-dark.json, shots/desktop-recevoir-820x560-dark.png |
| `/desktop-recevoir|820x900|light` | done | probes/desktop-recevoir-820x560-light.json, shots/desktop-recevoir-820x560-light.png |
| `/desktop-recevoir|1040x900|dark` | done | probes/desktop-recevoir-1040x700-dark.json, shots/desktop-recevoir-1040x700-dark.png |
| `/desktop-recevoir|1040x900|light` | done | probes/desktop-recevoir-1040x700-light.json, shots/desktop-recevoir-1040x700-light.png |
| `/desktop-recevoir|1440x900|dark` | done | probes/desktop-recevoir-1440x900-dark.json, shots/desktop-recevoir-1440x900-dark.png |
| `/desktop-recevoir|1440x900|light` | done | probes/desktop-recevoir-1440x900-light.json, shots/desktop-recevoir-1440x900-light.png |
| `/desktop-portail|411x844|dark` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-portail|411x844|light` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-portail|820x900|dark` | done | probes/desktop-portail-820x560-dark.json, shots/desktop-portail-820x560-dark.png |
| `/desktop-portail|820x900|light` | done | probes/desktop-portail-820x560-light.json, shots/desktop-portail-820x560-light.png |
| `/desktop-portail|1040x900|dark` | done | probes/desktop-portail-1040x700-dark.json, shots/desktop-portail-1040x700-dark.png |
| `/desktop-portail|1040x900|light` | done | probes/desktop-portail-1040x700-light.json, shots/desktop-portail-1040x700-light.png |
| `/desktop-portail|1440x900|dark` | done | probes/desktop-portail-1440x900-dark.json, shots/desktop-portail-1440x900-dark.png |
| `/desktop-portail|1440x900|light` | done | probes/desktop-portail-1440x900-light.json, shots/desktop-portail-1440x900-light.png |
| `/desktop-historique|411x844|dark` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-historique|411x844|light` | skipped | la fenêtre desktop ne descend pas sous 820 px de large |
| `/desktop-historique|820x900|dark` | done | probes/desktop-historique-820x560-dark.json, shots/desktop-historique-820x560-dark.png |
| `/desktop-historique|820x900|light` | done | probes/desktop-historique-820x560-light.json, shots/desktop-historique-820x560-light.png |
| `/desktop-historique|1040x900|dark` | done | probes/desktop-historique-1040x700-dark.json, shots/desktop-historique-1040x700-dark.png |
| `/desktop-historique|1040x900|light` | done | probes/desktop-historique-1040x700-light.json, shots/desktop-historique-1040x700-light.png |
| `/desktop-historique|1440x900|dark` | done | probes/desktop-historique-1440x900-dark.json, shots/desktop-historique-1440x900-dark.png |
| `/desktop-historique|1440x900|light` | done | probes/desktop-historique-1440x900-light.json, shots/desktop-historique-1440x900-light.png |
| `/mobile-envoyer|411x844|dark` | done | probes/mobile-envoyer-411x914-dark.json, shots/mobile-envoyer-411x914-dark.png |
| `/mobile-envoyer|411x844|light` | done | probes/mobile-envoyer-411x914-light.json, shots/mobile-envoyer-411x914-light.png |
| `/mobile-envoyer|820x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|820x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1040x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1040x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1440x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1440x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|411x844|dark` | done | probes/mobile-recevoir-411x914-dark.json, shots/mobile-recevoir-411x914-dark-s1.png, shots/mobile-recevoir-411x914-dark.png |
| `/mobile-recevoir|411x844|light` | done | probes/mobile-recevoir-411x914-light.json, shots/mobile-recevoir-411x914-light-s1.png, shots/mobile-recevoir-411x914-light.png |
| `/mobile-recevoir|820x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|820x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1040x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1040x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1440x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1440x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|411x844|dark` | done | probes/mobile-historique-411x914-dark.json, shots/mobile-historique-411x914-dark.png |
| `/mobile-historique|411x844|light` | done | probes/mobile-historique-411x914-light.json, shots/mobile-historique-411x914-light.png |
| `/mobile-historique|820x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|820x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|1040x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|1040x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|1440x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|1440x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `task:/desktop-envoyer|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/desktop-envoyer|focus-walk` | done | focus/desktop-envoyer-1040x700-dark.json |
| `task:/desktop-envoyer|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/desktop-envoyer|states-and-data` | done | shots/etat-demande-entrante-820x560-dark.png, shots/etat-echec-820x560-dark.png, shots/etat-envoyer-appareil-choisi-1040x700-dark.png |
| `task:/desktop-envoyer|motion` | skipped | animations non décomposées image par image |
| `task:/desktop-envoyer|stress-text` | done | shots/stress-texte200-desktop-envoyer-1040x700-dark.png |
| `task:/desktop-envoyer|reduced-motion` | skipped | Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle |
| `task:/desktop-envoyer|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/desktop-envoyer|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/desktop-envoyer|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/desktop-envoyer|text-pixels` | done | probes/ |
| `task:/desktop-envoyer|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/desktop-envoyer|toggles` | skipped | pas d'interrupteur sur cet écran |
| `task:/desktop-recevoir|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/desktop-recevoir|focus-walk` | done | focus/desktop-recevoir-1040x700-dark.json |
| `task:/desktop-recevoir|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/desktop-recevoir|states-and-data` | done | shots/etat-transfert-en-cours-820x560-dark.png |
| `task:/desktop-recevoir|motion` | skipped | animations non décomposées image par image |
| `task:/desktop-recevoir|stress-text` | done | shots/stress-texte200-desktop-recevoir-1040x700-dark.png |
| `task:/desktop-recevoir|reduced-motion` | skipped | Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle |
| `task:/desktop-recevoir|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/desktop-recevoir|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/desktop-recevoir|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/desktop-recevoir|text-pixels` | done | probes/ |
| `task:/desktop-recevoir|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/desktop-recevoir|toggles` | skipped | pas d'interrupteur sur cet écran |
| `task:/desktop-portail|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/desktop-portail|focus-walk` | done | focus/desktop-portail-1040x700-dark.json |
| `task:/desktop-portail|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/desktop-portail|states-and-data` | done | shots/etat-portail-ouvert-1440x900-light.png, shots/etat-portail-ouvert-820x560-dark.png |
| `task:/desktop-portail|motion` | skipped | animations non décomposées image par image |
| `task:/desktop-portail|stress-text` | done | shots/stress-texte200-desktop-portail-1040x700-dark.png |
| `task:/desktop-portail|reduced-motion` | skipped | Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle |
| `task:/desktop-portail|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/desktop-portail|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/desktop-portail|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/desktop-portail|text-pixels` | done | probes/ |
| `task:/desktop-portail|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/desktop-portail|toggles` | done | shots/etat-portail-ouvert-820x560-dark.png |
| `task:/desktop-historique|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/desktop-historique|focus-walk` | done | focus/desktop-historique-1040x700-dark.json |
| `task:/desktop-historique|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/desktop-historique|states-and-data` | done | shots/desktop-historique-1040x700-dark.png |
| `task:/desktop-historique|motion` | skipped | animations non décomposées image par image |
| `task:/desktop-historique|stress-text` | done | shots/stress-texte200-desktop-historique-1040x700-dark.png |
| `task:/desktop-historique|reduced-motion` | skipped | Compose desktop ne lit pas le réglage d'animation de Windows ; l'app desktop n'a pas d'animation en boucle |
| `task:/desktop-historique|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/desktop-historique|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/desktop-historique|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/desktop-historique|text-pixels` | done | probes/ |
| `task:/desktop-historique|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/desktop-historique|toggles` | skipped | pas d'interrupteur sur cet écran |
| `task:/mobile-envoyer|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/mobile-envoyer|focus-walk` | skipped | ni clavier ni TalkBack testés sur Android |
| `task:/mobile-envoyer|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/mobile-envoyer|states-and-data` | done | shots/etat-mobile-saisie-ip-dark.png, shots/etat-mobile-scanner-light.png, shots/etat-mobile-theme-dark.png |
| `task:/mobile-envoyer|motion` | skipped | animations non décomposées image par image |
| `task:/mobile-envoyer|stress-text` | done | shots/stress-texte200-mobile-envoyer.png |
| `task:/mobile-envoyer|reduced-motion` | skipped | pas d'animation en boucle sur cet écran |
| `task:/mobile-envoyer|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/mobile-envoyer|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/mobile-envoyer|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/mobile-envoyer|text-pixels` | done | probes/ |
| `task:/mobile-envoyer|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/mobile-envoyer|toggles` | skipped | pas d'interrupteur sur cet écran |
| `task:/mobile-recevoir|scroll-walk` | done | shots/etat-mobile-portail-ouvert-light-s2.png, shots/mobile-recevoir-411x914-dark-s1.png |
| `task:/mobile-recevoir|focus-walk` | skipped | ni clavier ni TalkBack testés sur Android |
| `task:/mobile-recevoir|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/mobile-recevoir|states-and-data` | done | shots/etat-mobile-portail-ouvert-light.png |
| `task:/mobile-recevoir|motion` | skipped | animations non décomposées image par image |
| `task:/mobile-recevoir|stress-text` | done | shots/stress-texte200-mobile-recevoir.png |
| `task:/mobile-recevoir|reduced-motion` | done | shots/mobile-recevoir-animation-normale.png, shots/mobile-recevoir-animation-supprimee.png |
| `task:/mobile-recevoir|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/mobile-recevoir|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/mobile-recevoir|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/mobile-recevoir|text-pixels` | done | probes/ |
| `task:/mobile-recevoir|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/mobile-recevoir|toggles` | done | shots/etat-mobile-portail-ouvert-light.png |
| `task:/mobile-historique|scroll-walk` | skipped | contenu tenant dans l'écran aux tailles testées, sauf texte à 200 % (vu dans les captures de stress) |
| `task:/mobile-historique|focus-walk` | skipped | ni clavier ni TalkBack testés sur Android |
| `task:/mobile-historique|hover-and-press` | skipped | survol et appui non opérés (Material 3 par défaut) ; seul le parcours au clavier a été fait |
| `task:/mobile-historique|states-and-data` | done | shots/mobile-historique-411x914-light.png |
| `task:/mobile-historique|motion` | skipped | animations non décomposées image par image |
| `task:/mobile-historique|stress-text` | done | shots/stress-texte200-mobile-historique.png |
| `task:/mobile-historique|reduced-motion` | skipped | pas d'animation en boucle sur cet écran |
| `task:/mobile-historique|forced-colors` | skipped | contraste élevé de Windows non pris en charge par Compose desktop ; non testé |
| `task:/mobile-historique|console-and-network` | skipped | app native : pas de console web ; aucun plantage dans logcat pendant la revue mobile |
| `task:/mobile-historique|letter-reveals` | skipped | sans objet : aucun texte qui apparaît lettre par lettre |
| `task:/mobile-historique|text-pixels` | done | probes/ |
| `task:/mobile-historique|floating-bars` | skipped | la barre de transfert desktop et la barre du bas mobile ne recouvrent pas de contenu défilant dans les captures |
| `task:/mobile-historique|toggles` | skipped | pas d'interrupteur sur cet écran |

## Re-run

Fix, then run the same cells again and `review.py check` on the new probe files: it prints what was resolved and what is new. Do not mark a cell done from memory.


## Méthode et limites (app native)

- **Desktop** : rendu hors écran de l'interface réelle (Compose, ImageComposeScene) à l'échelle 125 %, avec de vraies instances de l'app ; mesures lues dans l'arbre d'accessibilité Compose (tailles et graisses de texte, nombre de lignes, boîtes et noms des contrôles) et contraste mesuré dans les pixels rendus. Parcours au clavier par la touche Tab, avec comparaison des pixels avant et après le focus.
- **Mobile** : émulateur Android (téléphone 1080 x 2400). Captures et arbre d'accessibilité via uiautomator, contraste mesuré dans les pixels. Le vérificateur a relevé que l'émulateur avait une densité forcée à 460 et non 420 : les tailles en dp de la sonde mobile sont surestimées d'environ 9,5 %. Aucun constat ne repose sur ces tailles.
- **Vérification indépendante** : un agent neuf, sans accès au raisonnement de la revue, a re-mesuré chaque erreur (toutes confirmées) et en a trouvé de nouvelles. Ses fichiers sont dans `verifier/`.
- **Pas vérifié** : vrais appareils, lecteurs d'écran réels (Narrator, TalkBack) au-delà des noms exposés, contraste élevé de Windows, survol, animations image par image, tablette, historique Android avec des fichiers.
- **Aucun projet de design system** (`opendesigner/`) : la revue juge les seuils d'accessibilité et la cohérence de l'app avec elle-même, pas des tokens. Aucune décision enregistrée ne couvre ces constats : ce sont tous des écarts réels.
