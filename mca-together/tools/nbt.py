"""Reads and writes the structure files of the game."""
import gzip,struct,io
def rd(f):
    d=io.BytesIO(gzip.open(f).read())
    u=lambda s:struct.unpack('>'+s,d.read(struct.calcsize('>'+s)))[0]
    st=lambda:d.read(u('H')).decode()
    def p(t):
        if t in (1,2,3,4,5,6): return u({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
        if t==7: return [u('b') for _ in range(u('i'))]
        if t==8: return st()
        if t==9: k=u('b'); return [p(k) for _ in range(u('i'))]
        if t==10:
            r={}
            while (k:=u('b')): n=st(); r[n]=p(k)
            return r
        if t==11: return [u('i') for _ in range(u('i'))]
    u('b'); st(); return p(10)
def wr(v,f):
    o=io.BytesIO(); W=lambda s,x:o.write(struct.pack('>'+s,x))
    def s(x): b=x.encode(); W('H',len(b)); o.write(b)
    def t(x): return {bool:1,int:3,float:6,str:8,list:9,dict:10}.get(type(x),9)
    def p(x):
        if type(x).__name__=='F':
            W('b',5); W('i',len(x)); [W('f',y) for y in x]; return
        k=t(x)
        if k==1: W('b',x)
        elif k==3: W('i',x)
        elif k==6: W('d',x)
        elif k==8: s(x)
        elif k==9:
            W('b',t(x[0]) if x else 0); W('i',len(x)); [p(y) for y in x]
        else:
            for n,y in x.items(): W('b',t(y)); s(n); p(y)
            W('b',0)
    W('b',10); s(''); p(v); gzip.GzipFile(f,'wb',mtime=0).write(o.getvalue())
