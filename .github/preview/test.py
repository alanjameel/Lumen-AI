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
def web():
    for _ in range(3):
        for b in ('Accept & continue','Use without an account','No thanks','Got it','No, thanks'):
            p=see(b,0)
            if p: sh(f'shell input tap {p[0]} {p[1]}'); time.sleep(2)
def google(n):
    time.sleep(6); web(); ok('sign-in page opened',see('Sign in to the Lumen AI app',30)); shot(n+'-page'); tap('Continue with Google',20); time.sleep(5); shot(n+'-popup')
    if see('Add new account*',15): tap('Add new account*')
    tap('Auto-generate user information*',20); time.sleep(1); shot(n+'-account'); sh('shell input keyevent 4') if 'mInputShown=true' in sh('shell dumpsys input_method') else None
    tap('Sign in with Google.com',20) ; ok('google finished',see('Almost done',30)); shot(n+'-done')
def main():
    for p in (3000,9099,8080): sh(f'reverse tcp:{p} tcp:{p}')
    sh("shell 'echo \"chrome --disable-fre --no-default-browser-check --no-first-run\" > /data/local/tmp/chrome-command-line'"); sh('shell am set-debug-app --persistent com.android.chrome')
    time.sleep(20); sh('shell settings put global hide_error_dialogs 1'); sh('shell cmd uimode night yes'); say('browser',sh('shell pm list packages | grep -i chrom'))
    say(sh('install -r new.apk')); start(); ask('say apple',False); time.sleep(4)
    sh('shell am start -a android.intent.action.VIEW -d "lumenai://sign-in?d=x.y.z"'); ok('link without a started sign-in is refused',see('That sign-in expired*',6))
    menu(); tap('Sign in with Google'); google('1')
    tap('Open Lumen AI'); time.sleep(3); shot('1-back'); ok('back in app, signed in',see('Signed in.*',8)); menu(); u=until(users); u=next(iter(u),None); ok('account made',u); ok('no sign-in button',not see('Sign in with Google',2)); shot('2-menu')
    ok('chat went to account',until(lambda: byTitle(u,'say apple')))
    ok('app is one window',sh(f'shell dumpsys activity activities | grep -c "Hist.*{P}/.MainActivity"').strip()=='1',sh(f'shell dumpsys activity activities | grep "Hist.*{P}"'))
    start(); menu(); ok('stays signed in',not see('Sign in with Google',3))
    n=[x for x in nodes() if '@' in x[0]]; say(n); sh(f'shell input tap {n[0][1]} {n[0][2]}'); tap('Sign out'); menu(); ok('signed out',see('Sign in with Google'))
    # the phone closes the app while the browser is open
    tap('Sign in with Google'); time.sleep(6); before=sh(f'shell pidof {P}'); sh(f'shell am kill {P}'); time.sleep(1); say('pid',before.strip(),'->',sh(f'shell pidof {P}').strip())
    ok('page again',see('Sign in to the Lumen AI app',30)); tap('Continue with Google'); time.sleep(5); shot('3-popup'); p=[x for x in nodes() if '@example.com' in x[0]]; say(p[:2]); sh(f'shell input tap {p[0][1]} {p[0][2]}') if p else None
    ok('google finished again',see('Almost done',30)); tap('Open Lumen AI'); time.sleep(6); shot('3-back'); menu(); ok('signed in after app was closed',not see('Sign in with Google',3)); ok('chat is back',see('say apple',15)); shot('4-menu')
    # leaving the browser without signing in
    n=[x for x in nodes() if '@' in x[0]]; sh(f'shell input tap {n[0][1]} {n[0][2]}'); tap('Sign out'); menu(); tap('Sign in with Google'); time.sleep(6); sh(f'shell am start -W -n {P}/.MainActivity'); time.sleep(2); menu(); ok('can try again after giving up',see('Sign in with Google')); tap('Sign in with Google'); ok('opens again',see('Sign in to the Lumen AI app',30))
    say('crash log:',repr(sh('logcat -d -b crash')[-3000:])); say('warnings:',sh('logcat -d -s CloudChatStore:W ChatRepository:W GoogleAccount:W')[-5000:])
    sh(f'uninstall {P}'); sh('install -r real.apk'); start(); menu(); tap('Sign in with Google'); ok('old website gives a clear message',see("Sign-in isn't ready yet*",10)); shot('5-real'); say('real crash',repr(sh('logcat -d -b crash')[-2000:]))
try: main()
except Exception as e:
    import traceback; say('ERROR',traceback.format_exc()); shot('error'); say(sh('logcat -d -b crash')[-3000:])
