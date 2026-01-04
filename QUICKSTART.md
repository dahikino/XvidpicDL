# 🚀 Démarrage Rapide XvidpicDL

## 📌 Résumé

Vous avez maintenant une **architecture complète** :
- **Backend Python/FastAPI** sur votre VPS Contabo
- **App Android** qui communique avec ce backend
- **Support complet** : Twitter/X, Instagram, TikTok (vidéos + images)

## ⚡ Déploiement en 3 étapes

### Étape 1 : Déployer le Backend (5 min)

```bash
# Depuis votre machine locale
cd /BACKUP4T_SSD/Developments/android/XvidpicDL/backend
./deploy.sh
```

Le script va :
1. Se connecter à votre VPS (82.208.21.141)
2. Installer Docker et Docker Compose
3. Déployer l'API FastAPI + gallery-dl
4. Configurer nginx
5. Démarrer tous les services

### Étape 2 : Tester le Backend (1 min)

```bash
# Test simple
curl http://82.208.21.141/health

# Devrait retourner: {"status":"healthy"}
```

### Étape 3 : Installer l'App Android (2 min)

```bash
cd /BACKUP4T_SSD/Developments/android/XvidpicDL
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/XvidpicDL-v1.0.apk
```

## ✅ C'est prêt !

L'application peut maintenant télécharger :
- ✅ **Twitter/X** : vidéos, images, GIFs, albums
- ✅ **Instagram** : vidéos, images, reels, stories
- ✅ **TikTok** : vidéos, slideshows

## 🎯 Utilisation

1. Ouvrir l'app sur votre téléphone
2. Copier une URL (Twitter, Instagram ou TikTok)
3. Coller dans l'app
4. Appuyer sur "Télécharger"
5. Les médias sont sauvegardés dans votre galerie !

## 🔧 Commandes Utiles

### Voir les logs du backend
```bash
ssh root@82.208.21.141
cd /opt/xvidpicdl
docker-compose logs -f
```

### Redémarrer le backend
```bash
ssh root@82.208.21.141
cd /opt/xvidpicdl
docker-compose restart
```

### Rebuilder l'app
```bash
cd /BACKUP4T_SSD/Developments/android/XvidpicDL
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/XvidpicDL-v1.0.apk
```

## 🐛 Problèmes ?

### Backend ne répond pas
```bash
ssh root@82.208.21.141
cd /opt/xvidpicdl
docker-compose ps      # Vérifier l'état
docker-compose logs    # Voir les erreurs
docker-compose restart # Redémarrer
```

### App Android ne se connecte pas
1. Vérifier : `curl http://82.208.21.141/health`
2. Voir les logs : `adb logcat | grep MediaRepository`
3. Vérifier le WiFi/4G du téléphone

## 📚 Documentation Complète

- **DEPLOYMENT.md** : Guide détaillé de déploiement
- **backend/README.md** : Documentation de l'API backend

## 🎉 Améliorations Futures

- [ ] Ajouter HTTPS avec Let's Encrypt
- [ ] Configurer un nom de domaine
- [ ] Ajouter authentification (optionnel)
- [ ] Créer une version Release signée de l'app
- [ ] Publier sur Play Store

## 💡 Notes

- **Backend** : 82.208.21.141:80 (HTTP pour l'instant)
- **APK** : app/build/outputs/apk/debug/XvidpicDL-v1.0.apk
- **Coût VPS** : ~5-10€/mois Contabo
- **Stockage** : Aucune limite, extraction à la volée

---

**Besoin d'aide ?** Consultez `DEPLOYMENT.md` pour plus de détails !
