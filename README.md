# BM-Tube v2.0

Application Android personnelle pour regarder et écouter tes vidéos en arrière-plan, écran éteint et sans publicité.

## Nouveautés de la version 2.0
- **4 onglets épurés** : *Accueil*, *Abonnements*, *Hors-ligne* et *Vous* (l'onglet *Courts* vide a été retiré).
- **Synchronisation complète avec l'écran verrouillé et Bluetooth** (`Player.Listener` connecté au service Media3).
- **Bascule instantanée Audio ↔ Vidéo sans repartir à 00:00** (garde ta position exacte en cours).
- **Lecture automatique des vidéos suivantes** (*À suivre*) pour continuer l'écoute écran éteint.
- **Vrai bouton Retour Android** qui réduit le lecteur en mini-lecteur au lieu de fermer l'application.
- **Mode mini-fenêtre flottante (PiP)** quand tu appuies sur le bouton *Accueil* pendant une vidéo.
- **Vrais abonnements locaux avec liste des vidéos de chaque chaîne**.
- **Vrai téléchargement audio hors-ligne** (lisible directement depuis *Hors-ligne*, même sans Internet).
- **Minuteur de veille** (15 / 30 / 60 min) et interrupteur **Écoute écran éteint** réellement actif.
- **Demande propre de permission Notifications** sur Android 13+ et raccourci **Batterie non restreinte**.
- **Module vidéo à jour (`v0.27.1`)** + vérification mensuelle automatique sur GitHub.

## Déploiement sur GitHub
1. Remplace les fichiers de ton dépôt `BM-Tube` par le contenu de ce dossier (ne touche pas à tes 4 secrets GitHub déjà enregistrés !).
2. Vérifie que `.gitignore` et `.github/workflows/` sont bien présents (l'import web GitHub ignore parfois les dossiers commençant par `.`).
3. Ouvre l'onglet **Actions → Build BM-Tube APK** : la compilation démarre automatiquement.
4. Télécharge `BM-Tube.apk` et installe-le **par-dessus** la version précédente (même clé de signature).
