import subprocess,time,re,os,json,urllib.request as U,html
LOG=open('shots/steps.txt','w')
def say(*a): print(*a,flush=True); print(*a,file=LOG,flush=True)
def ok(n,c,extra=''): say('PASS' if c else 'FAIL',n,'' if c else extra)
P='com.lumenchat.app'; C=json.load(open('firebase-applet-config.json'))
ROOT=f"http://localhost:8080/v1/projects/{C['projectId']}/databases/{C['firestoreDatabaseId']}/documents"
def sh(c): return subprocess.run('adb '+c,shell=True,capture_output=True,text=True,errors='replace').stdout
def shot(n): time.sleep(1); subprocess.run(f'adb exec-out screencap -p > shots/{n}.png',shell=True)
def nodes():
    sh('shell uiautomator dump /sdcard/u.xml'); x=sh('shell cat /sdcard/u.xml'); r=[]
    for n in re.findall(r'<node[^>]*>',x):
        t=[html.unescape(v) for v in re.findall(r' (?:text|content-desc)="([^"]*)"',n) if v]; a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]+)"',n).group(1))))
        for v in t: r.append((v,(a[0]+a[2])//2,(a[1]+a[3])//2))
    return r
def see(t,w=12):
    e=time.time()+w
    while True:
        for v,x,y in nodes():
            if v==t or (t.endswith('*') and v.startswith(t[:-1])): return x,y
        if time.time()>e: return None
        time.sleep(1)
def gone(t,w=15):
    e=time.time()+w
    while time.time()<e:
        if not any(v==t or (t.endswith('*') and v.startswith(t[:-1])) for v,_,_ in nodes()): return True
        time.sleep(1)
    return False
def tap(t,w=12):
    p=see(t,w)
    if not p: say('NOT FOUND',t); shot('missing-'+re.sub(r'\W','_',t)); return
    sh(f'shell input tap {p[0]} {p[1]}'); time.sleep(1.2); return p
def start(): sh(f'shell am force-stop {P}'); sh(f'shell am start -W -n {P}/.MainActivity'); time.sleep(5)
def req(m,path,body=None,auth=True,q=''):
    r=U.Request(ROOT+path+q,method=m,data=json.dumps(body).encode() if body is not None else None,headers={'content-type':'application/json',**({'authorization':'Bearer owner'} if auth else {})})
    try: return json.loads(U.urlopen(r).read() or '{}')
    except U.HTTPError as e: return {'status':e.code}
def docs(path): return {d['name'].split('/')[-1]:{k:list(v.values())[0] for k,v in d['fields'].items()} for d in req('GET',path,q='?pageSize=300').get('documents',[])}
def users():
    r=U.Request(f"http://localhost:9099/identitytoolkit.googleapis.com/v1/projects/{C['projectId']}/accounts:query",data=b'{}',headers={'authorization':'Bearer owner','content-type':'application/json'})
    return {u['localId'] for u in json.loads(U.urlopen(r).read()).get('userInfo',[])}
def until(f,w=20):
    e=time.time()+w
    while time.time()<e:
        v=f()
        if v: return v
        time.sleep(1)
    return f()
def ask(t,wait=True):
    tap('New Chat'); tap('Ask Lumen AI'); sh("shell input text '"+t.replace(' ','%s')+"'"); time.sleep(1); tap('Send message')
    if wait:
        until(lambda: see('Read aloud',0) or see('Retry*',0),45); time.sleep(1)
    sh('shell input keyevent 4') if 'mInputShown=true' in sh('shell dumpsys input_method') else None
def menu(): tap('Open chat history')
def close(): sh('shell input tap 1050 1200'); time.sleep(1)
def msgs(u,c): return sorted(docs(f'/users/{u}/chats/{c}/messages').values(),key=lambda m:m['createdAt'])
def byTitle(u,t): return next((i for i,c in docs(f'/users/{u}/chats').items() if c['title'].startswith(t)),None)
def webchat(u,cid,title,texts):
    now=lambda:time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime())
    req('PATCH',f'/users/{u}/chats/{cid}',{'fields':{'ownerId':{'stringValue':u},'title':{'stringValue':title},'messageCount':{'integerValue':len(texts)},'createdAt':{'timestampValue':now()},'updatedAt':{'timestampValue':now()}}})
    for i,t in enumerate(texts):
        webmsg(u,cid,i,t)
def webmsg(u,cid,i,t):
    req('PATCH',f'/users/{u}/chats/{cid}/messages/m{i}',{'fields':{'ownerId':{'stringValue':u},'chatId':{'stringValue':cid},'role':{'stringValue':'assistant' if i%2 else 'user'},'content':{'stringValue':t},'attachments':{'arrayValue':{}},'isError':{'booleanValue':False},'createdAt':{'timestampValue':time.strftime(f'%Y-%m-%dT%H:%M:%S.{i:03d}Z',time.gmtime())}}})
def main():
    ok('rules block strangers',req('PATCH','/users/x/chats/y',{'fields':{}},auth=False).get('status')==403)
    time.sleep(20); sh('shell settings put global hide_error_dialogs 1'); sh('shell cmd uimode night yes'); sh('shell settings put global lumen_user ali')
    say(sh('install -r old.apk')); start(); ask('say apple'); ask('say banana')
    menu(); ok('old app has chats',see('say apple') and see('say banana'))
    say(sh('install -r new.apk')); start(); menu()
    ok('chats survive the update',see('say apple') and see('say banana')); shot('01-guest-menu')
    tap('say apple'); ok('messages survive the update',see('Read aloud')); shot('02-old-chat'); menu()
    ok('nothing in cloud as guest',not users())
    tap('Sign in with Google'); shot('03a-message'); ok('message shown',see('Signed in.*')); menu(); ok('signed in name shown',see('Test ali',20)); shot('03-signed-in')
    u=until(users); u=next(iter(u),None); say('uid',bool(u))
    until(lambda: byTitle(u,'say apple') and byTitle(u,'say banana') and len(msgs(u,byTitle(u,'say banana')))>=2)
    a=byTitle(u,'say apple'); m=msgs(u,a); ok('old chats uploaded in order',[x['role'] for x in m]==['user','assistant'] and m[0]['content']=='say apple',str(m)[:600])
    cs=docs(f'/users/{u}/chats'); ok('chat order kept',cs[a]['updatedAt']<cs[byTitle(u,'say banana')]['updatedAt'])
    close(); ok('open chat stayed open',see('Read aloud'))
    menu(); ask('say cherry'); c=until(lambda: byTitle(u,'say cherry')); m=until(lambda: (lambda z:z if len(z)>1 else None)(msgs(u,c))) or []
    ok('new chat saved',[x['role'] for x in m]==['user','assistant'] and docs(f'/users/{u}/chats')[c]['messageCount']=='2',str(m)[:600])
    webchat(u,'web1','From website',['hello from web','web answer'])
    menu(); ok('website chat appears',see('From website')); tap('From website'); ok('website messages appear',see('hello from web') and see('web answer')); shot('04-web-chat')
    webmsg(u,'web1',2,'second web question'); ok('live update',see('second web question'))
    tap('Ask Lumen AI'); sh("shell input text 'say%sdate'"); time.sleep(1); tap('Send message'); ok('reply into website chat',until(lambda: len(msgs(u,'web1'))==5,45),str(len(msgs(u,'web1')))); sh('shell input keyevent 4') if 'mInputShown=true' in sh('shell dumpsys input_method') else None
    for d in docs(f'/users/{u}/chats/web1/messages'): req('DELETE',f'/users/{u}/chats/web1/messages/{d}')
    req('DELETE',f'/users/{u}/chats/web1'); ok('deleted on website closes it',see('How can I help you?',20)); menu(); ok('and leaves the menu',gone('From website')); 
    # offline
    sh('shell cmd connectivity airplane-mode enable'); time.sleep(3); ask('say elder'); shot('05-offline'); ok('offline not in cloud yet',not byTitle(u,'say elder'))
    start(); menu(); ok('offline chat survives restart',see('say elder'))
    sh('shell cmd connectivity airplane-mode disable'); e=until(lambda: byTitle(u,'say elder'),90); ok('offline chat uploaded later',e and until(lambda: len(msgs(u,e))==2,20))
    close(); menu() if not see('say cherry',3) else None
    # delete while app closed
    sh(f'shell am force-stop {P}'); req('DELETE',f'/users/{u}/chats/{e}'); start(); menu(); ok('deleted while closed',see('say cherry') and gone('say elder',20))
    # delete on phone
    p=see('say banana'); b=byTitle(u,'say banana'); y=p[1]; d=min((n for n in nodes() if n[0]=='Delete chat'),key=lambda n:abs(n[2]-y)); sh(f'shell input tap {d[1]} {d[2]}'); time.sleep(1.5); shot('06-delete'); tap('Delete'); 
    ok('deleted on phone is gone from cloud',until(lambda: not byTitle(u,'say banana') and not docs(f'/users/{u}/chats/{b}/messages'))); ok('and gone in menu',gone('say banana'))
    tap('Test ali'); shot('07-account'); tap('Sign out'); menu(); ok('signed out',see('Sign in with Google')); ok('chats leave the phone',gone('say cherry')); shot('08-signed-out')
    ok('still in cloud',byTitle(u,'say cherry') and byTitle(u,'say apple'))
    ask('say fig') ; sh('shell settings put global lumen_user sara'); menu(); tap('Sign in with Google'); time.sleep(4); menu(); ok('second person',see('Test sara',20)); ok('sees only own chats',see('say fig') and not see('say cherry',3))
    v=until(lambda: next(iter(users()-{u}),None)); ok('guest chat went to second person',v and until(lambda: byTitle(v,'say fig')) and not byTitle(u,'say fig'))
    tap('Test sara'); tap('Sign out'); menu(); see('Sign in with Google'); sh('shell settings put global lumen_user ali'); tap('Sign in with Google'); time.sleep(4); menu(); ok('first person gets chats back',see('say cherry',20) and see('say apple') and not see('say fig',3))
    tap('say cherry'); ok('messages come back',see('Read aloud',20)); shot('09-back')
    start(); menu(); ok('stays signed in',see('Test ali'))
    close(); menu() if False else None
    sh('shell cmd uimode night no'); time.sleep(3); menu(); shot('10-light-menu')
    # clear all
    tap('Settings'); [sh('shell input swipe 540 1900 540 500 300') for _ in range(3)]; time.sleep(1); tap('Clear all'); shot('11-clear'); n=[x for x in nodes() if x[0]=='Clear all']; sh(f'shell input tap {n[-1][1]} {n[-1][2]}'); ok('clear all empties the cloud',until(lambda: not docs(f'/users/{u}/chats'),30))
    say('crash log:',repr(sh('logcat -d -b crash')[-3000:])); say('warnings:',sh('logcat -d -s CloudChatStore:W ChatRepository:W GoogleAccount:W')[-5000:])
    # real build, real Google
    sh('shell settings delete global lumen_user'); sh(f'uninstall {P}'); sh('install -r real.apk'); sh('logcat -c'); start(); menu(); tap('Sign in with Google'); time.sleep(8); shot('12-real-google'); say('real:',[x[0] for x in nodes()][:25],sh('logcat -d -s GoogleAccount:W')[-1500:]); say('real crash',repr(sh('logcat -d -b crash')[-2000:]))
try: main()
except Exception as e:
    import traceback; say('ERROR',traceback.format_exc()); shot('error'); say(sh('logcat -d -b crash')[-3000:])
