# BM-Tube v3.1

Application Android personnelle pour regarder et écouter tes vidéos et musiques en arrière-plan, écran éteint et sans publicité.

## Nouveautés & corrections de la version 3.1

- **Contrôles Précédent / Suivant fiables partout** : `PlaybackService.kt` expose désormais les boutons *Précédent* et *Suivant* sur l'écran verrouillé et les écouteurs Bluetooth, avec enchaînement automatique dans les playlists, les titres hors-ligne et les recommandations.
- **Partage direct depuis YouTube** : partage n'importe quel lien `youtube.com` / `youtu.be` / `music.youtube.com` vers BM-Tube (`ACTION_SEND` & `ACTION_VIEW`).
- **Téléchargements audio fiables** : sélection prioritaire des flux `m4a`/`mp4`, détection réelle de l'extension (`m4a`/`webm`) et en-tête `User-Agent` transmis à `DownloadManager`.
- **Projet allégé & R8 activé** : suppression de `assets/ic_bm_tube_512.png` (306 Ko inutilisés), suppression des options Gradle obsolètes, activation de `isMinifyEnabled = true` et `isShrinkResources = true` avec règles ProGuard adaptées à `NewPipeExtractor`.
- **Interface épurée** : badge de version déplacé dans *Vous*, libellés sans jargon technique et gestion fluide de l'audio/vidéo en conservant la position exacte.

## Compilation automatique sur GitHub

1. Dépose **l'ensemble des fichiers** de ce projet dans ton dépôt `mbouchichi/BM-Tube`.
2. Conserve `.gitignore`, les deux workflows dans `.github/workflows/` et tes **4 secrets existants** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
3. Récupère `BM-Tube.apk` dans l'onglet **Actions** → dernier run → **Artifacts** (`BM-Tube-APK`).
