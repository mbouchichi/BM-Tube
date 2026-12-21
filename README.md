# BM-Tube v4.0

Application Android inspirée de **YouTube Music** combinée à **toute la bibliothèque YouTube** et aux fonctions avancées de **téléchargement multi-formats / résolutions**.

## Nouveautés BM-Tube v4.0

- **Expérience YouTube Music complète** : 14 ambiances (*Podcasts*, *Énergie*, *Bonne humeur*, *Détente*, *Sport*, *Pour la route*, *Fête*, *Concentration*, *Romance*, *Triste*, *Sommeil*, *Concerts*, *Tendances Maroc*), sélecteur **Chanson | Vidéo** instantané, **Aléatoire**, **Précédent**, **Suivant** et **Répéter** reliés à l'écran verrouillé et au Bluetooth.
- **Sélecteur de résolution en direct** : menu déroulant dans le lecteur (`1080p`, `720p`, `480p`, `360p`, `240p`, `144p`, `Audio seul`, `Auto`).
- **Téléchargement complet Audio / MP3 / Vidéo HD / Sous-titres** (via `FFmpegKit 16KB`) :
  - **Audio** : formats natifs (`M4A` / `OPUS`) + conversion **MP3 `160 / 256 / 320 kbps`**.
  - **Vidéo** : `144p` jusqu'à **`480p / 720p / 1080p HD`** avec fusion audio + vidéo sans ré-encodage (`-c copy`).
  - **Sous-titres** : téléchargement direct (`.vtt` / `.srt`) selon les langues disponibles.
- **Infos YouTube complètes sous chaque vidéo** : avatar de chaîne, titre complet, nom de la chaîne, nombre de vues, date de publication et durée.
- **Compilation R8 corrigée** : règles `-dontwarn jdk.dynalink.**` et `com.arthenica.ffmpegkit.**` déjà incluses dans `app/proguard-rules.pro`.

## Déploiement sur GitHub

Dépose tout le contenu de ce ZIP dans `mbouchichi/BM-Tube` en gardant `.gitignore`, `.github/workflows/` et tes 4 secrets existants.
