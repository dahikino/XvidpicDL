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


def extract_twitter_with_fxtwitter(url: str) -> List[MediaItem]:
    """
    Extrait les médias Twitter via FxTwitter API (pas d'auth requise)
    Supporte les formats: /username/status/id et /i/status/id
    """
    import requests
    try:
        # Extraire le tweet_id et username de l'URL
        # Format 1: https://twitter.com/username/status/tweet_id
        # Format 2: https://x.com/i/status/tweet_id
        match = re.search(r'(?:twitter\.com|x\.com)/(?:([^/]+)/)?(?:i/)?status/(\d+)', url)
        if not match:
            raise Exception("URL Twitter invalide")

        username, tweet_id = match.groups()

        # Construire l'URL de l'API FxTwitter
        if username:
            api_url = f"https://api.fxtwitter.com/{username}/status/{tweet_id}"
        else:
            api_url = f"https://api.fxtwitter.com/i/status/{tweet_id}"

        logger.info(f"Fetching from FxTwitter: {api_url}")
        response = requests.get(api_url, timeout=15)
        response.raise_for_status()

        data = response.json()

        if data.get("code") != 200:
            raise Exception(f"FxTwitter error: {data.get('message', 'Unknown error')}")

        media_items = []

        # Extraire les médias du tweet
        if "tweet" in data and "media" in data["tweet"] and "all" in data["tweet"]["media"]:
            for media in data["tweet"]["media"]["all"]:
                media_type = media.get("type", "image")
                media_url = media.get("url")

                if not media_url:
                    continue

                # Déterminer le type
                if media_type == "video" or media_type == "gif":
                    media_type_str = "video" if media_type == "video" else "gif"
                else:
                    media_type_str = "image"

                media_items.append(MediaItem(
                    url=media_url,
                    type=media_type_str,
                    thumbnail=media.get("thumbnail_url"),
                    title=data["tweet"].get("text", "")[:100],
                    quality=None
                ))

        return media_items

    except Exception as e:
        logger.error(f"FxTwitter error: {str(e)}")
        raise


def extract_instagram_with_instaloader(url: str) -> List[MediaItem]:
    """
    Extrait les médias Instagram avec Instaloader (sans authentification pour posts publics)
    """
    try:
        import instaloader

        # Extraire le shortcode de l'URL
        # Format: https://www.instagram.com/p/SHORTCODE/
        match = re.search(r'instagram\.com/(?:p|reel)/([A-Za-z0-9_-]+)', url)
        if not match:
            raise Exception("URL Instagram invalide")

        shortcode = match.group(1)

        logger.info(f"Extraction Instagram avec Instaloader: {shortcode}")

        # Initialiser Instaloader
        L = instaloader.Instaloader()

        # Récupérer le post
        post = instaloader.Post.from_shortcode(L.context, shortcode)

        media_items = []

        # Vérifier s'il s'agit d'une vidéo
        if post.is_video:
            media_items.append(MediaItem(
                url=post.video_url,
                type="video",
                thumbnail=post.url,
                title=post.caption[:100] if post.caption else "",
                quality=None
            ))
        else:
            # Images (peut être un carousel)
            if post.typename == "GraphSidecar":
                # Carousel avec plusieurs médias
                for node in post.get_sidecar_nodes():
                    if node.is_video:
                        media_items.append(MediaItem(
                            url=node.video_url,
                            type="video",
                            thumbnail=node.display_url,
                            title=post.caption[:100] if post.caption else "",
                            quality=None
                        ))
                    else:
                        media_items.append(MediaItem(
                            url=node.display_url,
                            type="image",
                            thumbnail=node.display_url,
                            title=post.caption[:100] if post.caption else "",
                            quality=None
                        ))
            else:
                # Image seule
                media_items.append(MediaItem(
                    url=post.url,
                    type="image",
                    thumbnail=post.url,
                    title=post.caption[:100] if post.caption else "",
                    quality=None
                ))

        return media_items

    except Exception as e:
        logger.error(f"Instaloader error: {str(e)}")
        raise


def extract_with_yt_dlp(url: str, platform: str) -> List[MediaItem]:
    """
    Extrait les médias avec yt-dlp (Instagram, TikTok)
    Fonctionne pour la plupart des plateformes sans authentification
    """
    try:
        cmd = [
            "yt-dlp",
            "--dump-json",
            "--no-download",
            "--no-warnings",
            url
        ]

        logger.info(f"Exécution yt-dlp pour {platform}: {url}")
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30)

        if result.returncode != 0:
            logger.error(f"yt-dlp erreur: {result.stderr}")
            raise Exception(f"yt-dlp error: {result.stderr}")

        # yt-dlp peut retourner plusieurs lignes JSON pour les playlists/albums
        media_items = []
        for line in result.stdout.strip().split('\n'):
            if not line:
                continue

            try:
                data = json.loads(line)

                # Extraire l'URL du média
                media_url = data.get("url") or data.get("webpage_url")
                if not media_url:
                    continue

                # Déterminer le type de média
                ext = data.get("ext", "")
                vcodec = data.get("vcodec", "none")
                media_type = "video" if vcodec != "none" and ext in ["mp4", "webm", "mov", "m4v"] else "image"

                media_items.append(MediaItem(
                    url=media_url,
                    type=media_type,
                    thumbnail=data.get("thumbnail"),
                    title=data.get("title", data.get("description", ""))[:100],
                    quality=data.get("format_note") or data.get("resolution")
                ))

            except json.JSONDecodeError as je:
                logger.warning(f"Failed to parse JSON line: {je}")
                continue

        if not media_items:
            logger.error("No media items extracted from yt-dlp output")
            raise Exception("No media found")

        return media_items

    except subprocess.TimeoutExpired:
        logger.error("yt-dlp timeout")
        raise Exception("Extraction timeout")
    except Exception as e:
        logger.error(f"yt-dlp exception: {str(e)}")
        raise


def extract_with_gallery_dl(url: str) -> List[MediaItem]:
    """
    Extrait les médias avec gallery-dl (Instagram, Twitter)
    FALLBACK: utilisé si les méthodes spécifiques échouent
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
        if platform == "twitter":
            try:
                media_items = extract_twitter_with_fxtwitter(url)
            except Exception as e:
                logger.warning(f"FxTwitter failed, trying yt-dlp: {e}")
                media_items = extract_with_yt_dlp(url, platform)
        elif platform == "instagram":
            try:
                media_items = extract_instagram_with_instaloader(url)
            except Exception as e:
                logger.warning(f"Instaloader failed, trying yt-dlp: {e}")
                try:
                    media_items = extract_with_yt_dlp(url, platform)
                except Exception as e2:
                    logger.warning(f"yt-dlp also failed, trying gallery-dl: {e2}")
                    media_items = extract_with_gallery_dl(url)
        elif platform == "tiktok":
            try:
                media_items = extract_with_yt_dlp(url, platform)
            except Exception as e:
                logger.warning(f"yt-dlp failed for {platform}, trying gallery-dl: {e}")
                media_items = extract_with_gallery_dl(url)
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
