from pathlib import Path
import yaml,redis,subprocess,os
root=Path(__file__).resolve().parents[2]
cfg=yaml.safe_load((root/'web/web-app/src/main/resources/application.yml').read_text(encoding='utf-8'))['spring']['data']['redis']
r=redis.Redis(host=cfg['host'],password=cfg.get('password'),socket_timeout=5)
key='app:login:19900001135';r.set(key,'381135',ex=180)
try:
 env=dict(os.environ)
 subprocess.run(['node','frontend/tests/live-browser.cjs'],cwd=root,env=env,check=True)
finally:r.delete(key)
