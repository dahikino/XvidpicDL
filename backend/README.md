# XvidpicDL Backend API

Backend API unifiée pour l'application Android XvidpicDL.

## 🌐 Plateformes supportées

- ✅ **Twitter/X** - Vidéos, images, GIFs
- ✅ **Instagram** - Vidéos, images, reels, stories
- ✅ **TikTok** - Vidéos, slideshows

## 🛠️ Technologies

- **FastAPI** - Framework web Python moderne
- **gallery-dl** - Extracteur universel (Instagram, Twitter)
- **Docker** - Containerisation
- **Nginx** - Reverse proxy

## 📦 Déploiement sur VPS

### Prérequis

- VPS avec Ubuntu/Debian
- Accès SSH root
- IP: `82.208.21.141`

### Installation automatique

```bash
cd backend
chmod +x deploy.sh
./deploy.sh
```

### Installation manuelle

1. **Se connecter au VPS**
   ```bash
   ssh root@82.208.21.141
   ```

2. **Installer Docker et Docker Compose**
   ```bash
   curl -fsSL https://get.docker.com -o get-docker.sh
   sh get-docker.sh

   curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
   chmod +x /usr/local/bin/docker-compose
   ```

3. **Créer le répertoire et copier les fichiers**
   ```bash
   mkdir -p /opt/xvidpicdl
   cd /opt/xvidpicdl
   ```

   Copier tous les fichiers du dossier `backend/` vers `/opt/xvidpicdl/`

4. **Démarrer les services**
   ```bash
   docker-compose up -d --build
   ```

5. **Vérifier le déploiement**
   ```bash
   docker-compose ps
   docker-compose logs -f
   ```

## 🔧 API Endpoints

### Health Check
```http
GET /health
```

**Réponse:**
```json
{
  "status": "healthy"
}
```

### Extraction de médias
```http
POST /api/extract
Content-Type: application/json

{
  "url": "https://twitter.com/user/status/1234567890"
}
```

**Réponse:**
```json
{
  "status": "success",
  "platform": "twitter",
  "media": [
    {
      "url": "https://...",
      "type": "video",
      "thumbnail": "https://...",
      "title": "...",
      "quality": "1080p"
    }
  ]
}
```

## 🔐 Sécurité (Optionnel - SSL)

Pour ajouter HTTPS avec Let's Encrypt:

```bash
# Installer certbot
apt-get install certbot python3-certbot-nginx

# Obtenir un certificat (nécessite un nom de domaine)
certbot --nginx -d votre-domaine.com

# Renouvellement automatique
certbot renew --dry-run
```

## 📊 Monitoring

### Logs en temps réel
```bash
docker-compose logs -f api
```

### Redémarrer les services
```bash
docker-compose restart
```

### Arrêter les services
```bash
docker-compose down
```

## 🐛 Debugging

### Tester l'API localement
```bash
curl http://82.208.21.141/health
```

### Entrer dans le container
```bash
docker-compose exec api bash
```

### Vérifier les processus
```bash
docker-compose ps
```

## 📝 Notes

- Port 8000: API FastAPI
- Port 80: Nginx (HTTP)
- Port 443: Nginx (HTTPS - après configuration SSL)

## 🔄 Mise à jour

Pour mettre à jour le backend:

```bash
cd /opt/xvidpicdl
git pull  # si dans un repo git
docker-compose down
docker-compose up -d --build
```
