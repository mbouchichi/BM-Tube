# BM-Tube

Application Android personnelle pour regarder et écouter tes vidéos en arrière-plan, écran éteint et sans publicité, avec une interface sombre inspirée de YouTube.

## Ce que contient ce dépôt
- **Interface Android moderne** (Jetpack Compose sombre) avec les 5 onglets : *Accueil*, *Courts*, *Abonnements*, *Hors-ligne* et *Vous*.
- **Bascule Audio / Vidéo dynamique** : l'icône passe automatiquement du casque vert (audio seul) à la caméra bleue (vidéo).
- **Lecture écran éteint / arrière-plan** via `PlaybackService` (AndroidX Media3 + notification sur l'écran verrouillé).
- **Icône BM-Tube validée** déjà intégrée à toutes les tailles Android (`mdpi` à `xxxhdpi` + icône adaptative + source `assets/ic_bm_tube_512.png`).
- **Compilation automatique sur GitHub** (`.github/workflows/build-apk.yml`) : aucun Android Studio requis sur ton PC.
- **Vérification mensuelle automatique** (`.github/workflows/check-extractor-update.yml`) : le 1er de chaque mois, GitHub vérifie si une nouvelle version du module vidéo est sortie et ouvre une Pull Request prête à fusionner.

## 1. Mettre le projet sur GitHub
1. Crée un nouveau dépôt privé (ou public) sur [github.com](https://github.com) nommé `BM-Tube`.
2. Décompresse ce ZIP et envoie **tout le contenu** du dossier à la racine du dépôt (y compris le dossier caché `.github/`).

## 2. Compiler et récupérer l'APK
1. Une fois les fichiers envoyés, ouvre l'onglet **Actions** de ton dépôt GitHub.
2. Le workflow **Build BM-Tube APK** démarre tout seul (ou lance-le manuellement avec **Run workflow**).
3. Quand c'est vert, clique sur l'exécution puis télécharge **BM-Tube-APK** tout en bas.
4. Transfère `BM-Tube.apk` sur ton téléphone et installe-le.

> **Important sur Android** : après l'installation, va dans *Paramètres → Applications → BM-Tube → Batterie* et choisis **Non restreinte** pour que le son ne s'arrête jamais écran éteint.

## 3. Mise à jour mensuelle automatique
- Le 1er de chaque mois à 08:00 UTC, GitHub vérifie automatiquement si une nouvelle version du module vidéo (`NewPipeExtractor`) est disponible.
- Si oui, une **Pull Request** s'ouvre dans l'onglet **Pull requests**. Clique simplement sur **Merge pull request** : un nouvel APK est compilé dans la foulée.
- Tu peux aussi lancer cette vérification à tout moment depuis **Actions → Vérification mensuelle du module vidéo → Run workflow**.

## 4. Signature fixe pour les futures mises à jour (optionnel mais conseillé)
Sans clé personnalisée, GitHub signe l'APK avec une clé de test (suffisant pour tester). Pour installer chaque future mise à jour **par-dessus** l'ancienne sans perdre tes abonnements locaux, ajoute ces 4 secrets dans *Settings → Secrets and variables → Actions* :
- `KEYSTORE_BASE64` : ton fichier `.jks` encodé en base64
- `KEYSTORE_PASSWORD` : mot de passe du keystore
- `KEY_ALIAS` : alias de la clé
- `KEY_PASSWORD` : mot de passe de la clé

## 5. Créer une Release avec APK téléchargeable
Crée un tag Git du type `v1.0.0` (ex. depuis GitHub ou Git) : le workflow publiera automatiquement `BM-Tube.apk` dans l'onglet **Releases**.
