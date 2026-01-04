#!/bin/bash

# Script de déploiement pour VPS Contabo
# Usage: ./deploy.sh

set -e

echo "🚀 Déploiement XvidpicDL Backend sur VPS"
echo "=========================================="

# Couleurs
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Variables
VPS_IP="82.208.21.141"
VPS_USER="root"
DEPLOY_DIR="/opt/xvidpicdl"

echo -e "${YELLOW}📦 Étape 1: Installation des dépendances sur le VPS${NC}"
ssh ${VPS_USER}@${VPS_IP} << 'EOF'
    # Mise à jour du système
    apt-get update
    apt-get upgrade -y

    # Installer Docker
    if ! command -v docker &> /dev/null; then
        curl -fsSL https://get.docker.com -o get-docker.sh
        sh get-docker.sh
        rm get-docker.sh
    fi

    # Installer Docker Compose
    if ! command -v docker-compose &> /dev/null; then
        curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
        chmod +x /usr/local/bin/docker-compose
    fi

    echo "✅ Docker et Docker Compose installés"
EOF

echo -e "${YELLOW}📁 Étape 2: Création du répertoire de déploiement${NC}"
ssh ${VPS_USER}@${VPS_IP} "mkdir -p ${DEPLOY_DIR}"

echo -e "${YELLOW}📤 Étape 3: Copie des fichiers${NC}"
scp main.py ${VPS_USER}@${VPS_IP}:${DEPLOY_DIR}/
scp requirements.txt ${VPS_USER}@${VPS_IP}:${DEPLOY_DIR}/
scp Dockerfile ${VPS_USER}@${VPS_IP}:${DEPLOY_DIR}/
scp docker-compose.yml ${VPS_USER}@${VPS_IP}:${DEPLOY_DIR}/
scp nginx.conf ${VPS_USER}@${VPS_IP}:${DEPLOY_DIR}/

echo -e "${YELLOW}🐳 Étape 4: Build et démarrage des containers${NC}"
ssh ${VPS_USER}@${VPS_IP} << EOF
    cd ${DEPLOY_DIR}

    # Arrêter les containers existants
    docker-compose down 2>/dev/null || true

    # Build et démarrage
    docker-compose up -d --build

    echo "✅ Containers démarrés"

    # Afficher les logs
    sleep 5
    docker-compose logs --tail=50
EOF

echo -e "${GREEN}✅ Déploiement terminé !${NC}"
echo ""
echo "API accessible sur: http://${VPS_IP}"
echo "Health check: http://${VPS_IP}/health"
echo ""
echo "Pour voir les logs:"
echo "  ssh ${VPS_USER}@${VPS_IP} 'cd ${DEPLOY_DIR} && docker-compose logs -f'"
