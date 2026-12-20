"""Generate a static page beside the verified repo directory. Requires qrcode[pil]."""
from pathlib import Path
import subprocess
import sys
import qrcode

repo = Path(sys.argv[1]).resolve()
fingerprint = sys.argv[2].replace(":", "").upper()
subprocess.run([sys.executable, str(Path(__file__).with_name("verify-index.py")),
                str(repo), fingerprint, sys.argv[3]], check=True)
if sys.argv[4:] == ["--preview"]:
    base, heading = "https://example.invalid/fdroid/repo/", "Test only · Unpublished"
elif sys.argv[4:] == ["--stable"]:
    base, heading = "https://fadeinflames.github.io/game-of-incidents-android/fdroid/repo/", "Game of Incidents"
else:
    raise SystemExit("Specify --preview or --stable")
url = base + "?fingerprint=" + fingerprint
qrcode.make(url).save(repo.parent / "repo-qr.png")
(repo.parent / "index.html").write_text(f"""<!doctype html>
<html lang="ru"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>{heading} · F-Droid</title>
<style>body{{margin:6vh auto;padding:1rem;max-width:38rem;font:18px/1.5 system-ui;background:#f1f0e9;color:#141617}}
code{{overflow-wrap:anywhere}}a{{color:#8a3900}}img{{display:block;max-width:100%}}</style>
<h1>{heading}</h1><p>Откройте F-Droid → Настройки → Репозитории. Добавьте адрес или отсканируйте QR-код.</p>
<p><code>{base}</code></p><p>Сравните отпечаток ключа репозитория SHA-256 с опубликованным владельцем.</p>
<p><code>{fingerprint}</code></p><a href="{url}">Подключить в F-Droid</a>
<img width="360" alt="QR-код добавления репозитория F-Droid" src="repo-qr.png">
</html>""", encoding="utf-8")
