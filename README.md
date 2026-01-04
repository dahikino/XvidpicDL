# MediaDL - Multi-Platform Media Downloader

Application Android pour télécharger des vidéos et images depuis **Twitter/X**, **TikTok** et **Instagram**.

## 📱 Fonctionnalités

- ✅ **Support multi-plateforme** : Twitter/X, TikTok, Instagram
- ✅ **Téléchargement d'images ET vidéos** pour Twitter/X
- ✅ **Meilleure qualité disponible** pour les vidéos
- ✅ **Interface moderne** avec Material Design 3
- ✅ **Click-to-play** : Ouvre les fichiers téléchargés directement
- ✅ **Détection automatique** de la plateforme depuis l'URL
- ✅ **Sauvegarde dans la galerie** Android
- ✅ **Partage d'URL** depuis d'autres applications

## 🎬 Plateformes supportées

| Plateforme | Vidéos | Images | GIFs | Extracteur |
|-----------|--------|--------|------|------------|
| Twitter/X | ✅ | ✅ | ✅ | fxtwitter API |
| TikTok | ✅ | ❌ | ❌ | yt-dlp |
| Instagram | ✅ | ✅ | ❌ | yt-dlp |

## 🏗️ Architecture de l'application

L'application suit une **architecture Clean Architecture / MVVM** avec séparation des responsabilités :

```
app/src/main/java/com/dl/xvidpicdl/
│
├── 📱 MainActivity.kt                    # Point d'entrée de l'app
├── 🚀 XvidpicDLApplication.kt           # Application class
│
├── 📊 data/                              # Couche DATA
│   ├── api/                              # APIs externes
│   │   ├── CobaltApi.kt                 # Interface Twitter API
│   │   └── NetworkModule.kt             # Configuration Retrofit + OkHttp
│   └── repository/
│       └── MediaRepository.kt           # Repository pattern - logique d'extraction
│
├── 🎯 domain/                            # Couche DOMAIN (Modèles métier)
│   └── model/
│       └── MediaInfo.kt                 # Models de données
│
├── 🎨 ui/                                # Couche PRESENTATION (UI)
│   ├── MainScreen.kt                    # UI Jetpack Compose
│   ├── MainViewModel.kt                 # ViewModel MVVM
│   └── theme/                           # Thème Material Design
│
└── 🛠️ util/                              # Utilitaires
    ├── DownloadManager.kt               # Gestion des téléchargements
    ├── FxTwitterExtractor.kt            # Extraction Twitter via fxtwitter API
    ├── YtDlpExtractor.kt                # Extraction TikTok/Instagram via yt-dlp
    ├── YoutubeDLInitializer.kt          # Initialisation de yt-dlp
    └── PlatformDetector.kt              # Détection de plateforme
```

## 📝 Description détaillée des composants

### 🚀 Point d'entrée

#### **MainActivity.kt**
Point d'entrée de l'application Android qui :
- Configure l'interface Jetpack Compose
- Gère le partage d'URL depuis d'autres applications (Intent.ACTION_SEND)
- Gère les permissions de stockage

#### **XvidpicDLApplication.kt**
Classe Application singleton pour l'initialisation globale de l'app.

---

### 📊 Couche DATA (Sources de données)

#### **data/api/NetworkModule.kt**
Configuration réseau centralisée :
- **Fournit** :
  - `downloadClient` : OkHttpClient pour télécharger les fichiers
  - Configuration Retrofit pour les APIs
- **Configuration** :
  - Timeouts : 30s connect, 300s read, 60s write
  - Logging des requêtes HTTP
  - Base URL fxtwitter API

#### **data/repository/MediaRepository.kt**
Repository pattern - Point central pour l'extraction des médias :
- Détecte la plateforme via `PlatformDetector`
- Route vers le bon extracteur (FxTwitter ou yt-dlp)
- Transforme les données brutes en modèles UI (`MediaItem`)
- Génère des noms de fichiers uniques avec timestamp

**Logique de sélection** :
```
URL → PlatformDetector.detectPlatform()
     ↓
     Twitter/X? → FxTwitterExtractor
     TikTok/Instagram? → YtDlpExtractor
     ↓
     Result<List<MediaItem>>
```

---

### 🎯 Couche DOMAIN (Modèles métier)

#### **domain/model/MediaInfo.kt**
Contient tous les modèles de données :

**1. FxTwitterResponse** - Réponse de l'API fxtwitter
```kotlin
data class FxTwitterResponse(
    val code: Int?,
    val message: String?,
    val tweet: FxTweet?
)
```

**2. MediaItem** - Modèle principal pour l'UI
```kotlin
data class MediaItem(
    val id: String,
    val url: String,              // URL source
    val downloadUrl: String,      // URL de téléchargement direct
    val type: MediaType,          // VIDEO, IMAGE, GIF
    val filename: String,
    val status: DownloadStatus,   // PENDING, DOWNLOADING, COMPLETED, FAILED
    val resolution: String,       // "1920x1080"
    val qualityLabel: String,     // "1080p", "4K"
    val fileUri: String?          // URI du fichier téléchargé
)
```

**3. Enums**
- `MediaType` : VIDEO, IMAGE, GIF
- `DownloadStatus` : PENDING, DOWNLOADING, COMPLETED, FAILED

---

### 🎨 Couche PRESENTATION (UI)

#### **ui/MainViewModel.kt**
ViewModel MVVM gérant la logique métier UI :

**Responsabilités** :
- Gère l'état UI via `StateFlow<MainUiState>`
- Orchestre extraction + téléchargement
- Validation des URLs
- Gestion des erreurs et succès

**Flow de données** :
```
User Input (URL)
    ↓
updateUrl() → Détection de plateforme
    ↓
extractAndDownload() → Extraction via Repository
    ↓
downloadAllMedia() → Téléchargement parallèle
    ↓
Update UI State → MainScreen observe les changements
```

**État UI** :
```kotlin
data class MainUiState(
    val url: String,
    val isLoading: Boolean,
    val error: String?,
    val mediaItems: List<MediaItem>,
    val downloadedCount: Int,
    val showSuccess: Boolean,
    val detectedPlatform: Platform
)
```

#### **ui/MainScreen.kt**
Interface utilisateur en Jetpack Compose :

**Composables principaux** :

1. **MainScreen**
   - Champ de saisie URL avec icônes de plateforme (𝕏, 🎵, 📷)
   - Bouton télécharger avec indicateur de chargement
   - Liste déroulante des médias (LazyColumn)
   - Snackbar pour messages d'erreur/succès

2. **MediaItemCard**
   - Affiche un média individuel avec icône selon le type
   - Barre de progression pendant téléchargement
   - Affichage de la qualité vidéo (1080p, 4K, etc.)
   - Click-to-play pour ouvrir le fichier

---

### 🛠️ Couche UTILS (Utilitaires)

#### **util/PlatformDetector.kt**
Détection de plateforme depuis l'URL :
- **Détecte** : Twitter/X, TikTok, Instagram
- **Valide** : Format des URLs
- **Fournit** : Exemples d'URLs pour chaque plateforme

```kotlin
Platform.TWITTER  // twitter.com, x.com
Platform.TIKTOK   // tiktok.com, vm.tiktok.com
Platform.INSTAGRAM // instagram.com
```

#### **util/FxTwitterExtractor.kt**
Extraction pour Twitter/X via l'API fxtwitter :

**Avantages** :
- ✅ Support images ET vidéos
- ✅ Pas besoin d'authentification Twitter
- ✅ Meilleure qualité vidéo disponible
- ✅ Support des posts multi-images

**Fonctionnement** :
```
URL Twitter → Extrait tweet ID
    ↓
GET https://api.fxtwitter.com/status/{tweetId}
    ↓
Parse JSON → FxTwitterResponse
    ↓
Priorité 1: media.videos[] (meilleure qualité vidéo)
Priorité 2: media.photos[] (haute résolution)
Fallback: media.all[]
    ↓
YtDlpResult (SingleMedia ou MultipleMedia)
```

#### **util/YtDlpExtractor.kt**
Extraction pour TikTok/Instagram via yt-dlp :

**Fonctionnement** :
```
URL TikTok/Instagram
    ↓
YoutubeDLRequest(url) avec options:
    - --dump-json (métadonnées seulement)
    - Pas de téléchargement immédiat
    ↓
Parse JSON → Détecte type (VIDEO/IMAGE/GIF)
    ↓
YtDlpResult avec URL de téléchargement
```

**Support** :
- Détection par extension (mp4, webm, jpg, gif)
- Détection par codec (vcodec, acodec)
- Posts multi-médias (entries[])

#### **util/YoutubeDLInitializer.kt**
Initialisation lazy de yt-dlp :
- Initialise yt-dlp **une seule fois** (pattern singleton)
- Évite les initialisations multiples coûteuses
- Gère les erreurs d'initialisation

#### **util/DownloadManager.kt**
Gestion des téléchargements et sauvegarde :

**Flow de téléchargement** :
```
MediaItem
    ↓
emit(DOWNLOADING) → Notification UI
    ↓
OkHttp Request → Télécharge bytes
    ↓
Android 10+ : MediaStore API
Android <10  : Legacy file storage
    ↓
Sauvegarde dans galerie:
    - Vidéos: /Movies/XvidpicDL/
    - Images: /Pictures/XvidpicDL/
    ↓
emit(COMPLETED) avec fileUri
```

**Fonctionnalités** :
- Gestion des permissions MediaStore
- Progression du téléchargement
- Gestion des erreurs réseau
- Support Android 10+ (Scoped Storage)

---

## 🔄 Flux de données complet

```
1. 👤 USER entre une URL
       ↓
2. MainViewModel.updateUrl()
   → PlatformDetector.detectPlatform()
   → Affiche l'icône de plateforme
       ↓
3. 👤 USER clique "Télécharger"
       ↓
4. MainViewModel.extractAndDownload()
   → Validation de l'URL
       ↓
5. MediaRepository.extractMediaInfo()
   ├─ 🐦 Twitter/X → FxTwitterExtractor
   │    ↓
   │  API fxtwitter → JSON → List<MediaItem>
   │
   └─ 🎵📷 TikTok/Instagram → YtDlpExtractor
        ↓
      yt-dlp → JSON → List<MediaItem>
       ↓
6. MainViewModel.downloadAllMedia()
   → Lance téléchargements en parallèle
       ↓
7. DownloadManager.downloadMedia() (pour chaque média)
   ├─ Télécharge bytes via OkHttp
   ├─ Sauvegarde dans galerie Android
   └─ Retourne file URI
       ↓
8. 🔄 UI mise à jour en temps réel (StateFlow)
   → MainScreen affiche progression
       ↓
9. 👤 USER clique sur média téléchargé
       ↓
10. MainViewModel.openMediaFile()
    → Intent.ACTION_VIEW
    → Ouvre dans l'app par défaut (Gallery, Video Player)
```

---

## 🎯 Design Patterns utilisés

1. **MVVM** (Model-View-ViewModel)
   - Séparation claire entre UI et logique métier
   - UI réactive via StateFlow

2. **Repository Pattern**
   - Abstraction de la source de données
   - Point central pour l'accès aux données

3. **Strategy Pattern**
   - Sélection dynamique de l'extracteur selon la plateforme
   - `FxTwitterExtractor` vs `YtDlpExtractor`

4. **Observer Pattern**
   - StateFlow pour UI réactive
   - Flow pour progression de téléchargement

5. **Singleton Pattern**
   - `NetworkModule` : Configuration réseau unique
   - `YoutubeDLInitializer` : Initialisation unique de yt-dlp

6. **Dependency Injection manuelle**
   - Context Android passé aux classes utilitaires

---

## 🛠️ Technologies utilisées

### Android
- **Language** : Kotlin
- **UI** : Jetpack Compose + Material Design 3
- **Architecture** : MVVM + Clean Architecture
- **Async** : Kotlin Coroutines + Flow
- **Network** : Retrofit + OkHttp
- **Serialization** : kotlinx.serialization

### Extraction de médias
- **Twitter/X** : [fxtwitter API](https://github.com/FixTweet/FxTwitter)
- **TikTok/Instagram** : [yt-dlp](https://github.com/yt-dlp/yt-dlp) via [youtubedl-android](https://github.com/yausername/youtubedl-android)

### Build
- **Build System** : Gradle (Kotlin DSL)
- **Min SDK** : 24 (Android 7.0)
- **Target SDK** : 34 (Android 14)
- **JDK** : 17

---

## 📦 Structure des dépendances

### Principales bibliothèques

```gradle
// UI
androidx.compose
androidx.material3

// Network
com.squareup.retrofit2
com.squareup.okhttp3

// Serialization
org.jetbrains.kotlinx:kotlinx-serialization-json

// Media Extraction
youtubedl-android:0.18.1 (compilée localement)
```

---

## 🚀 Installation et Build

### Prérequis
- JDK 17
- Android SDK (API 34)
- Gradle 8.x

### Build sur NixOS

Le projet inclut un fichier `shell.nix` pour NixOS :

```bash
# Entrer dans l'environnement Nix
nix-shell

# Compiler l'APK
./gradlew assembleDebug

# Installer sur un appareil
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Build standard

```bash
# Compiler l'APK
./gradlew assembleDebug

# Installer
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 📂 Sauvegarde des fichiers

Les médias téléchargés sont sauvegardés dans la galerie Android :

- **Vidéos** : `/sdcard/Movies/XvidpicDL/`
- **Images** : `/sdcard/Pictures/XvidpicDL/`

Format des noms de fichiers : `{titre}_{timestamp}.{extension}`

---

## 🔒 Permissions requises

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
```

---

## 🐛 Dépannage

### Erreur "No video could be found in this tweet"
- **Cause** : Tweet contient uniquement des images
- **Solution** : Désormais résolu - utilise fxtwitter API qui supporte images ET vidéos

### Erreur AAPT2 sur NixOS
- **Cause** : Incompatibilité binaire AAPT2
- **Solution** : Script `patch-aapt2.sh` inclus pour patcher AAPT2
- Voir `gradle.properties` pour configuration

### Fichiers .aar manquants
- **Cause** : Bibliothèques youtubedl-android compilées localement
- **Emplacement** : `libs/youtubedl-android-0.18.1.aar` et `youtubedl-common-0.18.1.aar`
- **Note** : Ces fichiers sont volumineux (~56 MB) et inclus dans le repo

---

## 🤝 Contribution

Cette application a été développée avec l'aide de **Claude Code** (Anthropic).

Les contributions sont les bienvenues ! N'hésitez pas à :
- Signaler des bugs
- Proposer de nouvelles fonctionnalités
- Ajouter le support d'autres plateformes
- Améliorer la documentation

---

## 📄 Licence

Ce projet est open source. Voir le fichier LICENSE pour plus de détails.

---

## 🙏 Remerciements

- [fxtwitter](https://github.com/FixTweet/FxTwitter) - API Twitter sans authentification
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) - Extracteur vidéo universel
- [youtubedl-android](https://github.com/yausername/youtubedl-android) - Wrapper Android pour yt-dlp
- [Jetpack Compose](https://developer.android.com/jetpack/compose) - Modern Android UI toolkit

---

## 📧 Contact

Pour toute question ou suggestion, n'hésitez pas à ouvrir une issue sur GitHub.

---

**Développé avec ❤️ et Claude Code**
