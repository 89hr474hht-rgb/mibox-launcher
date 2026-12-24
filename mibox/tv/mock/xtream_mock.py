#!/usr/bin/env python3
"""A fake Xtream Codes server, so LaunchOS TV can be built and tested without anyone's real account.

Usage:  python3 -I mibox/tv/mock/xtream_mock.py [--port 8080] [--episodes-as-list] [--redirect]
        [--extra] [--big N] [--epg-step MIN] [--faults FILE]

It listens on 127.0.0.1 only. The Android emulator reaches it at http://10.0.2.2:<port>. The account is
demo / demo, and code1234 alone (a code-only account: the code is also its password); any other pair gets the
"auth": 0 answer real panels give.

It answers the calls the app makes, with the shapes real panels use, numbers sent as strings included:
  player_api.php                                   account and server info
  player_api.php?action=get_live_categories        and get_vod_categories, get_series_categories
  player_api.php?action=get_live_streams&category_id=N   and get_vod_streams, get_series
  player_api.php?action=get_series_info&series_id=N
  player_api.php?action=get_vod_info&vod_id=N      a film's sheet (plot, backdrop, cast, duration)
  player_api.php?action=get_short_epg&stream_id=N&limit=4   now and next, titles in base64
  /live/<user>/<pass>/<id>.ts|.m3u8, /movie/<user>/<pass>/<id>.mp4, /series/<user>/<pass>/<id>.mp4
  /timeshift/<user>/<pass>/<minutes>/<start>/<id>.ts   a programme the provider kept
  /img/<name>.png                                  logos and posters

The media (a test pattern with a tone) is made once with ffmpeg into mock/media/, which git ignores.
--episodes-as-list sends get_series_info's episodes as a list, as some panels do.
--redirect answers every stream with a 302 to the same server, as many panels do.
--plain-epg sends the guide's titles as plain text instead of base64, as some panels do.
--extra adds what the parental code and the TNT order are tested with: a group for adults in each section, a channel
marked is_adult in an ordinary group, and the French TNT channels under their real names, out of order, with doubles.
--faults FILE reads a word from FILE at every request, so a running server can be made to misbehave: "lists" (the
whole lists answer 500), "empty" (they come back empty), "slow" (they take six seconds), "cut" (live streams end after
a few seconds), "freeze" (they stop sending but stay open), "refuse" (every stream answers 403), "" (none).
--big N adds N films in 40 more groups, to time a long list. --epg-step MIN makes the guide's programmes that long
(30 by default), so a reminder can be waited for. Every third channel keeps seven days of programmes; films have two
sound tracks and subtitles.
Channels whose number is a multiple of 7 have no guide.
Names and groups look like a real panel's ("FR: TF-Un FHD", "|FR| SPORT ★", unsorted, one empty group), so the
app's tidying and A to Z order can be seen. All titles are invented.
"""
import argparse
import base64
import json
import os
import re
import shutil
import subprocess
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

HERE = os.path.dirname(os.path.abspath(__file__))
MEDIA = os.path.join(HERE, "media")
USER, PASSWORD = "demo", "demo"
# A code-only account, as some providers hand out: one code, used as both the user name and the password.
ACCOUNTS = {(USER, PASSWORD), ("code1234", "code1234")}

# Sent in this (unsorted) order, decorated as panels do. Category 6 is empty.
LIVE_CATEGORIES = [("3", "|FR| SPORT ★"), ("1", "FR | Généralistes"), ("5", "FR | Cinéma"), ("2", "★ Information ★"),
                   ("6", "FR | Vide"), ("4", "01 - Jeunesse"), ("7", "FR | SPORT HD"), ("8", "UK | Entertainment"),
                   ("9", "BE | Généralistes"), ("20", "Bouquet")]

# Hard cases for TV's shelves: the same channel in other qualities and in a second group, a channel abroad with a
# home channel's name, a country written in front of a name, decorated names, names with nothing left once cleaned,
# names that only look alike, and no logo. Their stream ids follow the regular ones.
LIVE_HARD = [
    ("7", "FR: Sport Un HD"), ("7", "FR: Sport Un SD"), ("7", "Foot Max 4K"), ("3", "|FR| Sport Un FHD"),
    ("8", "UK: Antenne 2"), ("8", "BBC Drama HD"), ("9", "La Une HD"), ("9", "La Une SD"),
    ("20", "UK: Sky Nouvelles"), ("20", "★ M6 HD ★"), ("20", "M6"), ("20", "***"), ("20", "***"),
    ("1", "France 2 HD"), ("1", "France 24"), ("1", "France 3 Alpes"),
]
VOD_CATEGORIES = [("12", "VOD | Comédie"), ("10", "VOD | Nouveautés 2024"), ("13", "VOD | Animation"),
                  ("11", "VOD | Action")]
SERIES_CATEGORIES = [("21", "Séries US"), ("20", "Séries françaises"), ("22", "Documentaires")]
LIVE_NAMES = {
    "1": ["TF-Un", "Antenne 2", "Canal Trois", "Hexa", "Cinquième", "Arte-Fact", "Huit", "Neuf"],
    "2": ["Info Continue", "Flash 24", "Le Direct", "Monde Info", "Éco News", "Parlement", "Météo+", "Planète Info"],
    "3": ["Sport Un", "Foot Max", "Rugby TV", "Tennis Live", "Moto GP+", "Basket Zone", "Golf & Co", "Équipe 21"],
    "4": ["Toon Kids", "Petits Loups", "Gulli-Gulli", "Kidz", "Ludo", "Mini Club", "Junior", "Bambino"],
    "5": ["Ciné Frisson", "Ciné Émotion", "Ciné Club", "Polar TV", "Ciné Famille", "Ciné Classic", "Action+",
          "Ciné Nuit"],
}
LIVE_STYLES = ["FR: {} FHD", "FR: {} HD", "|FR| {} ᴴᴰ", "FR - {}", "{} 4K", "FR: {} (SD)", "FR: {}", "VF: {} HEVC"]
FILM_WORDS = ["L'Horizon", "Les Ombres", "Le Dernier Été", "Nuit Blanche", "La Traversée", "Le Phare", "Minuit",
              "Les Marées", "Le Secret", "La Frontière", "Le Silence", "Les Étoiles", "Le Labyrinthe", "L'Envol",
              "Le Grand Saut", "La Promesse"]
FILM_ENDS = ["", " final", " de Lisbonne", " rouge", " du Nord", " infini", " d'hiver", " — Origines"]
FILM_STYLES = ["FR: {} ({})", "{} - {}", "|VF| {} ({}) 4K", "VOSTFR - {} ({})", "{} ({}) FHD", "{} ({})"]
SERIES_NAMES = ["Les Gardiens", "Brigade Nord", "Hôtel Riviera", "Le Bureau d'à côté", "Station Alpha", "Les Héritiers",
                "Code Rouge", "Mers du Sud", "Les Volcans", "Planète Bleue", "Terres Sauvages", "Le Ciel vu d'en haut",
                "Docteurs de garde", "Les Inséparables", "Cuisine & Cie", "Dossier 13", "Les Rivages", "Exode"]
GENRES = ["Drame", "Action, Aventure", "Comédie", "Thriller", "Animation, Famille", "Science-fiction"]

PROGRAMMES = ["Le journal", "Météo", "Magazine du soir", "Film : La grande traversée", "Dessins animés",
              "Match en direct", "Documentaire : les océans", "Jeu télévisé", "Série : Saison 2, épisode 4"]

COLOURS = ["0x3B5BDB", "0x9C36B5", "0xE8590C", "0x2B8A3E", "0xC2255C", "0x1098AD", "0x5F3DC4", "0xF08C00"]


def build_catalogue():
    live, vod, series, episodes = [], [], [], {}
    now = int(time.time())
    n = 0
    for cat_id in ["1", "2", "3", "4", "5"]:
        for i in range(1, 9):
            n += 1
            name = LIVE_STYLES[n % len(LIVE_STYLES)].format(LIVE_NAMES[cat_id][i - 1])
            live.append({
                "num": n, "name": name, "stream_type": "live", "stream_id": 100 + n,
                "stream_icon": f"/img/logo{n % 8}.png" if n % 5 else "", "epg_channel_id": f"chan{n}.fr",
                "added": "1700000000", "category_id": cat_id, "custom_sid": "", "tv_archive": 1 if n % 3 == 0 else 0,
                "direct_source": "", "tv_archive_duration": 7 if n % 3 == 0 else 0,
            })
    for cat_id, name in LIVE_HARD:
        n += 1
        live.append({
            "num": n, "name": name, "stream_type": "live", "stream_id": 100 + n, "stream_icon": "",
            "epg_channel_id": "", "added": "1700000000", "category_id": cat_id, "custom_sid": "", "tv_archive": 0,
            "direct_source": "", "tv_archive_duration": 0,
        })
    n = 0
    for cat_id in ["10", "11", "12", "13"]:
        for i in range(1, 13):
            n += 1
            title = FILM_WORDS[(n * 5) % len(FILM_WORDS)] + FILM_ENDS[(n * 3) % len(FILM_ENDS)]
            year = 2024 if cat_id == "10" else 2008 + (n * 7) % 16
            rating = round(5 + ((n * 37) % 45) / 10, 1)
            # Nouveautés were added in the last days, the rest over the last year.
            added = now - (n * 5 * 3600 if cat_id == "10" else 86400 * ((n * 11) % 330 + 20))
            vod.append({
                "num": n, "name": FILM_STYLES[n % len(FILM_STYLES)].format(title, year), "stream_type": "movie",
                "stream_id": 5000 + n, "stream_icon": f"/img/poster{n % 8}.png", "rating": str(rating),
                "rating_5based": rating / 2, "added": str(added), "category_id": cat_id,
                "container_extension": "mp4", "custom_sid": "", "direct_source": "",
            })
    n = 0
    for cat_id, cat_name in sorted(SERIES_CATEGORIES):
        for i in range(1, 7):
            n += 1
            sid = 800 + n
            series.append({
                "num": n, "name": ("FR: " if n % 3 == 0 else "") + SERIES_NAMES[n - 1] + (" (VOSTFR)" if n % 4 == 0 else ""),
                "series_id": sid, "cover": f"/img/poster{(n + 3) % 8}.png",
                "plot": "Une série inventée pour tester LaunchOS TV, avec un résumé assez long pour voir comment "
                        "le texte se coupe sur deux ou trois lignes.",
                "cast": "Camille Martin, Hugo Bernard", "director": "", "genre": GENRES[n % len(GENRES)],
                "releaseDate": f"{2015 + n % 9}-01-01", "last_modified": str(now - 86400 * ((n * 13) % 200 + 1)),
                "rating": str(round(6 + (n * 17 % 35) / 10, 1)), "rating_5based": 3.5,
                "backdrop_path": [f"/img/backdrop{n % 8}.png"],
                "youtube_trailer": "", "episode_run_time": "42", "category_id": cat_id,
            })
            seasons = {}
            for s in range(1, 2 + n % 3):
                seasons[str(s)] = [{
                    "id": str(90000 + sid * 100 + s * 10 + e), "episode_num": e,
                    "title": f"S{s:02d}E{e:02d} – Épisode {e}", "container_extension": "mp4",
                    "info": {"duration_secs": 2520, "duration": "00:42:00", "plot": f"Résumé de l'épisode {e}.",
                             "movie_image": f"/img/poster{e % 8}.png", "rating": "7"},
                    "custom_sid": "", "added": "1700000000", "season": s, "direct_source": "",
                } for e in range(1, 7)]
            episodes[sid] = seasons
    return live, vod, series, episodes


LIVE, VOD, SERIES, EPISODES = build_catalogue()

TNT = ["TF1", "France 2", "France 3", "France 4", "France 5", "M6", "Arte", "LCP", "W9", "TMC", "TFX", "Gulli",
       "BFM TV", "CNEWS", "LCI", "franceinfo:", "CSTAR", "T18", "NOVO19", "TF1 Séries Films", "L'Équipe", "6ter",
       "RMC Story", "RMC Découverte", "RMC Life", "Paris Première"]


def add_extra():
    LIVE_CATEGORIES.extend([("90", "FR | Adultes +18"), ("93", "FR | TNT")])
    VOD_CATEGORIES.append(("91", "VOD | XXX"))
    SERIES_CATEGORIES.append(("92", "Séries Adultes"))

    def channel(sid, name, cat, **more):
        LIVE.append(dict({"num": sid, "name": name, "stream_type": "live", "stream_id": sid, "stream_icon": "",
                          "epg_channel_id": "", "added": "1700000000", "category_id": cat}, **more))
    for i in range(1, 4):
        channel(300 + i, f"FR: Interdit {i} HD", "90")
    channel(304, "FR: Marquee Nuit HD", "1", is_adult="1")
    order = sorted(range(len(TNT)), key=lambda i: (i * 7) % len(TNT))
    for k, i in enumerate(order):
        channel(401 + k, f"FR: {TNT[i]} HD", "93")
    for k, name in enumerate(["FR: Canal+ HD", "FR: C8 HD", "FR: TF1 SD", "FR: M6 4K"]):
        channel(451 + k, name, "93")
    now = int(time.time())
    for i in range(1, 4):
        film = dict(VOD[0], num=900 + i, stream_id=5900 + i, name=f"FR: Film interdit {i} (2024)", category_id="91",
                    added=str(now - i))
        VOD.append(film)
    show = dict(SERIES[0], num=99, series_id=851, name="FR: Série interdite", category_id="92", last_modified=str(now))
    SERIES.append(show)
    EPISODES[851] = {"1": [dict(e, id=str(99000 + n)) for n, e in enumerate(EPISODES[801]["1"])]}


def add_big(count):
    now = int(time.time())
    for g in range(40):
        VOD_CATEGORIES.append((str(1000 + g), f"VOD | Collection {g + 1}"))
    for i in range(count):
        title = FILM_WORDS[i % len(FILM_WORDS)] + FILM_ENDS[i // 16 % len(FILM_ENDS)]
        VOD.append({
            "num": 100 + i, "name": f"FR: {title} {i} ({1970 + i % 54})", "stream_type": "movie",
            "stream_id": 100000 + i, "stream_icon": f"/img/poster{i % 8}.png", "rating": "6.5", "rating_5based": 3.2,
            "added": str(now - 86400 * 30 - i * 600), "category_id": str(1000 + i % 40), "container_extension": "mp4",
            "custom_sid": "", "direct_source": "",
        })


def make_media():
    """Test clips and images, made once: a live-style TS, a seekable MP4, and coloured PNGs."""
    os.makedirs(MEDIA, exist_ok=True)
    ff = shutil.which("ffmpeg")
    if not ff:
        sys.exit("ffmpeg is needed to make the test media (brew install ffmpeg)")

    def run(*args):
        subprocess.run([ff, "-hide_banner", "-loglevel", "error", "-y", *args], check=True)

    ts = os.path.join(MEDIA, "live.ts")
    if not os.path.exists(ts):
        run("-f", "lavfi", "-i", "testsrc2=size=1280x720:rate=25", "-f", "lavfi", "-i", "sine=frequency=440",
            "-t", "600", "-c:v", "libx264", "-preset", "veryfast", "-g", "50", "-pix_fmt", "yuv420p",
            "-c:a", "aac", "-b:a", "96k", "-f", "mpegts", ts)
    mp4 = os.path.join(MEDIA, "movie.mp4")
    if not os.path.exists(mp4):
        run("-f", "lavfi", "-i", "smptehdbars=size=1280x720:rate=25", "-f", "lavfi", "-i",
            "sine=frequency=660", "-t", "300", "-c:v", "libx264", "-preset", "veryfast", "-g", "50",
            "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "96k", "-movflags", "+faststart", mp4)
    tracks = os.path.join(MEDIA, "tracks.mp4")
    if not os.path.exists(tracks):
        srt = os.path.join(MEDIA, "tracks.srt")
        with open(srt, "w", encoding="utf-8") as f:
            for n in range(60):
                f.write(f"{n + 1}\n00:{n * 5 // 60:02d}:{n * 5 % 60:02d},000 --> 00:{n * 5 // 60:02d}:{n * 5 % 60 + 4:02d},000\n"
                        f"Sous-titre {n + 1}\n\n")
        run("-i", mp4, "-f", "lavfi", "-t", "300", "-i", "sine=frequency=330", "-i", srt, "-map", "0:v", "-map", "0:a",
            "-map", "1:a", "-map", "2:s", "-c:v", "copy", "-c:a", "aac", "-b:a", "96k", "-c:s", "mov_text",
            "-metadata:s:a:0", "language=fra", "-metadata:s:a:1", "language=eng", "-metadata:s:s:0", "language=fra",
            "-movflags", "+faststart", tracks)
    for i, c in enumerate(COLOURS):
        logo = os.path.join(MEDIA, f"logo{i}.png")
        if not os.path.exists(logo):
            run("-f", "lavfi", "-i", f"color=c={c}:size=256x256", "-frames:v", "1", logo)
        backdrop = os.path.join(MEDIA, f"backdrop{i}.png")
        if not os.path.exists(backdrop):
            run("-f", "lavfi", "-i", f"gradients=size=1280x720:c0={c}:c1=0x05060A:c2={COLOURS[(i + 3) % 8]}:"
                "nb_colors=3:x0=0:y0=0:x1=1280:y1=720:speed=0", "-frames:v", "1", backdrop)
        poster = os.path.join(MEDIA, f"poster{i}.png")
        if not os.path.exists(poster):
            run("-f", "lavfi", "-i", f"gradients=size=300x450:c0={c}:c1=0x101218:nb_colors=2:speed=0",
                "-frames:v", "1", poster)


def absolute(base, item, keys):
    out = dict(item)
    for k in keys:
        if isinstance(out.get(k), str) and out[k].startswith("/img/"):
            out[k] = base + out[k]
        elif isinstance(out.get(k), list):
            out[k] = [base + v if isinstance(v, str) and v.startswith("/img/") else v for v in out[k]]
    return out


class Handler(BaseHTTPRequestHandler):
    server_version = "XtreamMock/1.0"
    episodes_as_list = False
    redirect = False
    plain_epg = False
    epg_step = 30

    def log_message(self, fmt, *args):
        sys.stderr.write("%s %s\n" % (time.strftime("%H:%M:%S"), fmt % args))

    def send_json(self, obj):
        body = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def fault(self):
        try:
            with open(self.faults) as f:
                return f.read().strip()
        except (OSError, TypeError):
            return ""

    def base(self):
        return "http://" + (self.headers.get("Host") or "127.0.0.1")

    def do_GET(self):
        url = urlparse(self.path)
        if url.path == "/player_api.php":
            return self.api(parse_qs(url.query))
        m = re.fullmatch(r"/(live|movie|series)/([^/]+)/([^/]+)/(\d+)\.(\w+)", url.path)
        if m:
            kind, user, password, _id, _ext = m.groups()
            if (user, password) not in ACCOUNTS:
                self.send_error(401)
                return
            if self.fault() == "refuse":
                self.send_error(403)
                return
            if self.redirect and "r=1" not in url.query:
                self.send_response(302)
                self.send_header("Location", self.base() + url.path + "?r=1")
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            return self.media("live.ts" if kind == "live" else "tracks.mp4", live=kind == "live")
        m = re.fullmatch(r"/timeshift/([^/]+)/([^/]+)/(\d+)/(\d{4}-\d\d-\d\d:\d\d-\d\d)/(\d+)\.(\w+)", url.path)
        if m:
            if (m.group(1), m.group(2)) not in ACCOUNTS:
                self.send_error(401)
                return
            return self.media("live.ts", live=True)
        m = re.fullmatch(r"/img/(\w+\.png)", url.path)
        if m:
            return self.media(m.group(1))
        self.send_error(404)

    def api(self, q):
        user, password = q.get("username", [""])[0], q.get("password", [""])[0]
        if (user, password) not in ACCOUNTS:
            return self.send_json({"user_info": {"auth": 0}})
        action = q.get("action", [""])[0]
        cat = q.get("category_id", [None])[0]
        base = self.base()
        if action == "":
            now = int(time.time())
            return self.send_json({
                "user_info": {"username": user, "password": password, "message": "", "auth": 1,
                              "status": "Active", "exp_date": str(now + 86400 * 120), "is_trial": "0",
                              "active_cons": "0", "created_at": str(now - 86400 * 30), "max_connections": "1",
                              "allowed_output_formats": ["m3u8", "ts"]},
                "server_info": {"url": "10.0.2.2", "port": "8080", "https_port": "", "server_protocol": "http",
                                "rtmp_port": "", "timezone": "Europe/Paris", "timestamp_now": now,
                                "time_now": time.strftime("%Y-%m-%d %H:%M:%S")},
            })
        if action == "get_live_categories":
            return self.send_json([{"category_id": i, "category_name": n, "parent_id": 0} for i, n in LIVE_CATEGORIES])
        if action == "get_vod_categories":
            return self.send_json([{"category_id": i, "category_name": n, "parent_id": 0} for i, n in VOD_CATEGORIES])
        if action == "get_series_categories":
            return self.send_json([{"category_id": i, "category_name": n, "parent_id": 0}
                                   for i, n in SERIES_CATEGORIES])
        if action in ("get_live_streams", "get_vod_streams", "get_series"):
            fault = self.fault()
            if fault == "lists":
                self.send_error(500)
                return
            if fault == "slow":
                time.sleep(6)
            if fault == "empty":
                return self.send_json([])
        if action == "get_live_streams":
            return self.send_json([absolute(base, s, ["stream_icon"]) for s in LIVE if cat in (None, s["category_id"])])
        if action == "get_vod_streams":
            return self.send_json([absolute(base, s, ["stream_icon"]) for s in VOD if cat in (None, s["category_id"])])
        if action == "get_series":
            return self.send_json([absolute(base, s, ["cover", "backdrop_path"]) for s in SERIES if cat in (None, s["category_id"])])
        if action == "get_series_info":
            sid = int(q.get("series_id", ["0"])[0])
            info = next((s for s in SERIES if s["series_id"] == sid), None)
            if info is None:
                return self.send_json({"seasons": [], "info": {}, "episodes": []})
            seasons = EPISODES[sid]
            eps = {k: [dict(e, info=absolute(base, e["info"], ["movie_image"])) for e in v] for k, v in seasons.items()}
            return self.send_json({
                "seasons": [{"season_number": int(k), "name": f"Saison {k}", "episode_count": str(len(v)),
                             "cover": base + info["cover"]} for k, v in seasons.items()],
                "info": absolute(base, info, ["cover", "backdrop_path"]),
                "episodes": [e for v in eps.values() for e in v] if self.episodes_as_list else eps,
            })
        if action == "get_vod_info":
            vid = int(q.get("vod_id", ["0"])[0])
            film = next((v for v in VOD if v["stream_id"] == vid), None)
            if film is None:
                return self.send_json({"info": [], "movie_data": []})
            n = vid - 5000
            return self.send_json({
                "info": {
                    "movie_image": base + film["stream_icon"], "backdrop_path": [base + f"/img/backdrop{n % 8}.png"],
                    "plot": "Un film inventé pour tester LaunchOS TV. Quand la nuit tombe sur la ville, une équipe "
                            "improbable doit tout risquer pour retrouver ce qui a disparu, avant l'aube.",
                    "genre": GENRES[n % len(GENRES)], "director": "Claire Dubois",
                    "cast": "Léa Moreau, Karim Haddad, Paul Lefèvre", "releasedate": f"{film['name'][-5:-1]}-03-15"
                    if film["name"].endswith(")") else "2020-03-15",
                    "duration_secs": 5400 + (n * 300) % 2700, "duration": "", "rating": film["rating"],
                    "youtube_trailer": "aaaaaaaaaaa" if n % 2 else "", "tmdb_id": "",
                },
                "movie_data": {"stream_id": vid, "name": film["name"], "added": film["added"],
                               "category_id": film["category_id"], "container_extension": "mp4"},
            })
        if action == "get_short_epg":
            return self.send_json({"epg_listings": self.short_epg(int(q.get("stream_id", ["0"])[0]),
                                                                   int(q.get("limit", ["4"])[0]))})
        return self.send_json([])

    def short_epg(self, stream_id, limit):
        n = stream_id - 100
        if n <= 0 or n % 7 == 0:
            return []
        step = self.epg_step * 60
        start = int(time.time()) // step * step
        out = []
        for i in range(max(1, min(limit, 10))):
            title = PROGRAMMES[(n + start // step + i) % len(PROGRAMMES)]
            desc = f"{title}, sur la chaîne {n}."
            enc = (lambda t: t) if self.plain_epg else (lambda t: base64.b64encode(t.encode()).decode())
            a, b = start + i * step, start + (i + 1) * step
            out.append({"id": str(n * 100 + i), "epg_id": str(n), "title": enc(title), "lang": "fr",
                        "start": time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(a)),
                        "end": time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(b)),
                        "description": enc(desc), "channel_id": f"chan{n}.fr",
                        "start_timestamp": str(a), "stop_timestamp": str(b)})
        return out

    def media(self, name, live=False):
        path = os.path.join(MEDIA, name)
        if not os.path.exists(path):
            self.send_error(404)
            return
        size = os.path.getsize(path)
        ctype = {"ts": "video/mp2t", "mp4": "video/mp4", "png": "image/png"}[name.rsplit(".", 1)[1]]
        start, end = 0, size - 1
        rng = self.headers.get("Range")
        if rng and not live:
            m = re.fullmatch(r"bytes=(\d*)-(\d*)", rng.strip())
            if m and m.group(1):
                start = int(m.group(1))
                end = int(m.group(2)) if m.group(2) else size - 1
            self.send_response(206)
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        else:
            self.send_response(200)
        self.send_header("Content-Type", ctype)
        if not live:
            self.send_header("Accept-Ranges", "bytes")
            self.send_header("Content-Length", str(end - start + 1))
        self.end_headers()
        try:
            with open(path, "rb") as f:
                f.seek(start)
                left = end - start + 1
                sent = 0
                if live and self.fault() == "cut":
                    left = min(left, 60_000)
                while left > 0:
                    chunk = f.read(min(65536, left))
                    if not chunk:
                        break
                    self.wfile.write(chunk)
                    left -= len(chunk)
                    sent += len(chunk)
                    while live and sent > 400_000 and self.fault() == "freeze":
                        time.sleep(0.5)
                    if live:
                        time.sleep(0.05)   # roughly real time for a live channel, so it does not end at once
        except (BrokenPipeError, ConnectionResetError):
            pass


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--port", type=int, default=8080)
    p.add_argument("--episodes-as-list", action="store_true")
    p.add_argument("--redirect", action="store_true")
    p.add_argument("--plain-epg", action="store_true")
    p.add_argument("--extra", action="store_true")
    p.add_argument("--big", type=int, default=0)
    p.add_argument("--epg-step", type=int, default=30)
    p.add_argument("--faults")
    a = p.parse_args()
    make_media()
    if a.extra:
        add_extra()
    if a.big:
        add_big(a.big)
    Handler.epg_step = max(1, a.epg_step)
    Handler.faults = a.faults
    Handler.episodes_as_list = a.episodes_as_list
    Handler.redirect = a.redirect
    Handler.plain_epg = a.plain_epg
    print(f"Fake Xtream server on http://127.0.0.1:{a.port} (emulator: http://10.0.2.2:{a.port}), accounts demo / demo and code1234")
    ThreadingHTTPServer(("127.0.0.1", a.port), Handler).serve_forever()


if __name__ == "__main__":
    main()
