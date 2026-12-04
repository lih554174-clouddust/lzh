"""Apply the additive account migration once using ignored local credentials."""
from pathlib import Path
import yaml,subprocess,os,re
root=Path(__file__).resolve().parents[2]
c=yaml.safe_load((root/'web/web-app/src/main/resources/application.yml').read_text(encoding='utf-8'))['spring']['datasource']
host,port,db=re.search(r'jdbc:mysql://([^:/]+):(\d+)/([^?]+)',c['url']).groups()
env=dict(os.environ,MYSQL_PWD=str(c['password']))
def sql(q):
 p=subprocess.run(['mysql','-h',host,'-P',port,'-u',str(c['username']),'-N',db,'-e',q],env=env,text=True,capture_output=True,check=True)
 return p.stdout.strip()
if sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='user_info' AND column_name='username'")=='0':
 sql((root/'web/web-app/src/main/resources/db/migration/V20261204__account_login.sql').read_text(encoding='utf-8'))
 print('Applied additive migration; existing users retained')
else:print('username already exists; no migration applied')
print(sql("SELECT COLUMN_NAME,COLUMN_TYPE FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='user_info' AND column_name IN ('username','password')"))
