# 🚀 Guide de Déploiement XvidpicDL

## 📋 Architecture Complète

```
┌─────────────────┐
│  App Android    │
│  (Kotlin)       │
└────────┬────────┘
         │ HTTP
         ▼
┌─────────────────┐
│  VPS Contabo    │
│  82.208.21.141  │
├─────────────────┤
│  Nginx (80)     │◄─── Reverse Proxy
│  API (8000)     │◄─── FastAPI
│  gallery-dl     │◄─── Extracteur
└─────────────────┘
```

## 🎯 Étapes de Déploiement

### 1️⃣ Déployer le Backend sur VPS

**Option A: Script automatique (recommandé)**

```bash
cd backend
./deploy.sh
```

**Option B: Déploiement manuel**

```bash
# 1. Se connecter au VPS
ssh root@82.208.21.141

# 2. Installer Docker
curl -fsSL https://get.docker.com -o get-docker.sh
sh get-docker.sh

# 3. Installer Docker Compose
curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
chmod +x /usr/local/bin/docker-compose

# 4. Créer le répertoire
mkdir -p /opt/xvidpicdl
cd /opt/xvidpicdl

# 5. Copier les fichiers depuis votre machine locale
# (depuis votre machine locale, pas le VPS)
```

Sur votre machine locale :
```bash
cd /BACKUP4T_SSD/Developments/android/XvidpicDL/backend
scp * root@82.208.21.141:/opt/xvidpicdl/
```

Retour sur le VPS :
```bash
# 6. Démarrer les services
cd /opt/xvidpicdl
docker-compose up -d --build

# 7. Vérifier que tout fonctionne
docker-compose ps
docker-compose logs -f
```

### 2️⃣ Tester le Backend

```bash
# Health check
curl http://82.208.21.141/health

# Test avec une URL Twitter
curl -X POST http://82.208.21.141/api/extract \
  -H "Content-Type: application/json" \
  -d '{"url":"https://twitter.com/elonmusk/status/1234567890"}'
```

### 3️⃣ Builder et Installer l'App Android

```bash
cd /BACKUP4T_SSD/Developments/android/XvidpicDL
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/XvidpicDL-v1.0.apk
```

## ✅ Vérification

### Backend
- [ ] `curl http://82.208.21.141/health` retourne `{"status":"healthy"}`
- [ ] Les containers Docker sont en cours d'exécution : `docker-compose ps`
- [ ] Les logs ne montrent pas d'erreurs : `docker-compose logs`

### App Android
- [ ] L'app s'ouvre sans crash
- [ ] Une URL Twitter peut être collée
- [ ] Le bouton "Télécharger" fonctionne
- [ ] Les médias sont téléchargés dans la galerie

## 🐛 Dépannage

### Backend ne répond pas
```bash
# Vérifier les containers
docker-compose ps

# Voir les logs
docker-compose logs -f api

# Redémarrer
docker-compose restart

# Rebuild complet
docker-compose down
docker-compose up -d --build
```

### App Android montre "Erreur de connexion"
1. Vérifier que le backend est accessible : `curl http://82.208.21.141/health`
2. Vérifier les logs de l'app : `adb logcat | grep MediaRepository`
3. Vérifier que l'URL dans `NetworkModule.kt` est correcte : `http://82.208.21.141/`

### gallery-dl ne trouve pas de médias
```bash
# Tester gallery-dl directement
docker-compose exec api bash
gallery-dl "https://twitter.com/username/status/123"
```

## 🔐 Sécurité (Optionnel)

### Ajouter HTTPS avec Let's Encrypt

**Prérequis:** Avoir un nom de domaine pointant vers 82.208.21.141

```bash
# Sur le VPS
apt-get install certbot python3-certbot-nginx

# Obtenir le certificat
certbot --nginx -d votre-domaine.com

# Modifier nginx.conf pour utiliser HTTPS
# Modifier BACKEND_API_URL dans l'app Android
```

### Limiter l'accès par IP (optionnel)

Modifier `nginx.conf` :
```nginx
location / {
    # Autoriser seulement certaines IPs
    allow 192.168.1.0/24;
    deny all;

    proxy_pass http://api;
    ...
}
```

## 📊 Monitoring

### Logs en temps réel
```bash
ssh root@82.208.21.141
cd /opt/xvidpicdl
docker-compose logs -f
```

### Statistiques
```bash
# CPU et mémoire des containers
docker stats

# Espace disque
df -h
```

## 🔄 Mises à Jour

### Backend
```bash
cd /opt/xvidpicdl
# Modifier main.py si nécessaire
docker-compose down
docker-compose up -d --build
```

### App Android
```bash
cd /BACKUP4T_SSD/Developments/android/XvidpicDL
# Modifier le code
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/XvidpicDL-v1.0.apk
```

## 📝 Notes Importantes

- **Port 80** : Nginx (HTTP)
- **Port 8000** : API FastAPI (interne)
- **Timeout** : 60 secondes pour les requêtes longues
- **Stockage** : Aucune persistance, extraction à la volée

## 🎉 Plateformes Supportées

Après déploiement :
- ✅ **Twitter/X** - Vidéos, images, GIFs, albums
- ✅ **Instagram** - Vidéos, images, reels, stories
- ✅ **TikTok** - Vidéos, slideshows

## 🆘 Support

En cas de problème :
1. Vérifier les logs : `docker-compose logs -f`
2. Tester l'API : `curl http://82.208.21.141/health`
3. Redémarrer : `docker-compose restart`
