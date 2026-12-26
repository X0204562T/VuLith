"""Minimal PSD (8-bit RGB) layer reader. No third-party PSD library needed."""
import struct, zlib, io
import numpy as np
from PIL import Image

class R:
    def __init__(s, b): s.b=b; s.p=0
    def n(s,k): v=s.b[s.p:s.p+k]; s.p+=k; return v
    def u1(s): return s.n(1)[0]
    def u2(s): return struct.unpack('>H',s.n(2))[0]
    def i2(s): return struct.unpack('>h',s.n(2))[0]
    def u4(s): return struct.unpack('>I',s.n(4))[0]
    def i4(s): return struct.unpack('>i',s.n(4))[0]

def unpack_rle(data, counts, width):
    out=bytearray(); p=0
    for c in counts:
        row=bytearray(); end=p+c
        while p<end:
            n=data[p]; p+=1
            if n<128: row+=data[p:p+n+1]; p+=n+1
            elif n>128: row+=bytes([data[p]])*(257-n); p+=1
        out+=row[:width].ljust(width,b'\0')
    return bytes(out)

def parse(path):
    r=R(open(path,'rb').read())
    assert r.n(4)==b'8BPS'; ver=r.u2(); assert ver==1
    r.n(6); ch=r.u2(); h=r.u4(); w=r.u4(); depth=r.u2(); mode=r.u2()
    assert depth==8 and mode==3, (depth,mode)
    r.n(r.u4()); r.n(r.u4())
    r.u4(); r.u4()
    count=r.i2(); layers=[]
    for _ in range(abs(count)):
        t,l,b,rt=r.i4(),r.i4(),r.i4(),r.i4()
        chans=[(r.i2(),r.u4()) for _ in range(r.u2())]
        assert r.n(4)==b'8BIM'
        blend=r.n(4).decode(); opacity=r.u1(); clip=r.u1(); flags=r.u1(); r.u1()
        extra=r.u4(); end=r.p+extra
        r.n(r.u4()); r.n(r.u4())
        ln=r.u1(); name=r.n(ln).decode('mac_roman'); r.n((4-((ln+1)%4))%4)
        section=0
        while r.p+12<=end:
            sig=r.n(4)
            if sig not in (b'8BIM',b'8B64'): break
            key=r.n(4); size=r.u4(); data=r.n(size)
            if size%2 and r.p<end and r.b[r.p:r.p+4] not in (b'8BIM',b'8B64'): r.n(1)
            if key==b'luni':
                k=struct.unpack('>I',data[:4])[0]; name=data[4:4+k*2].decode('utf-16-be').rstrip('\0')
            if key==b'lsct': section=struct.unpack('>I',data[:4])[0]
        r.p=end
        layers.append(dict(name=name,box=(l,t,rt,b),chans=chans,blend=blend,opacity=opacity,
                           clip=clip,visible=not flags&2,section=section))
    for ly in layers:
        l,t,rt,b=ly['box']; lw,lh=rt-l,b-t; planes={}
        for cid,length in ly['chans']:
            raw=r.n(length)
            if cid<-1 or lw<=0 or lh<=0: continue
            comp=struct.unpack('>H',raw[:2])[0]; d=raw[2:]
            if comp==0: plane=d[:lw*lh]
            elif comp==1:
                counts=struct.unpack('>%dH'%lh,d[:2*lh]); plane=unpack_rle(d[2*lh:],counts,lw)
            else:
                plane=zlib.decompress(d)
                if comp==3:
                    a=np.frombuffer(plane,np.uint8).reshape(lh,lw); plane=np.cumsum(a,axis=1,dtype=np.uint8).tobytes()
            planes[cid]=np.frombuffer(plane,np.uint8).reshape(lh,lw)
        if lw>0 and lh>0 and 0 in planes:
            alpha=planes.get(-1,np.full((lh,lw),255,np.uint8))
            ly['image']=Image.fromarray(np.dstack([planes[0],planes[1],planes[2],alpha]),'RGBA')
        else: ly['image']=None
    return dict(size=(w,h),channels=ch,layers=layers)

def tree(psd):
    """PSD stores layers bottom-up; group end marker (lsct=3) comes first."""
    stack=[[]]
    for ly in psd['layers']:
        if ly['section']==3: stack.append([])
        elif ly['section'] in (1,2):
            kids=stack.pop(); ly['children']=kids; stack[-1].append(ly)
        else: stack[-1].append(ly)
    return stack[0]
