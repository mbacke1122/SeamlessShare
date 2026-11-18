# Installer Seamless Share sur iPhone (sans Mac)

L'app iPhone est compilée par les Mac de GitHub (GitHub Actions), puis envoyée sur **TestFlight**,
l'app de test d'Apple. Tu l'installes ensuite sur ton iPhone depuis TestFlight. Tout se fait depuis
Windows et l'iPhone.

Coût : **99 $ par an** (Apple Developer Program). GitHub est gratuit.

---

## 1. S'inscrire à l'Apple Developer Program (une fois)

1. Va sur <https://developer.apple.com/programs/enroll/> et connecte-toi avec ton identifiant Apple.
2. Choisis l'inscription **Individuelle** et paie les 99 $.
3. L'activation prend de quelques heures à 2 jours. Tu reçois un e-mail de confirmation.
4. Note ton **Team ID** : <https://developer.apple.com/account> › **Membership details** (10 caractères, ex. `AB12CD34EF`).

## 2. Déclarer l'identifiant de l'app (une fois)

1. <https://developer.apple.com/account/resources/identifiers/list> › bouton **+** › **App IDs** › **App**.
2. Description : `Seamless Share`. Bundle ID : **Explicit** › `com.aistudio.seamlessshare`.
3. Aucune option à cocher pour l'instant › **Continue** › **Register**.

## 3. Créer l'app dans App Store Connect (une fois)

1. <https://appstoreconnect.apple.com/apps> › **+** › **Nouvelle app**.
2. Plateforme **iOS**, nom **Seamless Share** (s'il est pris, ajoute un mot, ex. « Seamless Share Fichiers »),
   langue **Français**, identifiant de lot `com.aistudio.seamlessshare`, SKU `seamlessshare`.
3. Accès **Accès complet** › **Créer**.

## 4. Créer une clé d'API App Store Connect (une fois)

Elle permet à GitHub de signer et d'envoyer l'app à ta place, sans certificat à gérer.

1. <https://appstoreconnect.apple.com/access/integrations/api> › onglet **Clés d'équipe** ›
   **Générer une clé d'API** (la première fois, accepte les conditions).
2. Nom : `GitHub Actions`, accès : **Admin** (nécessaire pour que les certificats soient gérés par Apple).
3. Télécharge le fichier `AuthKey_XXXXXXXXXX.p8`. **Il ne se télécharge qu'une fois** : garde-le en lieu sûr.
4. Note l'**ID de la clé** (10 caractères) et l'**Issuer ID** (affiché en haut de la page, format UUID).

## 5. Ajouter les secrets dans GitHub (une fois)

Dans le dépôt GitHub : **Settings › Secrets and variables › Actions › New repository secret**.

| Nom du secret | Valeur |
|---|---|
| `APPLE_TEAM_ID` | ton Team ID (étape 1) |
| `ASC_KEY_ID` | l'ID de la clé (étape 4) |
| `ASC_ISSUER_ID` | l'Issuer ID (étape 4) |
| `ASC_KEY_P8` | tout le contenu du fichier `.p8`, ouvert dans le Bloc-notes, de `-----BEGIN PRIVATE KEY-----` à `-----END PRIVATE KEY-----` inclus |

Ces secrets ne sont jamais visibles, même dans les journaux de build.

## 6. Lancer une build

- **À chaque push** sur `main` ou une branche `feat/...`, GitHub vérifie que l'app iPhone compile
  (build pour le simulateur, sans signature). Rien n'est envoyé à Apple.
- **Pour l'envoyer sur ton iPhone** : onglet **Actions** › **iPhone** › **Run workflow** › laisse
  « Envoyer la build sur TestFlight » coché › **Run workflow**.

La build dure environ 15 à 25 minutes. Apple la traite ensuite 5 à 30 minutes avant qu'elle
apparaisse dans TestFlight.

## 7. Installer sur l'iPhone

1. Dans App Store Connect › ton app › **TestFlight** › **Testeurs internes** › crée un groupe et ajoute-toi
   (ton propre identifiant Apple).
2. Sur l'iPhone, installe **TestFlight** depuis l'App Store.
3. Ouvre l'invitation reçue par e-mail (ou TestFlight directement) › **Installer**.

Chaque nouvelle build lancée depuis GitHub apparaît dans TestFlight et se met à jour en un geste.

---

## Ce que fait la version de test (phase 0)

- Recherche les appareils Seamless Share (Android, Windows) sur le Wi-Fi et les affiche sur le radar.
- Au premier lancement, iOS demande l'accès au **réseau local** : réponds **Autoriser**.
  Si tu as refusé : Réglages › Confidentialité et sécurité › Réseau local › Seamless Share.
- L'envoi et la réception de fichiers arriveront dans les versions suivantes (phase 3 et 4 du plan).

À vérifier pendant le test :

- [ ] La demande d'accès au réseau local s'affiche, avec le texte en français.
- [ ] Le PC Windows et le téléphone Android apparaissent sur le radar, avec la bonne icône.
- [ ] Ils disparaissent quand on ferme l'app sur l'autre appareil, et reviennent quand on la rouvre.
- [ ] Polices, couleurs et thème (clair ou sombre selon l'iPhone) identiques aux autres versions.

## En cas d'échec de la build

- **« No profiles for 'com.aistudio.seamlessshare' » ou erreur de certificat** : vérifie que la clé
  d'API a bien l'accès **Admin** et que l'App ID de l'étape 2 existe.
- **« Secret ASC_KEY_P8 manquant »** : l'étape 5 n'est pas faite (ou le nom du secret a une faute).
- **Erreur dans la phase « Compiler le code Kotlin »** : erreur dans le code commun ; le journal
  indique le fichier et la ligne.
- **« No such module 'SharedApp' »** : le framework Kotlin n'a pas été produit ; regarder l'erreur
  Gradle juste au-dessus dans le journal.
