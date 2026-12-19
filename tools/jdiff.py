import sys,zipfile
def idx(p):
    z=zipfile.ZipFile(p); return {n:z.getinfo(n).CRC for n in z.namelist() if not n.endswith('/') and not n.startswith('META-INF/versions')}
a,b=idx(sys.argv[1]),idx(sys.argv[2])
pre=sys.argv[3] if len(sys.argv)>3 else ''
for n in sorted(set(a)|set(b)):
    if not n.startswith(pre): continue
    if n not in b: print('REMOVED',n)
    elif n not in a: print('ADDED  ',n)
    elif a[n]!=b[n]: print('CHANGED',n)
