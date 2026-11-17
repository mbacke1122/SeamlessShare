# Review report: this UI

Made 2026-11-17 · app://seamlessshare · 78 probe run(s) · system: none found

## Verdict: NO ERRORS FOUND

in the 59 cells that were checked (88 skipped with a reason). That is not the same as correct: see what was not checked.

0 errors · 1 warnings · 3 notes · coverage 59/147 cells done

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

## Warnings (1)

### Libellés de la barre du bas (Android) plafonnés à 150 % de la taille de texte
`M-ST13-0010` · ST-13 An ellipsis or line clamp hides words in a heading, button or label · **measured** · WCAG 1.4.4
- Where: mobile · barre de navigation · texte 200 %
- Measured: libellé entier sur une ligne, 1,52 fois sa largeur normale (vérificateur) ; le reste de l'écran suit 200 %
- Expected: WCAG 1.4.4 demande 200 % sans perte : rien n'est perdu ici, mais un auditeur strict pourrait refuser le plafond
- Evidence: `verifier-apres/mobile/verif2-texte200-envoyer.json`, `verifier-apres/mobile/crop-texte200-barre-nav.png`
- Fix: si un audit l'exige : libellé seulement sous l'onglet actif au-delà de 150 %, ou barre à icônes avec libellés en infobulle

## Notes (3)

### L'anneau de focus est rogné en bord de liste et dans la barre latérale (le focus reste visible)
`H-001` · IN-02 Focus ring removed or too faint · **seen**
- Where: desktop · barre latérale, première et dernière ligne d'appareil, lignes du dialogue Thème
- Expected: un anneau entier ; WCAG 2.4.7 reste respecté (haut et bas de l'anneau à 7,61:1)
- Evidence: `verifier-apres/focus/crop-nav-envoyer-dark.png`, `verifier-apres/focus/crop-device1-dark.png`
- Fix: ajouter 4 à 6 dp de marge intérieure aux listes (contentPadding) et à la barre latérale

### Quatre graisses de police utilisées (400, 500, 600, 700)
`M-MS02-0006` · MS-02 Type scale drift · **measured**
- Where: desktop · tous les écrans
- Measured: 400, 500, 600 et 700, dont 500 et 600 côte à côte ; 7 tailles (12 à 36 sp)
- Expected: trois graisses au plus : une pratique, pas une règle
- Evidence: `probes/`
- Fix: réduire à 400 / 600 / 700 lors de la refonte typographique (direction « Signal »)

### Message du scanner de QR code traduit dans le code, mais pas revu sur l'appareil
`H-002` · ST-16 No loading, empty, error or offline state · **inferred** · unverified
- Where: mobile · premier scan
- Expected: le message en français s'affiche quand le module de Google n'est pas encore installé
- Fix: à vérifier sur un téléphone où le lecteur n'a jamais servi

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
| `/mobile-envoyer|411x844|dark` | done | probes/mobile-envoyer-411-dark.json, probes/mobile-envoyer-411x914-dark.json, shots/mobile-envoyer-411-dark.png |
| `/mobile-envoyer|411x844|light` | done | probes/mobile-envoyer-411-light.json, probes/mobile-envoyer-411x914-light.json, shots/mobile-envoyer-411-light.png |
| `/mobile-envoyer|820x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|820x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1040x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1040x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1440x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-envoyer|1440x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|411x844|dark` | done | probes/mobile-recevoir-411x914-dark.json, shots/mobile-recevoir-411-dark-s1.png, shots/mobile-recevoir-411-dark.png |
| `/mobile-recevoir|411x844|light` | done | probes/mobile-recevoir-411x914-light.json, shots/mobile-recevoir-411-light-s1.png, shots/mobile-recevoir-411-light.png |
| `/mobile-recevoir|820x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|820x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1040x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1040x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1440x900|dark` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-recevoir|1440x900|light` | skipped | écran de téléphone : tablette et grandes largeurs non testées (seul un émulateur téléphone de 411 dp a servi) |
| `/mobile-historique|411x844|dark` | done | probes/mobile-historique-411x914-dark.json, shots/mobile-historique-411x914-dark.png, shots/stress-texte200-mobile-historique.png |
| `/mobile-historique|411x844|light` | done | probes/mobile-historique-411x914-light.json, shots/mobile-historique-411x914-light.png, verifier-apres/mobile/verif2-historique-light.png |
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


## Avant et après correction

La première revue (rapport complet dans `avant/REPORT.md`) a trouvé **14 erreurs**, toutes confirmées par un vérificateur indépendant. Un second vérificateur, après correction, les a toutes re-mesurées : **14 corrigées**, sans régression due aux nouvelles couleurs (preuves dans `verifier-apres/`). Il a aussi signalé 3 défauts plus anciens, corrigés ensuite et re-mesurés ici :

| Défaut | Avant | Après |
|---|---|---|
| Boutons pleins du thème sombre | 3,68:1 | 8,33:1 |
| Texte d'accent sur surfaces et dialogues sombres | 3,03 à 3,98:1 | 5,20 à 8,71:1 |
| Boutons des dialogues du thème clair | 4,19 à 4,39:1 | 5,44 à 5,69:1 |
| Warm Amber / Sunset Glow (Android) | 1,53 à 3,87:1 | 4,87 à 8,51:1 |
| Anneau de focus clavier (desktop) | 1,12 à 1,34:1 | 5,20 à 8,71:1 |
| Interrupteur du portail | sans nom | « Portail web », état annoncé |
| Interrupteur désactivé, thèmes clairs | 2,45:1 | 6,15:1 (desktop), 7,58:1 (Android) |
| Erreur de saisie de l'adresse IP | couleur seule, 4,03:1 | message écrit, 5,25 à 5,87:1 |
| Texte à 200 % | contrôles perdus, mots cassés | rien de perdu, tout défile |

## Méthode et limites (app native)

- **Desktop** : rendu hors écran de l'interface réelle avec de vraies instances de l'app ; mesures lues dans l'arbre d'accessibilité Compose ; contraste mesuré dans les pixels ; parcours au clavier avec mesure de l'anneau de focus. Outil : `outils/DesignReviewProbe.kt.txt`.
- **Mobile** : émulateur Android (densité forcée à 460), captures et arbre d'accessibilité via uiautomator, contraste mesuré dans les pixels. Outil : `outils/mobile_probe.py`.
- **Deux vérifications indépendantes** : un agent neuf avant correction (`verifier/`), un autre après (`verifier-apres/`).
- **Pas vérifié** : vrais appareils, lecteurs d'écran réels (Narrator, TalkBack) au-delà des noms exposés, contraste élevé de Windows, survol, tablette.
- **Aucun design system** (`opendesigner/`) : la revue juge les seuils d'accessibilité et la cohérence de l'app avec elle-même.
