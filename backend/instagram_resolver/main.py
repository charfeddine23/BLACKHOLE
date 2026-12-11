import asyncio
import os
import re
import time
from collections import defaultdict, deque
from typing import Optional
from urllib.parse import urlparse

import yt_dlp
from fastapi import FastAPI, HTTPException, Request, status
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field

ALLOWED_HOSTS = {
    "instagram.com",
    "www.instagram.com",
    "m.instagram.com",
    "instagr.am",
    "www.instagr.am",
}

POST_PATH_RE = re.compile(
    r"^/(?:[^/]+/)?(reel|reels|p|tv)/([A-Za-z0-9_-]+)/?$",
    re.IGNORECASE,
)

SHARE_PATH_RE = re.compile(
    r"^/share/(?:(reel|reels|p|tv)/)?([A-Za-z0-9_-]+)/?$",
    re.IGNORECASE,
)

REQUEST_TIMEOUT_SECONDS = 25.0
COOLDOWN_SECONDS = 5.0
MAX_REQUESTS_PER_MINUTE = 12


def normalize_instagram_url(raw_url: str) -> tuple[str, Optional[str]]:
    """
    Validates and canonicalizes a public Instagram URL, stripping all tracking
    and session query parameters (?igsh=, ?utm_source=, etc.).
    Rejects non-Instagram hosts to prevent SSRF.
    """
    trimmed = raw_url.strip()
    if not trimmed:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Empty URL provided.",
        )

    parsed = urlparse(trimmed)
    if parsed.scheme.lower() not in ("http", "https"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Only HTTP/HTTPS URLs are permitted.",
        )

    host = (parsed.hostname or "").lower()
    if host not in ALLOWED_HOSTS:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Only public instagram.com or instagr.am URLs are supported.",
        )

    clean_path = (parsed.path or "").rstrip("/")
    if not clean_path:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="URL must point to an Instagram Reel, Post, or IGTV video.",
        )

    post_match = POST_PATH_RE.match(clean_path)
    if post_match:
        raw_kind = post_match.group(1).lower()
        kind = "reel" if raw_kind == "reels" else raw_kind
        shortcode = post_match.group(2)
        return f"https://www.instagram.com/{kind}/{shortcode}/", shortcode

    share_match = SHARE_PATH_RE.match(clean_path)
    if share_match:
        raw_kind = (share_match.group(1) or "").lower()
        kind = "reel" if raw_kind == "reels" else raw_kind
        token = share_match.group(2)
        if kind:
            return f"https://www.instagram.com/share/{kind}/{token}/", None
        return f"https://www.instagram.com/share/{token}/", None

    if "instagr.am" in host:
        return f"https://instagr.am{clean_path}/", None

    raise HTTPException(
        status_code=status.HTTP_400_BAD_REQUEST,
        detail="Unsupported Instagram path. Provide a /reel/, /p/, or /tv/ link.",
    )


class CooldownRateLimiter:
    """Per-IP minimum cooldown + sliding-window rate limiter with bounded memory."""

    def __init__(
        self,
        cooldown_sec: float,
        max_per_minute: int,
        stale_ttl_sec: float = 600.0,
    ) -> None:
        self.cooldown_sec = cooldown_sec
        self.max_per_minute = max_per_minute
        self.stale_ttl_sec = stale_ttl_sec
        self._last_seen: dict[str, float] = {}
        self._history: dict[str, deque[float]] = defaultdict(deque)
        self._lock = asyncio.Lock()
        self._ops = 0

    def _prune_stale(self, now: float) -> None:
        stale_keys = [
            key
            for key, seen_at in self._last_seen.items()
            if (now - seen_at) > self.stale_ttl_sec
        ]
        for key in stale_keys:
            self._last_seen.pop(key, None)
            self._history.pop(key, None)

    async def check_and_record(self, client_key: str) -> None:
        async with self._lock:
            now = time.monotonic()
            self._ops += 1
            if self._ops % 128 == 0 or len(self._last_seen) > 2048:
                self._prune_stale(now)

            last = self._last_seen.get(client_key)
            if last is not None:
                elapsed = now - last
                if elapsed < self.cooldown_sec:
                    retry_after = max(1, int(self.cooldown_sec - elapsed + 0.999))
                    raise HTTPException(
                        status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                        detail=f"Cooldown active. Wait {retry_after}s before resolving another link.",
                        headers={"Retry-After": str(retry_after)},
                    )

            bucket = self._history[client_key]
            while bucket and (now - bucket[0]) > 60.0:
                bucket.popleft()

            if len(bucket) >= self.max_per_minute:
                retry_after = max(1, int(60.0 - (now - bucket[0]) + 0.999))
                raise HTTPException(
                    status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                    detail="Rate limit exceeded (max 12 requests/min). Please try again shortly.",
                    headers={"Retry-After": str(retry_after)},
                )

            self._last_seen[client_key] = now
            bucket.append(now)


class InstagramResolveRequest(BaseModel):
    page_url: str = Field(..., min_length=10, max_length=2048)


class InstagramCarouselMediaItem(BaseModel):
    title: str
    thumbnail: Optional[str] = None
    duration: float = 0.0
    stream_url: str
    ext: str = "mp4"
    quality_label: str = "HD"
    width: int = 0
    height: int = 0


class InstagramResolveResponse(BaseModel):
    normalized_url: str
    shortcode: Optional[str] = None
    title: str
    thumbnail: Optional[str] = None
    duration: float = 0.0
    stream_url: str
    ext: str = "mp4"
    quality_label: str = "HD"
    width: int = 0
    height: int = 0
    carousel_items: list[InstagramCarouselMediaItem] = Field(default_factory=list)


rate_limiter = CooldownRateLimiter(
    cooldown_sec=COOLDOWN_SECONDS,
    max_per_minute=MAX_REQUESTS_PER_MINUTE,
)

app = FastAPI(
    title="BlackHole Instagram Safe Resolver",
    version="1.0.0",
    docs_url=None,
    redoc_url=None,
)


def _select_best_combined_mp4(info: dict) -> dict:
    """
    Picks the highest-resolution combined MP4 format (both video + audio present)
    so the Android client can download directly without client-side muxing.
    """
    formats = info.get("formats") or []
    combined_mp4 = [
        f
        for f in formats
        if f.get("url")
        and (f.get("ext") or "").lower() == "mp4"
        and (f.get("vcodec") or "none") != "none"
        and (f.get("acodec") or "none") != "none"
        and not str(f.get("protocol") or "").startswith("m3u8")
    ]
    if combined_mp4:
        return max(
            combined_mp4,
            key=lambda f: (
                int(f.get("height") or 0),
                int(f.get("tbr") or 0),
                int(f.get("filesize") or f.get("filesize_approx") or 0),
            ),
        )

    fallback_combined = [
        f
        for f in formats
        if f.get("url")
        and (f.get("vcodec") or "none") != "none"
        and (f.get("acodec") or "none") != "none"
        and not str(f.get("protocol") or "").startswith("m3u8")
    ]
    if fallback_combined:
        return max(
            fallback_combined,
            key=lambda f: (int(f.get("height") or 0), int(f.get("tbr") or 0)),
        )

    direct_url = info.get("url")
    if direct_url:
        return {
            "url": direct_url,
            "ext": info.get("ext") or "mp4",
            "height": info.get("height") or 0,
            "width": info.get("width") or 0,
        }

    raise ValueError("No combined MP4 video+audio stream found for this public post.")


def _extract_with_ytdlp(clean_url: str, shortcode: Optional[str]) -> InstagramResolveResponse:
    # Strictly cookie-free configuration: never use browser cookies or cookie files.
    ydl_opts = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "skip_download": True,
        "socket_timeout": 15,
        "extract_flat": False,
        "cookiefile": None,
        "format": "best[ext=mp4][vcodec!=none][acodec!=none]/best[ext=mp4]/best",
        "http_headers": {
            "User-Agent": (
                "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) "
                "AppleWebKit/537.36 (KHTML, like Gecko) "
                "Chrome/133.0.6943.49 Mobile Safari/537.36"
            ),
            "Accept-Language": "en-US,en;q=0.9",
        },
    }

    with yt_dlp.YoutubeDL(ydl_opts) as ydl:
        info = ydl.extract_info(clean_url, download=False)

    if not isinstance(info, dict):
        raise ValueError("Empty extractor metadata.")

    carousel_items: list[InstagramCarouselMediaItem] = []
    if info.get("_type") == "playlist" or "entries" in info:
        entries = [e for e in (info.get("entries") or []) if isinstance(e, dict)]
        video_entries = [
            e
            for e in entries
            if e.get("url") or any((f.get("vcodec") or "none") != "none" for f in (e.get("formats") or []))
        ]
        if not video_entries:
            raise ValueError("This Instagram post does not contain a downloadable video.")
        for idx, entry in enumerate(video_entries):
            try:
                entry_chosen = _select_best_combined_mp4(entry)
            except ValueError:
                continue
            e_height = int(entry_chosen.get("height") or entry.get("height") or 0)
            e_width = int(entry_chosen.get("width") or entry.get("width") or 0)
            e_title = (entry.get("title") or entry.get("description") or "").strip()
            carousel_items.append(
                InstagramCarouselMediaItem(
                    title=e_title[:80] if e_title else f"Instagram_{shortcode or 'Item'}_{idx + 1}",
                    thumbnail=entry.get("thumbnail"),
                    duration=float(entry.get("duration") or 0.0),
                    stream_url=entry_chosen["url"],
                    ext=str(entry_chosen.get("ext") or "mp4"),
                    quality_label=f"{e_height}p" if e_height > 0 else "HD",
                    width=e_width,
                    height=e_height,
                )
            )
        info = video_entries[0]

    chosen = _select_best_combined_mp4(info)
    height = int(chosen.get("height") or info.get("height") or 0)
    width = int(chosen.get("width") or info.get("width") or 0)
    quality = f"{height}p" if height > 0 else "HD"

    resolved_shortcode = shortcode or info.get("id")
    raw_title = (info.get("title") or info.get("description") or "").strip()
    title = raw_title[:80] if raw_title else f"Instagram_{resolved_shortcode or 'Reel'}"

    return InstagramResolveResponse(
        normalized_url=clean_url,
        shortcode=resolved_shortcode,
        title=title,
        thumbnail=info.get("thumbnail"),
        duration=float(info.get("duration") or 0.0),
        stream_url=chosen["url"],
        ext=str(chosen.get("ext") or "mp4"),
        quality_label=quality,
        width=width,
        height=height,
        carousel_items=carousel_items,
    )


class YtDlpInspectRequest(BaseModel):
    page_url: str = Field(..., min_length=8, max_length=2048)
    candidate_url: Optional[str] = None
    cookies: Optional[str] = None
    referer: Optional[str] = None


class YtDlpFormatEntry(BaseModel):
    url: str
    quality_label: str = ""
    height: int = 0
    ext: str = "mp4"
    filesize: int = -1
    is_hls: bool = False
    is_drm: bool = False


class YtDlpInspectResponse(BaseModel):
    title: Optional[str] = None
    thumbnail: Optional[str] = None
    duration: float = 0.0
    stream_url: Optional[str] = None
    quality_label: Optional[str] = None
    ext: Optional[str] = None
    is_hls: bool = False
    is_drm: bool = False
    drm_scheme: Optional[str] = None
    error: Optional[str] = None
    formats: list[YtDlpFormatEntry] = Field(default_factory=list)


def _validate_public_inspect_url(raw_url: str) -> str:
    import ipaddress

    trimmed = raw_url.strip()
    parsed = urlparse(trimmed)
    if parsed.scheme.lower() not in ("http", "https") or not parsed.hostname:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Only valid public http/https URLs are supported.",
        )
    host = parsed.hostname.lower().strip("[]")
    if host in ("localhost", "ip6-localhost") or host.endswith(".local"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Localhost URLs cannot be inspected.",
        )
    try:
        ip = ipaddress.ip_address(host)
        if ip.is_private or ip.is_loopback or ip.is_link_local or ip.is_multicast or ip.is_reserved:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Private network IP addresses cannot be inspected.",
            )
    except ValueError:
        pass
    return trimmed


def _inspect_with_ytdlp(clean_url: str, referer: Optional[str]) -> YtDlpInspectResponse:
    headers = {
        "User-Agent": (
            "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) "
            "AppleWebKit/537.36 (KHTML, like Gecko) "
            "Chrome/133.0.6943.49 Mobile Safari/537.36"
        ),
        "Accept-Language": "en-US,en;q=0.9",
    }
    if referer and referer.startswith(("http://", "https://")):
        headers["Referer"] = referer

    # Strictly cookie-free configuration: ignore any user cookies field.
    ydl_opts = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "skip_download": True,
        "socket_timeout": 15,
        "extract_flat": False,
        "cookiefile": None,
        "http_headers": headers,
    }
    with yt_dlp.YoutubeDL(ydl_opts) as ydl:
        info = ydl.extract_info(clean_url, download=False)

    if not isinstance(info, dict):
        return YtDlpInspectResponse(error="Empty extractor response.")

    if info.get("_type") == "playlist" or "entries" in info:
        entries = [e for e in (info.get("entries") or []) if isinstance(e, dict)]
        if entries:
            info = entries[0]

    raw_formats = info.get("formats") or []
    drm_formats = [f for f in raw_formats if f.get("has_drm") or "drm" in str(f.get("format_note") or "").lower()]
    if info.get("has_drm") or (drm_formats and len(drm_formats) == len(raw_formats)):
        return YtDlpInspectResponse(
            title=info.get("title"),
            thumbnail=info.get("thumbnail"),
            duration=float(info.get("duration") or 0.0),
            is_drm=True,
            drm_scheme="DRM Protected",
            error="This stream is DRM-protected.",
        )

    entries_out: list[YtDlpFormatEntry] = []
    for fmt in raw_formats:
        f_url = fmt.get("url")
        if not f_url or str(f_url).startswith("blob:"):
            continue
        if (fmt.get("vcodec") or "none") == "none" and not str(fmt.get("protocol") or "").startswith("m3u8"):
            continue
        height = int(fmt.get("height") or 0)
        ext = str(fmt.get("ext") or "mp4")
        proto = str(fmt.get("protocol") or "").lower()
        is_hls = "m3u8" in proto or ".m3u8" in str(f_url).lower()
        is_drm = bool(fmt.get("has_drm"))
        filesize = int(fmt.get("filesize") or fmt.get("filesize_approx") or -1)
        entries_out.append(
            YtDlpFormatEntry(
                url=str(f_url),
                quality_label=f"{height}p" if height > 0 else (str(fmt.get("format_note") or "").strip() or "HD"),
                height=height,
                ext=ext,
                filesize=filesize,
                is_hls=is_hls,
                is_drm=is_drm,
            )
        )

    entries_out.sort(
        key=lambda e: (not e.is_hls, e.height, e.filesize),
        reverse=True,
    )
    entries_out = entries_out[:12]

    primary_url = entries_out[0].url if entries_out else info.get("url")
    primary_height = entries_out[0].height if entries_out else int(info.get("height") or 0)
    primary_hls = entries_out[0].is_hls if entries_out else (".m3u8" in str(primary_url or "").lower())
    primary_ext = entries_out[0].ext if entries_out else str(info.get("ext") or "mp4")

    return YtDlpInspectResponse(
        title=(info.get("title") or info.get("description") or "").strip()[:120] or None,
        thumbnail=info.get("thumbnail"),
        duration=float(info.get("duration") or 0.0),
        stream_url=primary_url,
        quality_label=f"{primary_height}p" if primary_height > 0 else "HD",
        ext=primary_ext,
        is_hls=primary_hls,
        is_drm=False,
        formats=entries_out,
    )


def _map_ytdlp_error(exc: Exception) -> HTTPException:
    msg = str(exc)
    lower = msg.lower()
    if any(k in lower for k in ("429", "rate-limit", "rate limit", "too many requests")):
        return HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Platform temporarily rate-limited requests (HTTP 429). Wait before retrying.",
            headers={"Retry-After": "15"},
        )
    if any(k in lower for k in ("private", "login required", "registered users", "403", "401", "restricted")):
        return HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This post is private, age-restricted, or requires authentication.",
        )
    if any(k in lower for k in ("404", "not found", "unavailable", "removed", "doesn't exist")):
        return HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Video was not found or is no longer available.",
        )
    return HTTPException(
        status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
        detail=f"Unable to resolve public video stream: {msg[:180]}",
    )


@app.get("/health")
async def health() -> dict[str, str]:
    return {"status": "ok", "service": "blackhole-instagram-resolver"}


def _resolve_client_ip(request: Request) -> str:
    trust_proxy = os.environ.get("BLACKHOLE_TRUST_PROXY", "0").strip() in ("1", "true", "yes")
    if trust_proxy:
        forwarded_for = request.headers.get("x-forwarded-for", "").strip()
        if forwarded_for:
            first_hop = forwarded_for.split(",")[0].strip()
            if first_hop:
                return first_hop
        real_ip = request.headers.get("x-real-ip", "").strip()
        if real_ip:
            return real_ip
    return request.client.host if request.client else "unknown"


@app.post("/inspect", response_model=YtDlpInspectResponse)
async def inspect_stream_metadata(
    payload: YtDlpInspectRequest,
    request: Request,
) -> YtDlpInspectResponse:
    client_ip = _resolve_client_ip(request)
    await rate_limiter.check_and_record(client_ip)

    clean_url = _validate_public_inspect_url(payload.page_url)
    try:
        return await asyncio.wait_for(
            asyncio.to_thread(_inspect_with_ytdlp, clean_url, payload.referer),
            timeout=REQUEST_TIMEOUT_SECONDS,
        )
    except asyncio.TimeoutError as exc:
        raise HTTPException(
            status_code=status.HTTP_504_GATEWAY_TIMEOUT,
            detail="Stream metadata inspection timed out. Please try again later.",
        ) from exc
    except HTTPException:
        raise
    except Exception as exc:
        raise _map_ytdlp_error(exc) from exc


@app.post("/api/instagram/resolve", response_model=InstagramResolveResponse)
async def resolve_instagram_video(
    payload: InstagramResolveRequest,
    request: Request,
) -> InstagramResolveResponse:
    client_ip = _resolve_client_ip(request)
    await rate_limiter.check_and_record(client_ip)

    normalized_url, shortcode = normalize_instagram_url(payload.page_url)

    try:
        return await asyncio.wait_for(
            asyncio.to_thread(_extract_with_ytdlp, normalized_url, shortcode),
            timeout=REQUEST_TIMEOUT_SECONDS,
        )
    except asyncio.TimeoutError as exc:
        raise HTTPException(
            status_code=status.HTTP_504_GATEWAY_TIMEOUT,
            detail="Instagram stream resolution timed out. Please try again later.",
        ) from exc
    except HTTPException:
        raise
    except Exception as exc:
        raise _map_ytdlp_error(exc) from exc


@app.exception_handler(HTTPException)
async def http_exception_handler(_: Request, exc: HTTPException) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status_code,
        content={"detail": exc.detail, "error": exc.detail},
        headers=exc.headers,
    )
