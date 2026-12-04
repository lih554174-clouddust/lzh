"""Launch from repository root; reads ignored local config, never prints credentials."""
from pathlib import Path
import yaml,os,subprocess
root=Path(__file__).resolve().parents[2]
cfg=yaml.safe_load((root/'web/web-app/src/main/resources/application.yml').read_text(encoding='utf-8'))
env=dict(os.environ,LEASE_JWT_SECRET=cfg['lease']['jwt-secret'])
with (root/'frontend/evidence/week2/backend-local.log').open('w',encoding='utf-8') as log:
 subprocess.run(['java','-jar',str(root/'web/web-app/target/web-app-1.0-SNAPSHOT.jar')],env=env,stdout=log,stderr=subprocess.STDOUT)
