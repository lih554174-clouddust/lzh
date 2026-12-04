"""Real services only. Test OTP is seeded in Redis; no SMS is sent."""
import json, time, statistics, datetime, pathlib, requests, redis, yaml, os
ROOT = pathlib.Path(__file__).resolve().parents[2]
cfg = yaml.safe_load((ROOT/'web/web-app/src/main/resources/application.yml').read_text(encoding='utf-8'))
rc = cfg['spring']['data']['redis']
r = redis.Redis(host=rc['host'], port=rc['port'], password=rc.get('password'), socket_timeout=5)
base = 'http://127.0.0.1:5173/app/'
results = []
def call(s, path, expected=200, body=None, **query):
    start=time.perf_counter()
    res=s.post(base+path,json=body,timeout=20) if body is not None else s.get(base+path,params=query,timeout=20)
    data=res.json()
    results.append({'path':path,'expected':expected,'actual':data.get('code'),'ms':round((time.perf_counter()-start)*1000,2)})
    assert data.get('code')==expected, (path,data)
    return data.get('data')
def login(phone):
    s=requests.Session();key='app:login:'+phone
    r.set(key,'381135',ex=120)
    try:
        call(s,'login',506,body={'phone':phone,'code':'000000'})
        token=call(s,'login',body={'phone':phone,'code':'381135'})
        assert not r.exists(key), 'Successful SMS login must consume its OTP'
        s.headers['access-token']=token
    finally:r.delete(key)
    return s
try:
    assert r.ping()
    call(requests.Session(),'room/pageItem',501,current=1,size=9)
    a=login('19900001135'); b=login('19900001136')
    call(a,'info')
    provinces=call(a,'region/province/list')
    call(a,'payment/list')
    rooms=call(a,'room/pageItem',current=1,size=9)
    print('Room total:',rooms['total'],flush=True)
    room=call(a,'room/getDetailById',id=rooms['records'][0]['id'])
    print('Image URLs:',[g['url'] for g in room.get('graphVoList',[])][:2],flush=True)
    call(a,'history/pageItem',current=1,size=9)
    call(a,'agreement/listItem')
    payload={'apartmentId':room['apartmentId'],'name':'联调测试用户','phone':'19900001135','appointmentTime':(datetime.datetime.now()+datetime.timedelta(days=1)).strftime('%Y-%m-%d %H:%M:%S'),'additionalInfo':'week2-live-test','appointmentStatus':1}
    call(a,'appointment/saveOrUpdate',202,body={**payload,'phone':'123'})
    call(a,'appointment/saveOrUpdate',body=payload)
    rows=call(a,'appointment/listItem')
    aid=max(x['id'] for x in rows)
    call(a,'appointment/getDetailById',id=aid)
    call(b,'appointment/getDetailById',403,id=aid)
    call(b,'appointment/saveOrUpdate',403,body={'id':aid,'appointmentStatus':2})
    call(a,'appointment/saveOrUpdate',body={'id':aid,'appointmentStatus':2})
    assert call(a,'appointment/getDetailById',id=aid)['appointmentStatus']==2
    call(a,'appointment/saveOrUpdate',202,body={'id':aid,'appointmentStatus':2})
    times=[]
    for i in range(33):
        call(a,'room/pageItem',current=1,size=9)
        if i>=3:times.append(results[-1]['ms'])
    perf={'samples':30,'warmup':3,'data_total':rooms['total'],'mean_ms':round(statistics.mean(times),2),'p95_ms':sorted(times)[28]}
    print('Performance',perf,flush=True)
finally:
    out={'date':datetime.datetime.now().isoformat(),'mode':'live HTTP via Vite proxy to Spring Boot / real MySQL + Redis; test OTP seeded, SMS provider excluded','results':results,'performance':globals().get('perf'),'appointment_id':globals().get('aid')}
    (ROOT/os.getenv('LIVE_API_RESULT','frontend/evidence/week2/live-api-results.json')).write_text(json.dumps(out,ensure_ascii=False,indent=2),encoding='utf-8')
    print('Checks',len(results),'passed',sum(x['actual']==x['expected'] for x in results))
