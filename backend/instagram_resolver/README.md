# BlackHole Instagram Safe Resolver (FastAPI + yt-dlp)

Lightweight, cookie-free FastAPI microservice that resolves public Instagram Reels/Posts/IGTV links into direct `.mp4` streams + metadata (`title`, `thumbnail`, `duration`) without relying on personal user cookies.

## Run Locally

```bash
cd backend/instagram_resolver
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

- **Android Emulator base URL:** `http://10.0.2.2:8000/`
- **Physical device on LAN:** `http://<your-computer-lan-ip>:8000/`

## Endpoints

- `GET /health` -> `{"status": "ok", "service": "blackhole-instagram-resolver"}`
- `POST /api/instagram/resolve`
  - Request body: `{"page_url": "https://www.instagram.com/reel/ABC123XYZ/"}`
  - Response: `{normalized_url, shortcode, title, thumbnail, duration, stream_url, ext, quality_label, width, height}`
