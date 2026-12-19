import sys, os, struct, zipfile, glob
SKIP=('java/','javax/','sun/','jdk/','org/w3c/','org/xml/')
PLAT=('net/minecraft/','net/minecraftforge/','cpw/','org/lwjgl/','io/netty/','com/google/','org/apache/','it/unimi/','com/mojang/','gnu/','org/objectweb/','me/eigenraven/','org/joml/','org/spongepowered/','org/jetbrains/','org/intellij/','com/llamalad7/','kotlin')
def parse(b):
    p=[8]
    def u1(): v=b[p[0]]; p[0]+=1; return v
    def u2(): v=struct.unpack_from('>H',b,p[0])[0]; p[0]+=2; return v
    def u4(): v=struct.unpack_from('>I',b,p[0])[0]; p[0]+=4; return v
    n=u2(); cp=[None]*n; i=1
    while i<n:
        t=u1()
        if t==1:
            l=u2(); cp[i]=('U',b[p[0]:p[0]+l].decode('utf-8','replace')); p[0]+=l
        elif t in(3,4): p[0]+=4; cp[i]=('x',)
        elif t in(5,6): p[0]+=8; cp[i]=('x',); i+=1
        elif t==7: cp[i]=('C',u2())
        elif t==8: cp[i]=('S',u2())
        elif t in(9,10,11): cp[i]=({9:'F',10:'M',11:'I'}[t],u2(),u2())
        elif t==12: cp[i]=('N',u2(),u2())
        elif t==15: cp[i]=('H',u1(),u2())
        elif t==16: cp[i]=('T',u2())
        elif t in(17,18): cp[i]=('D',u2(),u2())
        elif t in(19,20): cp[i]=('x',u2())
        else: raise Exception('cp tag %d'%t)
        i+=1
    U=lambda i: cp[i][1]
    Cn=lambda i: U(cp[i][1])
    acc=u2(); this=Cn(u2()); s=u2(); sup=Cn(s) if s else None
    ifs=[Cn(u2()) for _ in range(u2())]
    def members():
        r=[]
        for _ in range(u2()):
            a=u2(); nm=U(u2()); d=U(u2())
            for _ in range(u2()):
                u2(); l=u4(); p[0]+=l
            r.append((nm,d,a))
        return r
    fields=members(); methods=members()
    refs=[]; classes=set(); strings=set(); indy=[]
    for e in cp:
        if not e: continue
        if e[0]=='C': classes.add(U(e[1]))
        elif e[0]=='S': strings.add(U(e[1]))
        elif e[0] in 'FMI' and len(e)==3 and e[0]!='x':
            nt=cp[e[2]]; refs.append((e[0],Cn(e[1]),U(nt[1]),U(nt[2])))
        elif e[0]=='D':
            nt=cp[e[2]]; indy.append((U(nt[1]),U(nt[2])))
    return dict(name=this,sup=sup,ifs=ifs,acc=acc,fields=fields,methods=methods,refs=refs,classes=classes,strings=strings,indy=indy)
class World:
    def __init__(s, owndir, jars):
        s.own={}; s.jars=[zipfile.ZipFile(j) for j in jars]; s.names=[set(z.namelist()) for z in s.jars]; s.cache={}
        for root,_,fs in os.walk(owndir):
            for f in fs:
                if f.endswith('.class'):
                    c=parse(open(os.path.join(root,f),'rb').read()); s.own[c['name']]=c
    def get(s,n):
        if n in s.own: return s.own[n]
        if n in s.cache: return s.cache[n]
        r=None
        for z,nm in zip(s.jars,s.names):
            if n+'.class' in nm: r=parse(z.read(n+'.class')); r['jar']=os.path.basename(z.filename); break
        s.cache[n]=r; return r
    def find(s,owner,name,desc,field,seen=None):
        seen=seen if seen is not None else set()
        if owner in seen: return None
        seen.add(owner)
        c=s.get(owner)
        if c is None: return None if owner.startswith(SKIP) else ('EXT' if owner.startswith(PLAT) else 'EXTUNK:'+owner)
        for nm,d,a in (c['fields'] if field else c['methods']):
            if nm==name and d==desc: return (owner,a)
        ext=False; unk=None
        for sp in ([c['sup']] if c['sup'] else [])+c['ifs']:
            r=s.find(sp,name,desc,field,seen)
            if r=='EXT': ext=True
            elif isinstance(r,str): unk=r
            elif r: return r
        return unk or ('EXT' if ext else None)
    def supers(s,n,seen=None):
        seen=seen if seen is not None else []
        c=s.get(n)
        if c is None: return seen
        for sp in ([c['sup']] if c['sup'] else [])+c['ifs']:
            if sp not in seen: seen.append(sp); s.supers(sp,seen)
        return seen
def ext(n): return not n.startswith(SKIP) and not n.startswith(PLAT) and not n.startswith('com/powertoolclassic')
def elem(n):
    n=n.lstrip('[')
    if n.startswith('L') and n.endswith(';'): n=n[1:-1]
    return n
def check(w):
    out=[]
    for c in w.own.values():
        for cl in c['classes']:
            e=elem(cl)
            if len(e)>1 and ext(e) and w.get(e) is None: out.append(('MISSING_CLASS',e,'','',c['name']))
        for k,o,n,d in c['refs']:
            o=elem(o)
            if o.startswith(SKIP): continue
            if o.startswith(PLAT) : continue
            r=w.find(o,n,d,k=='F')
            if r is None: out.append(('MISSING_'+k,o,n,d,c['name']))
            elif r.__class__ is str and r.startswith('EXTUNK'): out.append(('UNKNOWN_OWNER',o,n,d,c['name'],r))
            elif r!='EXT':
                if r[1]&2 and r[0]!=c['name'] and r[0].split('$')[0]!=c['name'].split('$')[0]: out.append(('PRIVATE',r[0],n,d,c['name']))
                if not (r[1]&7) and r[0].rsplit('/',1)[0]!=c['name'].rsplit('/',1)[0]: out.append(('PKGPRIVATE',r[0],n,d,c['name']))
                if (r[1]&4) and ext(r[0]) and r[0].rsplit('/',1)[0]!=c['name'].rsplit('/',1)[0] and r[0] not in w.supers(c['name']) and not any(r[0] in w.supers(x) for x in [c['name'].split('$')[0]]): out.append(('PROTECTED?',r[0],n,d,c['name']))
                out.append(('ACC',o,n,d,'static' if r[1]&8 else 'inst', 'final' if r[1]&16 else ''))
        # abstract methods unimplemented
        if not c['acc']&0x0600:
            sup=w.supers(c['name'])
            for sp in sup:
                sc=w.get(sp)
                if not sc or not ext(sp): continue
                for nm,d,a in sc['methods']:
                    if a&0x400:
                        r=w.find(c['name'],nm,d,False)
                        # find first concrete
                        impl=False
                        for x in [c['name']]+sup:
                            xc=w.get(x)
                            if xc and any(m[0]==nm and m[1]==d and not m[2]&0x400 for m in xc['methods']): impl=True;break
                        if not impl: out.append(('ABSTRACT_UNIMPL',sp,nm,d,c['name']))
        # overrides of upstream methods
        sup=w.supers(c['name'])
        for nm,d,a in c['methods']:
            if nm.startswith('<') or a&(2|8): continue
            for sp in sup:
                sc=w.get(sp)
                if sc and ext(sp):
                    for m in sc['methods']:
                        if m[0]==nm and m[1]==d and not m[2]&(2|8):
                            out.append(('OVERRIDE',sp,nm,d,c['name'],'FINAL' if m[2]&16 else ''))
        for nm,d in c['indy']:
            it=elem(d[d.rindex(')')+1:])
            if ext(it):
                ic=w.get(it)
                if ic is None: out.append(('MISSING_CLASS',it,'','',c['name']))
                else:
                    ab=sorted((m[0],m[1]) for x in [it]+w.supers(it) for m in (w.get(x) or {'methods':[]})['methods'] if m[2]&0x400)
                    out.append(('LAMBDA',it,nm,str(ab),c['name']))
        # super class finality
        for sp in ([c['sup']] if c['sup'] else []):
            sc=w.get(sp)
            if sc and ext(sp) and sc['acc']&16: out.append(('FINAL_SUPER',sp,'','',c['name']))
    return out
if __name__=='__main__':
    own=sys.argv[1]; sets=sys.argv[2:]
    res={}
    for sdir in sets:
        w=World(own,sorted(glob.glob(os.path.join(sdir,'*.jar'))))
        res[sdir]=set(check(w))
    base=sets[0]
    for sdir in sets:
        r=res[sdir]
        print('=====',sdir,'total facts',len(r))
        probs=[x for x in r if x[0] not in('ACC','OVERRIDE','LAMBDA')]
        for x in sorted(probs): print('  ',*x)
        if sdir!=base:
            b=res[base]
            for kind in ('ACC','OVERRIDE','LAMBDA'):
                for x in sorted(b-r):
                    if x[0]==kind: print('  LOST',*x)
                for x in sorted(r-b):
                    if x[0]==kind: print('  NEW ',*x)
    if os.environ.get('LIST'):
        owners={}
        for x in res[base]:
            if x[0] in('ACC','OVERRIDE','LAMBDA'): owners.setdefault(x[1],set()).add((x[0],x[2],x[3]))
        for o in sorted(owners):
            print(o)
            for m in sorted(owners[o]): print('    ',*m)
