# Plan : un seul cœur commun (phase 3)

**Objectif.** Remplacer les deux copies Java du transfert (Android et Windows) par **une seule
implémentation Kotlin dans `commonMain`**, compilée aussi pour l'iPhone, avec le protocole v2.
Chaque étape compile, garde Android et Windows fonctionnels, passe tous les tests, et fait l'objet
d'un commit séparé.

**Bibliothèques** (versions vérifiées en décembre 2026)

| Bibliothèque | Version | Rôle |
|---|---|---|
| ktor-network | 3.6.2 | sockets TCP sur Android, JVM et iOS |
| cryptography-kotlin | 0.6.0 | Ed25519, X25519, HKDF, AES-GCM, SHA-256 (JDK sur JVM, CryptoKit sur iOS) |
| kotlinx-io | 0.9.3 | lecture et écriture de fichiers en flux |
| kotlinx-coroutines | 1.11.0 | concurrence, annulation, délais |
| BouncyCastle | 1.83 | Ed25519/X25519 sur les Android anciens (minSdk 24) |

**Décisions**

- **Protocole v2 (« SS03ˮ) sans compatibilité v1.** Seuls tes propres appareils utilisent la v1.
  Le point où brancher un repli v1 est documenté au cas où (lecture de la signature `SS02`/`SS03`).
- Pendant la bascule (étapes E2→E3), Windows et Android ne se parlent plus : ces deux commits
  se font à la suite, sans distribuer de version entre les deux.
- Les envois depuis le portail web suivent le comportement du desktop (flux séparé, pas
  `activeTransfer`) : petite carte à ajouter dans l'interface Android.

---

## Protocole v2 en bref (spec complète : `docs/protocol-v2.md`, étape C)

- Clé d'identité **Ed25519** par appareil (pour les « appareils de confiance » plus tard),
  clé éphémère **X25519** par transfert, avec **engagement** avant révélation (le code à 6 chiffres
  reste résistant à une attaque de l'intermédiaire).
- Code à 6 chiffres dérivé du transcript haché (noms, version, capacités, clés, nonces).
- **HKDF-SHA256** → une clé AES-256-GCM par sens + un identifiant de session.
- Trames chiffrées `type ‖ longueur` (bornée avant toute allocation), nonce = compteur,
  AAD = session ‖ type ‖ compteur : réordonner, rejouer ou supprimer une trame la fait échouer.
- Ordre : DÉCISION (destinataire) → AUTH (émetteur, après confirmation du code) → META → DATA… → END
  → **RESULT** (l'émetteur n'annonce le succès qu'après l'accusé du destinataire), CANCEL possible.
- Vecteurs de test déterministes, partagés par toutes les plateformes.

---

## Étapes

Vérification à la fin de **chaque** étape :

```
gradlew :sharedapp:desktopTest :sharedapp:testDebugUnitTest :app:testDebugUnitTest :sharedapp:compileKotlinIosSimulatorArm64 :app:assembleRelease :desktopapp:createDistributable
```

et, à partir de l'étape E, un vrai transfert Android ↔ Windows.

| Étape | Contenu | Livrable |
|---|---|---|
| **A** | Dépendances, `commonTest`, test de fumée crypto (vecteurs RFC officiels), tests iOS sur le simulateur dans la CI | La crypto marche sur JVM, Android et iPhone |
| **B** | Utilitaires en Kotlin pur : octets, noms de fichiers, code à 6 chiffres, lien de connexion (sans `java.net`) | `ConnectionLink` passe dans `commonMain` |
| **C** | Protocole v2 sur un canal abstrait + spec + vecteurs ; tests de sécurité portés (en mémoire, donc aussi sur iPhone) | Protocole testé, pas encore branché |
| **D** | Moteur de transfert commun (serveur + client) sur ktor-network, approbation par coroutines, progression | Les 7 scénarios P2P passent en commun |
| **E** | Contrôleur commun (machine d'états), identité persistante ; bascule Windows (E2), puis Android (E3), suppression de l'ancien code (E4) | **Une seule implémentation** |
| **F** | Portail web porté en commun sur ktor-network, mêmes protections ; ses 13 tests de sécurité portés | Portail disponible pour l'iPhone |
| **G** | Découverte : interface commune, liste d'appareils dédupliquée, TXT `proto=3` + empreinte | Prêt pour les appareils de confiance |
| **H** | CI : tests Android et desktop sur Linux et Windows à chaque push | Filet de sécurité automatique |

### Fichiers principaux

- Nouveau : `sharedapp/src/commonMain/kotlin/com/aistudio/seamlessshare/core/`
  (`util/`, `text/`, `crypto/`, `protocol/`, `transfer/`, `controller/`, `settings/`, `portal/`, `discovery/`).
- Modifiés puis allégés : `DesktopTransferViewModel.kt`, `app/.../TransferViewModel.kt`,
  `app/.../TransferService.kt`, `sharedapp/build.gradle.kts`, `gradle/libs.versions.toml`.
- Supprimés à la fin : `TransferProtocol.kt`, `CryptoUtils.kt`, `TransferServer.kt`, `TransferClient.kt`,
  `DesktopTransferServer.kt`, `DesktopTransferClient.kt`, l'ancien `WebPortalServer.kt`.

### Interfaces que chaque plateforme fournit

```kotlin
interface TransferSource { val displayName: String; val size: Long; suspend fun open(): RawSource; suspend fun release() {} }
interface ReceiveStorage { suspend fun create(sanitizedName: String, size: Long): IncomingFile }
fun interface ClipboardSink { suspend fun setText(text: String) }
interface KeyValueStore { fun getString(k: String): String?; fun putString(k: String, v: String); fun remove(k: String) }
interface DeviceDiscovery { val devices: StateFlow<List<DiscoveryDevice>>; fun start(); fun stop(); fun advertise(name: String, port: Int) }
```

Restent propres à chaque plateforme : compression des dossiers en `.zip`, presse-papiers,
découverte (NSD, JmDNS, Bonjour), stockage de la clé d'identité, service Android et notifications.

---

## Points délicats

- **Gros fichiers :** jamais chargés en mémoire, lecture par blocs de 64 Kio.
- **Délais :** chaque lecture dans `withTimeout`, sockets fermées dans `finally` même en cas d'annulation.
- **Android ancien (API 24) :** Ed25519/X25519 via BouncyCastle + règles R8 ; seul un APK *release*
  sur un vrai téléphone prouve que ça marche (les tests Robolectric utilisent la crypto du PC).
- **Windows :** le runtime embarqué doit inclure `jdk.crypto.ec`.
- **iPhone :** édition de liens CryptoKit à vérifier dès l'étape A sur les Mac de GitHub.
- **Clé d'identité :** Préférences sur Windows, dossier exclu de la sauvegarde sur Android
  (`allowBackup=true` aujourd'hui), Trousseau sur iPhone plus tard.
- **Tests :** dossiers et préférences injectés (fin de la modification de `user.home`),
  port `127.0.0.1:0`, délais raccourcis, vrais dispatchers pour les sockets.

## Nettoyage au passage

Code mort supprimé : `multiTransferState`, `recentPeers`, `trustProvider` (jamais appelé),
base Room inutilisée dans `app`, module abandonné `androidapp/`.
