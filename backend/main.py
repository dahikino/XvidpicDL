"""
Backend API unifiée pour XvidpicDL
Supporte: Twitter/X, Instagram, TikTok
Utilise: gallery-dl, tiktok-api-dl
"""

from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, HttpUrl
from typing import List, Optional
import subprocess
import json
import re
import logging

# Configuration logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = FastAPI(title="XvidpicDL API", version="1.0.0")

# CORS pour permettre les requêtes depuis l'app Android
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class MediaRequest(BaseModel):
    url: HttpUrl


class MediaItem(BaseModel):
    url: str
    type: str  # "video", "image", "gif"
    thumbnail: Optional[str] = None
    title: Optional[str] = None
    quality: Optional[str] = None


class MediaResponse(BaseModel):
    status: str
    platform: str
    media: List[MediaItem]


def detect_platform(url: str) -> str:
    """Détecte la plateforme depuis l'URL"""
    url_lower = url.lower()
    if "twitter.com" in url_lower or "x.com" in url_lower:
        return "twitter"
    elif "instagram.com" in url_lower or "instagr.am" in url_lower:
        return "instagram"
    elif "tiktok.com" in url_lower:
        return "tiktok"
    else:
        return "unknown"


def extract_with_gallery_dl(url: str) -> List[MediaItem]:
    """
    Extrait les médias avec gallery-dl (Instagram, Twitter)
    """
    try:
        # Commande gallery-dl avec sortie JSON
        cmd = [
            "gallery-dl",
            "--write-metadata",
            "--no-download",
            "-g",
            url
        ]

        logger.info(f"Exécution gallery-dl: {url}")
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30)

        if result.returncode != 0:
            logger.error(f"gallery-dl erreur: {result.stderr}")
            raise Exception(f"gallery-dl error: {result.stderr}")

        # Parser les URLs des médias
        media_urls = result.stdout.strip().split('\n')
        media_items = []

        for media_url in media_urls:
            if not media_url:
                continue

            # Déterminer le type de média
            media_type = "image"
            if any(ext in media_url.lower() for ext in ['.mp4', '.mov', '.avi', '.webm']):
                media_type = "video"
            elif '.gif' in media_url.lower():
                media_type = "gif"

            media_items.append(MediaItem(
                url=media_url,
                type=media_type,
                thumbnail=None,
                title=None,
                quality=None
            ))

        return media_items

    except subprocess.TimeoutExpired:
        logger.error("gallery-dl timeout")
        raise Exception("Extraction timeout")
    except Exception as e:
        logger.error(f"gallery-dl exception: {str(e)}")
        raise


def extract_with_tiktok_api(url: str) -> List[MediaItem]:
    """
    Extrait les médias TikTok avec tiktok-api-dl
    """
    try:
        # Utiliser tiktok-scraper ou similaire
        # Pour l'instant, simuler avec gallery-dl qui supporte aussi certains TikTok
        return extract_with_gallery_dl(url)

    except Exception as e:
        logger.error(f"TikTok extraction error: {str(e)}")
        raise


@app.get("/")
async def root():
    """Endpoint racine"""
    return {
        "name": "XvidpicDL API",
        "version": "1.0.0",
        "platforms": ["twitter", "instagram", "tiktok"],
        "status": "online"
    }


@app.get("/health")
async def health():
    """Health check"""
    return {"status": "healthy"}


@app.post("/api/extract", response_model=MediaResponse)
async def extract_media(request: MediaRequest):
    """
    Extrait les médias depuis une URL
    """
    try:
        url = str(request.url)
        platform = detect_platform(url)

        logger.info(f"Extraction demandée: {platform} - {url}")

        if platform == "unknown":
            raise HTTPException(status_code=400, detail="Plateforme non supportée")

        # Extraction selon la plateforme
        if platform in ["twitter", "instagram"]:
            media_items = extract_with_gallery_dl(url)
        elif platform == "tiktok":
            media_items = extract_with_tiktok_api(url)
        else:
            raise HTTPException(status_code=400, detail="Plateforme non supportée")

        if not media_items:
            raise HTTPException(status_code=404, detail="Aucun média trouvé")

        return MediaResponse(
            status="success",
            platform=platform,
            media=media_items
        )

    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Erreur extraction: {str(e)}")
        raise HTTPException(status_code=500, detail=str(e))


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
